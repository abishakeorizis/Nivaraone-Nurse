class MedicationModel {
  final String name;
  final String type; // Tab, Inj, Syp, Cap
  final String dosage;
  final String category; // normal, special
  final List<String> timing;
  final String foodRelation;
  final String notes;

  MedicationModel({
    required this.name,
    required this.type,
    required this.dosage,
    required this.category,
    required this.timing,
    required this.foodRelation,
    required this.notes,
  });

  factory MedicationModel.fromMap(Map<String, dynamic> map) {
    return MedicationModel(
      name: map['name'] ?? 'Medicine',
      type: map['type'] ?? 'Tab',
      dosage: map['dosage'] ?? map['dosageValue'] ?? '',
      category: (map['category'] ?? 'normal').toString().toLowerCase(),
      timing: List<String>.from(map['timing'] ?? []),
      foodRelation: map['foodRelation'] ?? 'After Food',
      notes: map['notes'] ?? '',
    );
  }
}
