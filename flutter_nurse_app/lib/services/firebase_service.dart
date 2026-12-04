import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:geolocator/geolocator.dart';
import '../models/order_model.dart';

class FirebaseService {
  final FirebaseAuth auth = FirebaseAuth.instance;
  final FirebaseFirestore db = FirebaseFirestore.instance;

  User? get currentUser => auth.currentUser;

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

  // Punch In Action
  Future<void> punchIn(Position pos) async {
    final uid = currentUser?.uid;
    if (uid == null) return;

    final now = DateTime.now();
    final todayStr = "${now.year}-${now.month.toString().padLeft(2, '0')}-${now.day.toString().padLeft(2, '0')}";
    final docId = "${uid}_${todayStr.replaceAll('-', '')}";

    final record = {
      'nurseId': uid,
      'date': todayStr,
      'punchInTime': FieldValue.serverTimestamp(),
      'punchInLat': pos.latitude,
      'punchInLng': pos.longitude,
      'punchInAddress': "GPS: ${pos.latitude.toStringAsFixed(4)}, ${pos.longitude.toStringAsFixed(4)}",
      'status': 'present',
    };

    await db.collection('attendance').doc(docId).set(record, SetOptions(merge: true));
    await setDutyState(true);
  }

  // Punch Out Action
  Future<void> punchOut(Position pos) async {
    final uid = currentUser?.uid;
    if (uid == null) return;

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
      'punchOutTime': FieldValue.serverTimestamp(),
      'punchOutLat': pos.latitude,
      'punchOutLng': pos.longitude,
      'punchOutAddress': "GPS: ${pos.latitude.toStringAsFixed(4)}, ${pos.longitude.toStringAsFixed(4)}",
      'status': 'completed',
      'totalHours': totalHours,
    };

    await db.collection('attendance').doc(docId).set(record, SetOptions(merge: true));
    await setDutyState(false);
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
