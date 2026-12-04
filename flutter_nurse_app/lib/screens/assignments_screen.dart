import 'package:flutter/material.dart';
import '../models/order_model.dart';
import '../services/firebase_service.dart';

class AssignmentsScreen extends StatefulWidget {
  const AssignmentsScreen({Key? key}) : super(key: key);

  @override
  State<AssignmentsScreen> createState() => _AssignmentsScreenState();
}

class _AssignmentsScreenState extends State<AssignmentsScreen> {
  final FirebaseService _service = FirebaseService();
  int _selectedTab = 0; // 0 = Today, 1 = Upcoming

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      body: SafeArea(
        top: false,
        child: Column(
          children: [
            // Blue Header (Matches Screenshot 8)
            Container(
              width: double.infinity,
              padding: const EdgeInsets.fromLTRB(20, 48, 20, 20),
              decoration: const BoxDecoration(
                gradient: LinearGradient(
                  colors: [Color(0xFF1D5FD6), Color(0xFF0B3A94)],
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                ),
                borderRadius: BorderRadius.vertical(bottom: Radius.circular(32)),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text("My Assignments", style: TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.bold)),
                  const SizedBox(height: 4),
                  const Text("Your visits, all in one place", style: TextStyle(color: Colors.white70, fontSize: 13)),
                  const SizedBox(height: 20),

                  // Tabs Pill Container
                  Container(
                    padding: const EdgeInsets.all(4),
                    decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(28)),
                    child: Row(
                      children: [
                        Expanded(
                          child: GestureDetector(
                            onTap: () => setState(() => _selectedTab = 0),
                            child: Container(
                              padding: const EdgeInsets.symmetric(vertical: 10),
                              decoration: BoxDecoration(
                                color: _selectedTab == 0 ? const Color(0xFF1D5FD6) : Colors.transparent,
                                borderRadius: BorderRadius.circular(24),
                              ),
                              child: Center(
                                child: Text(
                                  "Today (1)",
                                  style: TextStyle(
                                    color: _selectedTab == 0 ? Colors.white : const Color(0xFF1E293B),
                                    fontWeight: FontWeight.bold,
                                    fontSize: 13,
                                  ),
                                ),
                              ),
                            ),
                          ),
                        ),
                        Expanded(
                          child: GestureDetector(
                            onTap: () => setState(() => _selectedTab = 1),
                            child: Container(
                              padding: const EdgeInsets.symmetric(vertical: 10),
                              decoration: BoxDecoration(
                                color: _selectedTab == 1 ? const Color(0xFF1D5FD6) : Colors.transparent,
                                borderRadius: BorderRadius.circular(24),
                              ),
                              child: Center(
                                child: Text(
                                  "Upcoming (4)",
                                  style: TextStyle(
                                    color: _selectedTab == 1 ? Colors.white : const Color(0xFF1E293B),
                                    fontWeight: FontWeight.bold,
                                    fontSize: 13,
                                  ),
                                ),
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),

            // Assignments List
            Expanded(
              child: StreamBuilder<List<OrderModel>>(
                stream: _service.streamAllAssignments(),
                builder: (context, snapshot) {
                  final orders = snapshot.data ?? [];

                  return ListView(
                    padding: const EdgeInsets.all(16),
                    children: [
                      // Today's Assignment Card
                      _buildAssignmentCard(
                        header: "Day 5 • 2026-12-04 (Fri) • 12h / Day (Day Shift)",
                        name: "Abishake",
                        service: "General Nursing Care",
                        status: "PENDING",
                        statusColor: const Color(0xFFF59E0B),
                        address: "4/27, Lourd Doss Grotto Rd, Little Mount, Saidapet, Chennai, Tamil Nadu 600015, India",
                        shift: "12h / Day (Day Shift)",
                        isYesterday: false,
                      ),
                      const SizedBox(height: 12),

                      // Yesterday's Assignment Card (55% transparency)
                      _buildAssignmentCard(
                        header: "Yesterday (Day 4) • 2026-12-03 (Thu) • 12h / Day (Day Shift)",
                        name: "Abishake",
                        service: "General Nursing Care",
                        status: "PENDING",
                        statusColor: const Color(0xFFEAB308),
                        address: "4/27, Lourd Doss Grotto Rd, Little Mount, Saidapet, Chennai, Tamil Nadu 600015, India",
                        shift: "12h / Day (Day Shift)",
                        isYesterday: true,
                      ),
                    ],
                  );
                },
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildAssignmentCard({
    required String header,
    required String name,
    required String service,
    required String status,
    required Color statusColor,
    required String address,
    required String shift,
    required bool isYesterday,
  }) {
    return Opacity(
      opacity: isYesterday ? 0.55 : 1.0,
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: const Color(0xFFE2E8F0)),
          boxShadow: const [BoxShadow(color: Colors.black12, blurRadius: 4, offset: Offset(0, 2))],
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Shift Header Pill
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
              decoration: BoxDecoration(
                color: const Color(0xFFEFF5FF),
                borderRadius: BorderRadius.circular(12),
              ),
              child: Text(
                header,
                style: const TextStyle(color: Color(0xFF1D5FD6), fontSize: 11, fontWeight: FontWeight.bold),
              ),
            ),
            const SizedBox(height: 12),

            Row(
              children: [
                CircleAvatar(
                  radius: 20,
                  backgroundColor: const Color(0xFF1D5FD6),
                  child: Text(name[0], style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(name, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16, color: Color(0xFF1E293B))),
                      Text(service, style: const TextStyle(color: Color(0xFF1D5FD6), fontSize: 12, fontWeight: FontWeight.bold)),
                    ],
                  ),
                ),
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                  decoration: BoxDecoration(
                    color: statusColor.withOpacity(0.15),
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: Text(
                    status,
                    style: TextStyle(color: statusColor, fontWeight: FontWeight.bold, fontSize: 10),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),

            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Icon(Icons.location_on_outlined, color: Color(0xFF1D5FD6), size: 16),
                const SizedBox(width: 6),
                Expanded(child: Text(address, style: const TextStyle(color: Color(0xFF64748B), fontSize: 12, height: 1.3))),
              ],
            ),
            const SizedBox(height: 6),

            Row(
              children: [
                const Icon(Icons.access_time, color: Color(0xFF64748B), size: 16),
                const SizedBox(width: 6),
                Text("Assigned Shift: $shift", style: const TextStyle(color: Color(0xFF64748B), fontSize: 11)),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
