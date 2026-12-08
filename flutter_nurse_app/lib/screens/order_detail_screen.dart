import 'package:flutter/material.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:url_launcher/url_launcher.dart';
import '../models/order_model.dart';
import '../services/firebase_service.dart';
import 'vitals_entry_screen.dart';

class OrderDetailScreen extends StatelessWidget {
  final OrderModel order;

  const OrderDetailScreen({Key? key, required this.order}) : super(key: key);

  @override
  Widget build(BuildContext context) {
    final FirebaseService service = FirebaseService();

    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      body: SafeArea(
        top: false,
        child: Column(
          children: [
            // Header (Matches Screenshots 6 & 7)
            Container(
              width: double.infinity,
              padding: const EdgeInsets.fromLTRB(16, 48, 16, 16),
              decoration: const BoxDecoration(
                gradient: LinearGradient(
                  colors: [Color(0xFF1D5FD6), Color(0xFF0B3A94)],
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                ),
                borderRadius: BorderRadius.vertical(bottom: Radius.circular(32)),
              ),
              child: Row(
                children: [
                  IconButton(
                    icon: const Icon(Icons.arrow_back, color: Colors.white),
                    onPressed: () => Navigator.pop(context),
                  ),
                  const Expanded(
                    child: Text(
                      "Assignment Details",
                      style: TextStyle(color: Colors.white, fontSize: 20, fontWeight: FontWeight.bold),
                    ),
                  ),
                ],
              ),
            ),

            Expanded(
              child: ListView(
                padding: const EdgeInsets.all(16),
                children: [
                  // Status & Order ID Card
                  Container(
                    padding: const EdgeInsets.all(16),
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: const Color(0xFFE2E8F0)),
                    ),
                    child: Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text("Assignment Status", style: TextStyle(fontSize: 11, color: Colors.grey)),
                            const SizedBox(height: 2),
                            Text(
                              order.status.toUpperCase(),
                              style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: Color(0xFF0B3A94)),
                            ),
                          ],
                        ),
                        Text("#${order.orderId.substring(0, 8).toUpperCase()}", style: const TextStyle(color: Colors.grey, fontFamily: 'monospace', fontWeight: FontWeight.bold)),
                      ],
                    ),
                  ),
                  const SizedBox(height: 12),

                  // Menu Items (100% Clickable)
                  _buildMenuItem(Icons.person_outline, "Patient Details", "Tap to view patient info & contact", () {
                    _showPatientDetailsSheet(context);
                  }),
                  _buildMenuItem(Icons.calendar_today_outlined, "Date-Wise Daily Roster", "Multi-day shift schedule & status", () {
                    _showDailyRosterSheet(context);
                  }),
                  _buildMenuItem(Icons.edit_note_outlined, "Clinical Notes", "Diagnosis, Present & Past History", () {
                    _showClinicalNotesDialog(context, service);
                  }),
                  _buildMenuItem(Icons.assignment_outlined, "Medication Notes", "Doctor prescriptions & instructions", () {
                    _showMedicationNotesSheet(context);
                  }),
                  _buildMenuItem(Icons.monitor_heart_outlined, "Patient Vitals", "Not recorded for this shift", () {
                    Navigator.push(context, MaterialPageRoute(builder: (ctx) => VitalsEntryScreen(orderId: order.orderId, patientName: order.patientName)));
                  }),
                  _buildMenuItem(Icons.access_time_outlined, "Health Timeline", "View & log food, meds & care events", () {
                    _showTimelineDialog(context, service);
                  }),

                  const SizedBox(height: 12),

                  // Visit Location Card
                  Container(
                    padding: const EdgeInsets.all(16),
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: const Color(0xFFE2E8F0)),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Text("VISIT LOCATION", style: TextStyle(fontSize: 11, fontWeight: FontWeight.bold, color: Color(0xFF1D5FD6))),
                        const SizedBox(height: 6),
                        Text(order.address, style: const TextStyle(fontSize: 13, color: Color(0xFF1E293B), height: 1.3)),
                        const SizedBox(height: 12),
                        ElevatedButton(
                          style: ElevatedButton.styleFrom(
                            backgroundColor: const Color(0xFF1D5FD6),
                            minimumSize: const Size.fromHeight(44),
                            shape: const StadiumBorder(),
                            elevation: 0,
                          ),
                          onPressed: () => _openMaps(order.latitude, order.longitude),
                          child: const Text("Open in Maps", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 12),

                  // Patient Feedback Card
                  Container(
                    padding: const EdgeInsets.all(16),
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: const Color(0xFFE2E8F0)),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: const [
                        Text("PATIENT FEEDBACK", style: TextStyle(fontSize: 11, fontWeight: FontWeight.bold, color: Color(0xFF1D5FD6))),
                        SizedBox(height: 6),
                        Text("★★★★★ 5.0", style: TextStyle(fontWeight: FontWeight.bold, fontSize: 14, color: Color(0xFF1D5FD6))),
                        SizedBox(height: 4),
                        Text("No message provided", style: TextStyle(fontSize: 12, color: Colors.grey, fontStyle: FontStyle.italic)),
                      ],
                    ),
                  ),
                  const SizedBox(height: 16),

                  // Swipe to Complete Visit Button
                  GestureDetector(
                    onTap: () => _showOtpDialog(context, service),
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                      decoration: BoxDecoration(
                        color: const Color(0xFF0B3A94),
                        borderRadius: BorderRadius.circular(28),
                      ),
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: const [
                          CircleAvatar(backgroundColor: Colors.white, radius: 16, child: Icon(Icons.chevron_right, color: Color(0xFF0B3A94))),
                          Text("Swipe to Complete Visit »", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold, fontSize: 14)),
                          SizedBox(width: 32),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildMenuItem(IconData icon, String title, String subtitle, VoidCallback onTap) {
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: const Color(0xFFE2E8F0)),
      ),
      child: ListTile(
        onTap: onTap,
        contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
        leading: Container(
          padding: const EdgeInsets.all(8),
          decoration: BoxDecoration(color: const Color(0xFFEFF5FF), borderRadius: BorderRadius.circular(12)),
          child: Icon(icon, color: const Color(0xFF1D5FD6), size: 20),
        ),
        title: Text(title, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14, color: Color(0xFF1E293B))),
        subtitle: Text(subtitle, style: const TextStyle(fontSize: 11, color: Colors.grey)),
        trailing: const Icon(Icons.chevron_right, color: Colors.grey, size: 18),
      ),
    );
  }

  void _showPatientDetailsSheet(BuildContext context) {
    showModalBottomSheet(
      context: context,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(24))),
      builder: (ctx) => Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text("Patient Details - ${order.patientName}", style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: Color(0xFF0B3A94))),
            const SizedBox(height: 12),
            Text("Phone: ${order.patientPhone}", style: const TextStyle(fontSize: 14, fontWeight: FontWeight.bold, color: Color(0xFF1D5FD6))),
            const SizedBox(height: 6),
            Text("Service Type: ${order.serviceType}", style: const TextStyle(fontSize: 13, color: Colors.grey)),
            const SizedBox(height: 6),
            Text("Address: ${order.address}", style: const TextStyle(fontSize: 13, color: Colors.grey)),
            const SizedBox(height: 20),
            ElevatedButton(
              style: ElevatedButton.styleFrom(backgroundColor: const Color(0xFF1D5FD6), minimumSize: const Size.fromHeight(48), shape: const StadiumBorder()),
              onPressed: () async => await launchUrl(Uri.parse("tel:${order.patientPhone}")),
              child: const Text("Call Patient", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
            )
          ],
        ),
      ),
    );
  }

  void _showDailyRosterSheet(BuildContext context) {
    showModalBottomSheet(
      context: context,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(24))),
      builder: (ctx) => Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text("Date-Wise Daily Roster", style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: Color(0xFF0B3A94))),
            const SizedBox(height: 12),
            ListTile(
              leading: const CircleAvatar(backgroundColor: Color(0xFF1D5FD6), child: Text("D5", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold))),
              title: const Text("Day 5 · 2026-12-07 (Today)"),
              subtitle: const Text("12h / Day Shift"),
              trailing: const Chip(label: Text("ACTIVE", style: TextStyle(fontSize: 10, color: Colors.white)), backgroundColor: Color(0xFF1D5FD6)),
            ),
          ],
        ),
      ),
    );
  }

  void _showClinicalNotesDialog(BuildContext context, FirebaseService service) {
    final diagCtrl = TextEditingController(text: order.diagnosis);
    final presCtrl = TextEditingController(text: order.presentHistory);
    final pastCtrl = TextEditingController(text: order.pastHistory);

    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text("Edit Clinical Notes"),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(controller: diagCtrl, decoration: const InputDecoration(labelText: "Diagnosis")),
            TextField(controller: presCtrl, decoration: const InputDecoration(labelText: "Present History")),
            TextField(controller: pastCtrl, decoration: const InputDecoration(labelText: "Past History")),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text("Cancel")),
          ElevatedButton(
            onPressed: () async {
              await service.updateClinicalNotes(order.orderId, diagCtrl.text, presCtrl.text, pastCtrl.text);
              Navigator.pop(ctx);
              ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Clinical notes updated!")));
            },
            child: const Text("Save"),
          )
        ],
      ),
    );
  }

  void _showMedicationNotesSheet(BuildContext context) {
    showModalBottomSheet(
      context: context,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(24))),
      builder: (ctx) => Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: const [
            Text("Doctor Prescriptions & Medication Notes", style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: Color(0xFF0B3A94))),
            SizedBox(height: 12),
            ListTile(
              title: Text("Paracetamol 500mg (Tab)"),
              subtitle: Text("Timing: 1-0-1-0 · After Food"),
            ),
          ],
        ),
      ),
    );
  }

  void _showTimelineDialog(BuildContext context, FirebaseService service) {
    final detailsCtrl = TextEditingController();
    String category = "Care Given";

    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text("Log Health Event"),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            DropdownButton<String>(
              value: category,
              isExpanded: true,
              items: ["Food", "Drink", "Tablet", "Injection", "Care Given"]
                  .map((e) => DropdownMenuItem(value: e, child: Text(e)))
                  .toList(),
              onChanged: (v) => category = v ?? "Care Given",
            ),
            TextField(controller: detailsCtrl, decoration: const InputDecoration(hintText: "Enter care details...")),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text("Cancel")),
          ElevatedButton(
            onPressed: () async {
              if (detailsCtrl.text.trim().isNotEmpty) {
                await service.addTimelineEvent(order.orderId, category, detailsCtrl.text.trim(), "08:30 AM");
                Navigator.pop(ctx);
                ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Health event logged!")));
              }
            },
            child: const Text("Log Event"),
          )
        ],
      ),
    );
  }

  void _showOtpDialog(BuildContext context, FirebaseService service) {
    final controller = TextEditingController();
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text("Complete Visit"),
        content: TextField(
          controller: controller,
          keyboardType: TextInputType.number,
          decoration: const InputDecoration(hintText: "Enter 4-digit OTP"),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text("Cancel")),
          ElevatedButton(
            onPressed: () async {
              final ok = await service.completeVisit(order.orderId, controller.text, order.otp);
              Navigator.pop(ctx);
              ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(ok ? "Visit completed!" : "Invalid OTP!")));
            },
            child: const Text("Verify"),
          ),
        ],
      ),
    );
  }

  void _openMaps(double lat, double lng) async {
    final url = "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng";
    if (await canLaunchUrl(Uri.parse(url))) {
      await launchUrl(Uri.parse(url));
    }
  }
}
