import 'package:cloud_firestore/cloud_firestore.dart';

class OrderModel {
  final String orderId;
  final String patientName;
  final String patientPhone;
  final String serviceType;
  final String address;
  final double latitude;
  final double longitude;
  final String status;
  final String otp;
  final String diagnosis;
  final String presentHistory;
  final String pastHistory;
  final String date;

  OrderModel({
    required this.orderId,
    required this.patientName,
    required this.patientPhone,
    required this.serviceType,
    required this.address,
    required this.latitude,
    required this.longitude,
    required this.status,
    required this.otp,
    required this.diagnosis,
    required this.presentHistory,
    required this.pastHistory,
    required this.date,
  });

  factory OrderModel.fromFirestore(DocumentSnapshot doc) {
    final data = doc.data() as Map<String, dynamic>? ?? {};
    return OrderModel(
      orderId: doc.id,
      patientName: data['patientName'] ?? 'Patient Name',
      patientPhone: data['patientPhone'] ?? '',
      serviceType: data['serviceType'] ?? 'Home Visit',
      address: data['address'] ?? data['patientAddress'] ?? '',
      latitude: (data['latitude'] ?? 13.0827).toDouble(),
      longitude: (data['longitude'] ?? 80.2707).toDouble(),
      status: data['status'] ?? 'pending',
      otp: data['otp'] ?? '',
      diagnosis: data['diagnosis'] ?? '',
      presentHistory: data['presentHistory'] ?? data['notes'] ?? '',
      pastHistory: data['pastHistory'] ?? '',
      date: data['date'] ?? '',
    );
  }
}
