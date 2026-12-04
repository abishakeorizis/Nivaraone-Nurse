import 'package:cloud_firestore/cloud_firestore.dart';

class TimelineModel {
  final String id;
  final String type; // Food, Drink, Tablet, Injection, Care Given
  final String details;
  final String careGivenTime;
  final DateTime timestamp;

  TimelineModel({
    required this.id,
    required this.type,
    required this.details,
    required this.careGivenTime,
    required this.timestamp,
  });

  factory TimelineModel.fromFirestore(DocumentSnapshot doc) {
    final data = doc.data() as Map<String, dynamic>? ?? {};
    final ts = data['timestamp'] as Timestamp?;
    return TimelineModel(
      id: doc.id,
      type: data['type'] ?? 'Care Given',
      details: data['details'] ?? '',
      careGivenTime: data['careGivenTime'] ?? '',
      timestamp: ts?.toDate() ?? DateTime.now(),
    );
  }
}
