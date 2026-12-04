import 'package:flutter/material.dart';
import 'package:google_maps_flutter/google_maps_flutter.dart';
import 'package:url_launcher/url_launcher.dart';
import '../models/order_model.dart';
import '../services/firebase_service.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({Key? key}) : super(key: key);

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  final FirebaseService _service = FirebaseService();
  int _currentIndex = 0;
  bool _isOnDuty = false;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFEFF5FF),
      appBar: AppBar(
        backgroundColor: const Color(0xFF1D5FD6),
        elevation: 0,
        title: const Text(
          "Nivaraone Nurse",
          style: TextStyle(fontWeight: FontWeight.bold, fontSize: 18),
        ),
        actions: [
          Row(
            children: [
              Text(
                _isOnDuty ? "ON DUTY" : "OFF DUTY",
                style: const TextStyle(
                  fontSize: 11,
                  fontWeight: FontWeight.bold,
                  color: Colors.white,
                ),
              ),
              Switch(
                value: _isOnDuty,
                activeColor: Colors.lightGreenAccent,
                onChanged: (val) {
                  setState(() => _isOnDuty = val);
                  _service.setDutyState(val);
                },
              ),
            ],
          ),
        ],
      ),
      body: StreamBuilder<List<OrderModel>>(
        stream: _service.streamActiveOrders(),
        builder: (context, snapshot) {
          final orders = snapshot.data ?? [];

          return Column(
            children: [
              // Top Map Section
              Expanded(
                child: GoogleMap(
                  initialCameraPosition: const CameraPosition(
                    target: LatLng(13.0827, 80.2707),
                    zoom: 13,
                  ),
                  markers: orders.map((o) {
                    return Marker(
                      markerId: MarkerId(o.orderId),
                      position: LatLng(o.latitude, o.longitude),
                      infoWindow: InfoWindow(title: o.patientName),
                    );
                  }).toSet(),
                ),
              ),

              // Active Visit Action Card (Identical to Android App Design)
              if (orders.isNotEmpty) _buildActiveOrderCard(orders),
            ],
          );
        },
      ),
    );
  }

  Widget _buildActiveOrderCard(List<OrderModel> orders) {
    if (_currentIndex >= orders.length) _currentIndex = 0;
    final order = orders[_currentIndex];

    return Container(
      margin: const EdgeInsets.all(16),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: const Color(0xFFEFF5FF),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: const Color(0xFFDBEAFE)),
        boxShadow: const [
          BoxShadow(
            color: Colors.black12,
            blurRadius: 4,
            offset: Offset(0, 2),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                orders.length > 1
                    ? "ACTIVE VISIT (${_currentIndex + 1} of ${orders.length})"
                    : "ACTIVE VISIT",
                style: const TextStyle(
                  color: Color(0xFF1D5FD6),
                  fontWeight: FontWeight.bold,
                  fontSize: 12,
                  letterSpacing: 0.8,
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                decoration: BoxDecoration(
                  color: const Color(0xFFDBEAFE),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Text(
                  order.status.toUpperCase(),
                  style: const TextStyle(
                    color: Color(0xFF0B3A94),
                    fontSize: 10,
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            order.patientName,
            style: const TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.bold,
              color: Color(0xFF1E293B),
            ),
          ),
          const SizedBox(height: 2),
          Text(
            order.address,
            style: const TextStyle(fontSize: 12, color: Color(0xFF64748B)),
          ),
          const SizedBox(height: 14),

          // Flat Unelevated Action Buttons
          Row(
            children: [
              Expanded(
                child: ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color(0xFF1D5FD6),
                    elevation: 0,
                    shape: const StadiumBorder(),
                  ),
                  onPressed: () => _openNavigation(order),
                  child: const Text("Navigate"),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color(0xFFDBEAFE),
                    elevation: 0,
                    shape: const StadiumBorder(),
                  ),
                  onPressed: () => _callPatient(order.patientPhone),
                  child: const Text(
                    "Call",
                    style: TextStyle(color: Color(0xFF0B3A94)),
                  ),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color(0xFF0B3A94),
                    elevation: 0,
                    shape: const StadiumBorder(),
                  ),
                  onPressed: () => _showOtpDialog(order),
                  child: const Text("Complete"),
                ),
              ),
            ],
          ),

          // Indicator Dots
          if (orders.length > 1) ...[
            const SizedBox(height: 10),
            Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: List.generate(orders.length, (index) {
                final isSelected = index == _currentIndex;
                return Container(
                  margin: const EdgeInsets.symmetric(horizontal: 3),
                  width: 8,
                  height: 8,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: isSelected ? const Color(0xFF1D5FD6) : Colors.grey,
                  ),
                );
              }),
            ),
          ]
        ],
      ),
    );
  }

  void _openNavigation(OrderModel order) async {
    final url = "https://www.google.com/maps/dir/?api=1&destination=${order.latitude},${order.longitude}";
    if (await canLaunchUrl(Uri.parse(url))) {
      await launchUrl(Uri.parse(url));
    }
  }

  void _callPatient(String phone) async {
    if (phone.isNotEmpty) {
      await launchUrl(Uri.parse("tel:$phone"));
    }
  }

  void _showOtpDialog(OrderModel order) {
    final TextEditingController otpController = TextEditingController();
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text("Complete Visit"),
        content: TextField(
          controller: otpController,
          keyboardType: TextInputType.number,
          decoration: const InputDecoration(hintText: "Enter 4-digit OTP"),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text("Cancel"),
          ),
          ElevatedButton(
            onPressed: () async {
              final ok = await _service.completeVisit(
                  order.orderId, otpController.text, order.otp);
              Navigator.pop(ctx);
              ScaffoldMessenger.of(context).showSnackBar(
                SnackBar(
                  content: Text(ok ? "Visit completed!" : "Invalid OTP!"),
                ),
              );
            },
            child: const Text("Verify & Complete"),
          ),
        ],
      ),
    );
  }
}
