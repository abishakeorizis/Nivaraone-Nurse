import 'package:flutter/material.dart';
import 'package:cloud_firestore/cloud_firestore.dart';

class VitalsEntryScreen extends StatefulWidget {
  final String orderId;
  final String patientName;

  const VitalsEntryScreen({
    Key? key,
    required this.orderId,
    required this.patientName,
  }) : super(key: key);

  @override
  State<VitalsEntryScreen> createState() => _VitalsEntryScreenState();
}

class _VitalsEntryScreenState extends State<VitalsEntryScreen> {
  final _bpController = TextEditingController();
  final _pulseController = TextEditingController();
  final _tempController = TextEditingController();
  final _spo2Controller = TextEditingController();
  final _sugarController = TextEditingController();
  final _weightController = TextEditingController();
  final _notesController = TextEditingController();
  bool _isSaving = false;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFEFF5FF),
      appBar: AppBar(
        backgroundColor: const Color(0xFF1D5FD6),
        elevation: 0,
        title: Text("Record Vitals - ${widget.patientName}", style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(16),
        child: Column(
          children: [
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(20),
                border: Border.all(color: const Color(0xFFDBEAFE)),
              ),
              child: Column(
                children: [
                  _buildVitalField("Blood Pressure (BP)", _bpController, "e.g. 120/80 mmHg", Icons.favorite),
                  _buildVitalField("Pulse / Heart Rate", _pulseController, "e.g. 72 bpm", Icons.monitor_heart, isNumber: true),
                  _buildVitalField("Temperature (°F)", _tempController, "e.g. 98.6 °F", Icons.thermostat),
                  _buildVitalField("SpO2 Oxygen (%)", _spo2Controller, "e.g. 99 %", Icons.air, isNumber: true),
                  _buildVitalField("Blood Sugar (mg/dL)", _sugarController, "e.g. 110 mg/dL", Icons.water_drop),
                  _buildVitalField("Weight (kg)", _weightController, "e.g. 65 kg", Icons.scale),
                  _buildVitalField("Observations / Vital Notes", _notesController, "Patient resting comfortably...", Icons.notes, isMultiline: true),
                ],
              ),
            ),
            const SizedBox(height: 20),
            ElevatedButton(
              style: ElevatedButton.styleFrom(
                backgroundColor: const Color(0xFF1D5FD6),
                minimumSize: const Size.fromHeight(52),
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
              ),
              onPressed: _isSaving ? null : _saveVitals,
              child: _isSaving
                  ? const CircularProgressIndicator(color: Colors.white)
                  : const Text("SAVE VITALS RECORD", style: TextStyle(fontWeight: FontWeight.bold, color: Colors.white, fontSize: 14)),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildVitalField(String label, TextEditingController controller, String hint, IconData icon, {bool isNumber = false, bool isMultiline = false}) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: const TextStyle(fontSize: 11, fontWeight: FontWeight.bold, color: Color(0xFF1E293B))),
          const SizedBox(height: 4),
          TextField(
            controller: controller,
            keyboardType: isNumber ? TextInputType.number : TextInputType.text,
            maxLines: isMultiline ? 3 : 1,
            decoration: InputDecoration(
              prefixIcon: Icon(icon, color: const Color(0xFF1D5FD6), size: 20),
              hintText: hint,
              hintStyle: const TextStyle(fontSize: 12, color: Colors.grey),
              contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              filled: true,
              fillColor: const Color(0xFFF8FAFC),
              border: OutlineInputBorder(borderRadius: BorderRadius.circular(12), borderSide: BorderSide.none),
            ),
          ),
        ],
      ),
    );
  }

  Future<void> _saveVitals() async {
    setState(() => _isSaving = true);
    try {
      await FirebaseFirestore.instance.collection('bookings').doc(widget.orderId).collection('vitals').add({
        'bp': _bpController.text.trim(),
        'pulse': _pulseController.text.trim(),
        'temp': _tempController.text.trim(),
        'spo2': _spo2Controller.text.trim(),
        'sugar': _sugarController.text.trim(),
        'weight': _weightController.text.trim(),
        'notes': _notesController.text.trim(),
        'timestamp': FieldValue.serverTimestamp(),
      });
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Vitals saved successfully!")));
        Navigator.pop(context);
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text("Error saving vitals: $e")));
      }
    } finally {
      if (mounted) setState(() => _isSaving = false);
    }
  }
}
