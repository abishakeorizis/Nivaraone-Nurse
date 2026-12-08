import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:geolocator/geolocator.dart';
import 'package:google_sign_in/google_sign_in.dart';
import '../models/order_model.dart';

class FirebaseService {
  final FirebaseAuth auth = FirebaseAuth.instance;
  final FirebaseFirestore db = FirebaseFirestore.instance;
  final GoogleSignIn googleSignIn = GoogleSignIn();

  User? get currentUser => auth.currentUser;

  // Google Sign In
  Future<UserCredential?> signInWithGoogle() async {
    final GoogleSignInAccount? googleUser = await googleSignIn.signIn();
    if (googleUser == null) return null;

    final GoogleSignInAuthentication googleAuth = await googleUser.authentication;
    final OAuthCredential credential = GoogleAuthProvider.credential(
      accessToken: googleAuth.accessToken,
      idToken: googleAuth.idToken,
    );

    final userCred = await auth.signInWithCredential(credential);
    final user = userCred.user;

    if (user != null) {
      final doc = await db.collection('nurses').doc(user.uid).get();
      if (!doc.exists) {
        await db.collection('nurses').doc(user.uid).set({
          'name': user.displayName ?? 'Nurse',
          'email': user.email ?? '',
          'phone': user.phoneNumber ?? '',
          'designation': 'Staff Nurse',
          'profileImageUrl': user.photoURL ?? '',
          'onDuty': false,
          'rating': 5.0,
          'completedOrders': 0,
          'createdAt': FieldValue.serverTimestamp(),
        }, SetOptions(merge: true));
      }
    }
    return userCred;
  }

  // Password Reset Email
  Future<void> sendPasswordResetEmail(String email) async {
    await auth.sendPasswordResetEmail(email: email);
  }

  // Stream active orders for current nurse
  Stream<List<OrderModel>> streamActiveOrders() {
    final uid = currentUser?.uid;
    if (uid == null) return const Stream.empty();

    return db
        .collection('bookings')
        .where('nurseId', isEqualTo: uid)
        .snapshots()
        .map((snapshot) {
      return snapshot.docs
          .map((doc) => OrderModel.fromFirestore(doc))
          .where((order) =>
              order.status == 'accepted' || order.status == 'in_progress')
          .toList();
    });
  }

  // Stream all assignments for current nurse
  Stream<List<OrderModel>> streamAllAssignments() {
    final uid = currentUser?.uid;
    if (uid == null) return const Stream.empty();

    return db
        .collection('bookings')
        .where('nurseId', isEqualTo: uid)
        .snapshots()
        .map((snapshot) =>
            snapshot.docs.map((doc) => OrderModel.fromFirestore(doc)).toList());
  }

  // Toggle Nurse On Duty State
  Future<void> setDutyState(bool isOnDuty) async {
    final uid = currentUser?.uid;
    if (uid == null) return;

    await db.collection('nurses').doc(uid).update({
      'onDuty': isOnDuty,
      'lastDutyUpdate': FieldValue.serverTimestamp(),
    });
  }

  // Punch In Action - Matches Admin Web App Schema Exactly
  Future<void> punchIn(Position pos) async {
    final uid = currentUser?.uid;
    if (uid == null) return;

    final nurseDoc = await db.collection('nurses').doc(uid).get();
    final nurseData = nurseDoc.data() ?? {};
    String nurseName = (nurseData['name'] ?? nurseData['fullName'] ?? nurseData['displayName'] ?? currentUser?.displayName ?? '').toString().trim();
    if (nurseName.isEmpty || nurseName.toLowerCase() == 'nurse') {
      if (currentUser?.email != null && currentUser!.email!.contains('@')) {
        nurseName = currentUser!.email!.split('@')[0];
      } else {
        nurseName = 'Nurse';
      }
    }

    final now = DateTime.now();
    final todayStr = "${now.year}-${now.month.toString().padLeft(2, '0')}-${now.day.toString().padLeft(2, '0')}";
    final docId = "${uid}_${todayStr.replaceAll('-', '')}";

    final record = {
      'id': docId,
      'nurseId': uid,
      'nurseName': nurseName,
      'date': todayStr,
      'punchInTime': FieldValue.serverTimestamp(),
      'punchInLat': pos.latitude,
      'punchInLng': pos.longitude,
      'punchInAddress': "GPS: ${pos.latitude.toStringAsFixed(4)}, ${pos.longitude.toStringAsFixed(4)} (Chennai)",
      'status': 'present',
      'updatedAt': FieldValue.serverTimestamp(),
    };

    await db.collection('attendance').doc(docId).set(record, SetOptions(merge: true));
    await setDutyState(true);
  }

  // Punch Out Action - Matches Admin Web App Schema Exactly
  Future<void> punchOut(Position pos) async {
    final uid = currentUser?.uid;
    if (uid == null) return;

    final nurseDoc = await db.collection('nurses').doc(uid).get();
    final nurseData = nurseDoc.data() ?? {};
    String nurseName = (nurseData['name'] ?? nurseData['fullName'] ?? nurseData['displayName'] ?? currentUser?.displayName ?? '').toString().trim();
    if (nurseName.isEmpty || nurseName.toLowerCase() == 'nurse') {
      if (currentUser?.email != null && currentUser!.email!.contains('@')) {
        nurseName = currentUser!.email!.split('@')[0];
      } else {
        nurseName = 'Nurse';
      }
    }

    final now = DateTime.now();
    final todayStr = "${now.year}-${now.month.toString().padLeft(2, '0')}-${now.day.toString().padLeft(2, '0')}";
    final docId = "${uid}_${todayStr.replaceAll('-', '')}";

    final docSnap = await db.collection('attendance').doc(docId).get();
    double totalHours = 0.0;

    if (docSnap.exists && docSnap.data()?['punchInTime'] != null) {
      final Timestamp inTs = docSnap.data()!['punchInTime'];
      final diff = now.difference(inTs.toDate());
      totalHours = double.parse((diff.inMinutes / 60.0).toStringAsFixed(2));
    }

    final record = {
      'id': docId,
      'nurseId': uid,
      'nurseName': nurseName,
      'date': todayStr,
      'punchOutTime': FieldValue.serverTimestamp(),
      'punchOutLat': pos.latitude,
      'punchOutLng': pos.longitude,
      'punchOutAddress': "GPS: ${pos.latitude.toStringAsFixed(4)}, ${pos.longitude.toStringAsFixed(4)} (Chennai)",
      'status': 'completed',
      'totalHours': totalHours,
      'updatedAt': FieldValue.serverTimestamp(),
    };

    await db.collection('attendance').doc(docId).set(record, SetOptions(merge: true));
    await setDutyState(false);
  }

  // Update Clinical Notes
  Future<void> updateClinicalNotes(String orderId, String diagnosis, String presentHistory, String pastHistory) async {
    await db.collection('bookings').doc(orderId).update({
      'diagnosis': diagnosis,
      'presentHistory': presentHistory,
      'pastHistory': pastHistory,
      'notes': presentHistory,
    });
  }

  // Add Health Timeline Event
  Future<void> addTimelineEvent(String orderId, String type, String details, String careGivenTime) async {
    await db.collection('bookings').doc(orderId).collection('timeline').add({
      'type': type,
      'details': details,
      'careGivenTime': careGivenTime,
      'timestamp': FieldValue.serverTimestamp(),
    });
  }

  // Complete Visit with OTP
  Future<bool> completeVisit(String orderId, String enteredOtp, String actualOtp) async {
    if (enteredOtp.trim() != actualOtp.trim()) {
      return false;
    }

    await db.collection('bookings').doc(orderId).update({
      'status': 'completed',
      'completedAt': FieldValue.serverTimestamp(),
    });
    return true;
  }
}
