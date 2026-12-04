import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/order_model.dart';
import '../services/firebase_service.dart';

class AssignmentsScreen extends StatefulWidget {
  const AssignmentsScreen({Key? key}) : super(key: key);

  @override
  State<AssignmentsScreen> createState() => _AssignmentsScreenState();
}

class _AssignmentsScreenState extends State<AssignmentsScreen> with SingleTickerProviderStateMixin {
  late TabController _tabController;
  final FirebaseService _service = FirebaseService();

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 3, vsync: this);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFEFF5FF),
      appBar: AppBar(
        backgroundColor: const Color(0xFF1D5FD6),
        elevation: 0,
        title: const Text("My Assignments", style: TextStyle(fontWeight: FontWeight.bold)),
        bottom: TabBar(
          controller: _tabController,
          indicatorColor: Colors.white,
          labelStyle: const TextStyle(fontWeight: FontWeight.bold),
          tabs: const [
            Tab(text: "TODAY"),
            Tab(text: "UPCOMING"),
            Tab(text: "PAST"),
          ],
        ),
      ),
      body: StreamBuilder<List<OrderModel>>(
        stream: _service.streamAllAssignments(),
        builder: (context, snapshot) {
          final allOrders = snapshot.data ?? [];
          final todayStr = DateFormat('yyyy-MM-dd').format(DateTime.now());

          final todayOrders = allOrders.where((o) => o.date == todayStr || o.date.isEmpty).toList();
          final upcomingOrders = allOrders.where((o) => o.date.compareTo(todayStr) > 0).toList();
          final pastOrders = allOrders.where((o) => o.date.compareTo(todayStr) < 0 && o.date.isNotEmpty).toList();

          return TabBarView(
            controller: _tabController,
            children: [
              _buildOrdersList(todayOrders, isTodayTab: true),
              _buildOrdersList(upcomingOrders),
              _buildOrdersList(pastOrders, isPastTab: true),
            ],
          );
        },
      ),
    );
  }

  Widget _buildOrdersList(List<OrderModel> orders, {bool isTodayTab = false, bool isPastTab = false}) {
    if (orders.isEmpty) {
      return const Center(
        child: Text("No assignments found", style: TextStyle(color: Colors.grey)),
      );
    }

    return ListView.builder(
      padding: const EdgeInsets.all(16),
      itemCount: orders.length,
      itemBuilder: (ctx, idx) {
        final item = orders[idx];
        final opacity = isPastTab ? 0.55 : 1.0;

        return Opacity(
          opacity: opacity,
          child: Card(
            margin: const EdgeInsets.only(bottom: 12),
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
            elevation: 2,
            child: ListTile(
              contentPadding: const EdgeInsets.all(14),
              title: Text(
                item.patientName,
                style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16),
              ),
              subtitle: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const SizedBox(height: 4),
                  Text(item.serviceType, style: const TextStyle(color: Color(0xFF1D5FD6), fontWeight: FontWeight.bold, fontSize: 12)),
                  const SizedBox(height: 2),
                  Text(item.address, style: const TextStyle(color: Colors.grey, fontSize: 12)),
                ],
              ),
              trailing: Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: const Color(0xFFDBEAFE),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Text(
                  item.status.toUpperCase(),
                  style: const TextStyle(color: Color(0xFF0B3A94), fontWeight: FontWeight.bold, fontSize: 10),
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}
