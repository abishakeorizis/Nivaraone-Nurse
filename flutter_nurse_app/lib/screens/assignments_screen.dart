import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/order_model.dart';
import '../services/firebase_service.dart';
import 'order_detail_screen.dart';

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
    final now = DateTime.now();
    final todayStr = DateFormat('yyyy-MM-dd').format(now);
    final yesterdayStr = DateFormat('yyyy-MM-dd').format(now.subtract(const Duration(days: 1)));

    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      body: SafeArea(
        top: false,
        child: Column(
          children: [
            // Blue Header (Matches Screenshot 4)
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
                    child: StreamBuilder<List<OrderModel>>(
                      stream: _service.streamAllAssignments(),
                      builder: (context, snapshot) {
                        final allOrders = snapshot.data ?? [];
                        final todayCount = allOrders.where((o) => o.date == todayStr || o.date == yesterdayStr || o.date.isEmpty).length;
                        final upcomingCount = allOrders.where((o) => o.date.compareTo(todayStr) > 0).length;

                        return Row(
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
                                      "Today ($todayCount)",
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
                                      "Upcoming ($upcomingCount)",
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
                        );
                      },
                    ),
                  ),
                ],
              ),
            ),

            // Live Assignments List from Firestore
            Expanded(
              child: StreamBuilder<List<OrderModel>>(
                stream: _service.streamAllAssignments(),
                builder: (context, snapshot) {
                  if (snapshot.connectionState == ConnectionState.waiting) {
                    return const Center(child: CircularProgressIndicator(color: Color(0xFF1D5FD6)));
                  }

                  final allOrders = snapshot.data ?? [];

                  if (_selectedTab == 0) {
                    // Today Tab: Shows Today's visits & Yesterday's visits with 55% transparency
                    final todayOrders = allOrders.where((o) => o.date == todayStr || o.date.isEmpty).toList();
                    final yesterdayOrders = allOrders.where((o) => o.date == yesterdayStr).toList();

                    if (todayOrders.isEmpty && yesterdayOrders.isEmpty) {
                      return _buildEmptyState("No assignments for today ($todayStr)");
                    }

                    return ListView(
                      padding: const EdgeInsets.all(16),
                      children: [
                        ...todayOrders.map((order) => _buildClickableOrderCard(context, order, isYesterday: false)),
                        if (yesterdayOrders.isNotEmpty) ...[
                          const SizedBox(height: 12),
                          ...yesterdayOrders.map((order) => _buildClickableOrderCard(context, order, isYesterday: true)),
                        ]
                      ],
                    );
                  } else {
                    // Upcoming Tab
                    final upcomingOrders = allOrders.where((o) => o.date.compareTo(todayStr) > 0).toList();

                    if (upcomingOrders.isEmpty) {
                      return _buildEmptyState("No upcoming assignments scheduled");
                    }

                    return ListView.builder(
                      padding: const EdgeInsets.all(16),
                      itemCount: upcomingOrders.length,
                      itemBuilder: (ctx, idx) => _buildClickableOrderCard(context, upcomingOrders[idx], isYesterday: false),
                    );
                  }
                },
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildEmptyState(String text) {
    return Center(
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Icon(Icons.assignment_outlined, color: Colors.grey, size: 48),
          const SizedBox(height: 12),
          Text(text, style: const TextStyle(color: Colors.grey, fontSize: 13, fontWeight: FontWeight.bold)),
        ],
      ),
    );
  }

  Widget _buildClickableOrderCard(BuildContext context, OrderModel order, {required bool isYesterday}) {
    final statusColor = order.status == 'completed'
        ? Colors.green
        : order.status == 'in_progress'
            ? const Color(0xFF1D5FD6)
            : const Color(0xFFF59E0B);

    return GestureDetector(
      onTap: () {
        Navigator.push(
          context,
          MaterialPageRoute(builder: (ctx) => OrderDetailScreen(order: order)),
        );
      },
      child: Opacity(
        opacity: isYesterday ? 0.55 : 1.0,
        child: Container(
          margin: const EdgeInsets.only(bottom: 12),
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
              // Header Pill
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                decoration: BoxDecoration(
                  color: const Color(0xFFEFF5FF),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Text(
                  isYesterday ? "Yesterday · ${order.date}" : "Date: ${order.date.isNotEmpty ? order.date : DateFormat('yyyy-MM-dd').format(DateTime.now())}",
                  style: const TextStyle(color: Color(0xFF1D5FD6), fontSize: 11, fontWeight: FontWeight.bold),
                ),
              ),
              const SizedBox(height: 12),

              Row(
                children: [
                  CircleAvatar(
                    radius: 20,
                    backgroundColor: const Color(0xFF1D5FD6),
                    child: Text(
                      order.patientName.isNotEmpty ? order.patientName[0].toUpperCase() : "P",
                      style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(order.patientName, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16, color: Color(0xFF1E293B))),
                        Text(order.serviceType, style: const TextStyle(color: Color(0xFF1D5FD6), fontSize: 12, fontWeight: FontWeight.bold)),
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
                      order.status.toUpperCase(),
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
                  Expanded(child: Text(order.address, style: const TextStyle(color: Color(0xFF64748B), fontSize: 12, height: 1.3))),
                ],
              ),
              const SizedBox(height: 6),

              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Row(
                    children: [
                      const Icon(Icons.access_time, color: Color(0xFF64748B), size: 16),
                      const SizedBox(width: 6),
                      const Text("Assigned Shift: Day Shift", style: TextStyle(color: Color(0xFF64748B), fontSize: 11)),
                    ],
                  ),
                  const Icon(Icons.chevron_right, color: Color(0xFF1D5FD6), size: 20),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
