import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';
import '../models/order_model.dart';
import 'vitals_entry_screen.dart';

class OrderDetailScreen extends StatelessWidget {
  final OrderModel order;

  const OrderDetailScreen({Key? key, required this.order}) : super(key: key);

  @override
  Widget build(BuildContext context) {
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
                        Text("#${order.orderId.substring(0, 8).toUpperCase()}", style: const TextStyle(color: Colors.grey, fontFamily: 'monospace')),
                      ],
                    ),
                  ),
                  const SizedBox(height: 12),

                  // Menu Items
                  _buildMenuItem(Icons.person_outline, "Patient Details", "Tap to view patient info & contact", () {}),
                  _buildMenuItem(Icons.calendar_today_outlined, "Date-Wise Daily Roster", "Multi-day shift schedule & status", () {}),
                  _buildMenuItem(Icons.edit_note_outlined, "Clinical Notes", "Diagnosis, Present & Past History", () {}),
                  _buildMenuItem(Icons.assignment_outlined, "Medication Notes", "Doctor prescriptions & instructions", () {}),
                  _buildMenuItem(Icons.monitor_heart_outlined, "Patient Vitals", "Not recorded for this shift", () {
                    Navigator.push(context, MaterialPageRoute(builder: (ctx) => VitalsEntryScreen(orderId: order.orderId, patientName: order.patientName)));
                  }),
                  _buildMenuItem(Icons.access_time_outlined, "Health Timeline", "View & log food, meds & care events", () {}),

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
                  Container(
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

  void _openMaps(double lat, double lng) async {
    final url = "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng";
    if (await canLaunchUrl(Uri.parse(url))) {
      await launchUrl(Uri.parse(url));
    }
  }
}
