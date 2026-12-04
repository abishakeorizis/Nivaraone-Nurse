import 'package:cloud_firestore/cloud_firestore.dart';

class NurseModel {
  final String uid;
  final String name;
  final String phone;
  final String email;
  final String designation;
  final String profileImageUrl;
  final bool onDuty;
  final double rating;
  final int completedOrders;

  NurseModel({
    required this.uid,
    required this.name,
    required this.phone,
    required this.email,
    required this.designation,
    required this.profileImageUrl,
    required this.onDuty,
    required this.rating,
    required this.completedOrders,
  });

  factory NurseModel.fromFirestore(DocumentSnapshot doc) {
    final data = doc.data() as Map<String, dynamic>? ?? {};
    return NurseModel(
      uid: doc.id,
      name: data['name'] ?? data['fullName'] ?? 'Nurse',
      phone: data['phone'] ?? '',
      email: data['email'] ?? '',
      designation: data['designation'] ?? data['role'] ?? 'Staff Nurse',
      profileImageUrl: data['profileImageUrl'] ?? data['photoUrl'] ?? '',
      onDuty: data['onDuty'] ?? false,
      rating: (data['rating'] ?? 5.0).toDouble(),
      completedOrders: data['completedOrders'] ?? 0,
    );
  }
}
