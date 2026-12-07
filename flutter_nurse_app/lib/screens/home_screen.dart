import 'package:flutter/material.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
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

  @override
  Widget build(BuildContext context) {
    final user = _service.currentUser;

    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      body: SafeArea(
        top: false,
        child: StreamBuilder<DocumentSnapshot>(
          stream: user != null ? _service.db.collection('nurses').doc(user.uid).snapshots() : const Stream.empty(),
          builder: (context, nurseSnap) {
            final nurseData = nurseSnap.data?.data() as Map<String, dynamic>? ?? {};
            final nurseName = nurseData['name'] ?? nurseData['fullName'] ?? (user?.email?.split('@')[0] ?? 'Nurse');
            final nurseId = (user?.uid ?? 'M9HBHW').substring(0, 6).toUpperCase();
            final profilePicUrl = (nurseData['profileImageUrl'] ?? nurseData['photoUrl'] ?? '').toString();
            final rating = (nurseData['rating'] ?? 3.6).toDouble();
            final isOnDuty = nurseData['onDuty'] ?? true;

            return Column(
              children: [
                // Top Gradient Blue Header (Matches Android App Exactly)
                Container(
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
                    children: [
                      Row(
                        children: [
                          // Real Nurse DP from Firebase
                          Container(
                            width: 46,
                            height: 46,
                            decoration: BoxDecoration(
                              shape: BoxShape.circle,
                              border: Border.all(color: Colors.white, width: 2),
                            ),
                            child: ClipOval(
                              child: profilePicUrl.isNotEmpty
                                  ? Image.network(
                                      profilePicUrl,
                                      fit: BoxFit.cover,
                                      errorBuilder: (c, e, s) => const CircleAvatar(
                                        backgroundColor: Colors.white24,
                                        child: Icon(Icons.person, color: Colors.white, size: 24),
                                      ),
                                    )
                                  : const CircleAvatar(
                                      backgroundColor: Colors.white24,
                                      child: Icon(Icons.person, color: Colors.white, size: 24),
                                    ),
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  "Welcome, $nurseName",
                                  style: const TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.bold),
                                ),
                                Text(
                                  "ID: $nurseId",
                                  style: const TextStyle(color: Colors.white70, fontSize: 11, fontFamily: 'monospace'),
                                ),
                              ],
                            ),
                          ),
                          // Duty Toggle Pill
                          GestureDetector(
                            onTap: () {
                              _service.setDutyState(!isOnDuty);
                            },
                            child: Container(
                              padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
                              decoration: BoxDecoration(
                                color: Colors.white,
                                borderRadius: BorderRadius.circular(24),
                              ),
                              child: Row(
                                children: [
                                  Container(
                                    width: 8,
                                    height: 8,
                                    decoration: BoxDecoration(
                                      shape: BoxShape.circle,
                                      color: isOnDuty ? const Color(0xFF1D5FD6) : Colors.grey,
                                    ),
                                  ),
                                  const SizedBox(width: 6),
                                  Text(
                                    isOnDuty ? "ON DUTY" : "OFF DUTY",
                                    style: const TextStyle(
                                      color: Color(0xFF0B3A94),
                                      fontSize: 11,
                                      fontWeight: FontWeight.bold,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 20),

                      // Stats Pill Card Container
                      Container(
                        padding: const EdgeInsets.symmetric(vertical: 14, horizontal: 16),
                        decoration: BoxDecoration(
                          color: Colors.white.withOpacity(0.15),
                          borderRadius: BorderRadius.circular(20),
                        ),
                        child: Row(
                          mainAxisAlignment: MainAxisAlignment.spaceAround,
                          children: [
                            _buildStatItem("1", "Today's Visits"),
                            Container(width: 1, height: 28, color: Colors.white30),
                            _buildStatItem("${rating.toStringAsFixed(1)} ★", "Avg Rating"),
                            Container(width: 1, height: 28, color: Colors.white30),
                            _buildStatItem("1", "Active Visit"),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),

                // Google Map & Active Visit Card
                Expanded(
                  child: StreamBuilder<List<OrderModel>>(
                    stream: _service.streamActiveOrders(),
                    builder: (context, snapshot) {
                      final orders = snapshot.data ?? [];

                      return Stack(
                        children: [
                          // Google Map
                          GoogleMap(
                            initialCameraPosition: const CameraPosition(
                              target: LatLng(13.0827, 80.2707),
                              zoom: 14,
                            ),
                            markers: orders.map((o) {
                              return Marker(
                                markerId: MarkerId(o.orderId),
                                position: LatLng(o.latitude, o.longitude),
                                infoWindow: InfoWindow(title: o.patientName),
                              );
                            }).toSet(),
                          ),

                          // Floating Active Visit Action Card
                          if (orders.isNotEmpty)
                            Positioned(
                              left: 16,
                              right: 16,
                              bottom: 16,
                              child: _buildActiveOrderCard(orders),
                            ),
                        ],
                      );
                    },
                  ),
                ),
              ],
            );
          },
        ),
      ),
    );
  }

  Widget _buildStatItem(String val, String label) {
    return Column(
      children: [
        Text(val, style: const TextStyle(color: Colors.white, fontSize: 16, fontWeight: FontWeight.bold)),
        const SizedBox(height: 2),
        Text(label, style: const TextStyle(color: Colors.white70, fontSize: 10)),
      ],
    );
  }

  Widget _buildActiveOrderCard(List<OrderModel> orders) {
    if (_currentIndex >= orders.length) _currentIndex = 0;
    final order = orders[_currentIndex];

    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        color: const Color(0xFFEFF5FF),
        borderRadius: BorderRadius.circular(22),
        border: Border.all(color: const Color(0xFFDBEAFE)),
        boxShadow: const [BoxShadow(color: Colors.black12, blurRadius: 8, offset: Offset(0, 4))],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            orders.length > 1 ? "ACTIVE VISIT (${_currentIndex + 1} of ${orders.length})" : "ACTIVE VISIT",
            style: const TextStyle(color: Color(0xFF1D5FD6), fontWeight: FontWeight.bold, fontSize: 11, letterSpacing: 0.8),
          ),
          const SizedBox(height: 6),
          Text(
            order.patientName,
            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: Color(0xFF1E293B)),
          ),
          const SizedBox(height: 4),
          Text(
            order.address,
            style: const TextStyle(fontSize: 12, color: Color(0xFF64748B), height: 1.3),
          ),
          const SizedBox(height: 16),

          // Flat Action Buttons
          Row(
            children: [
              Expanded(
                child: ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color(0xFF1D5FD6),
                    elevation: 0,
                    shape: const StadiumBorder(),
                    padding: const EdgeInsets.symmetric(vertical: 12),
                  ),
                  onPressed: () => _openNavigation(order),
                  child: const Text("Navigate", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color(0xFFEFF5FF),
                    elevation: 0,
                    shape: const StadiumBorder(),
                  ),
                  onPressed: () => _callPatient(order.patientPhone),
                  child: const Text("Call", style: TextStyle(color: Color(0xFF0B3A94), fontWeight: FontWeight.bold)),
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
                  child: const Text("Complete", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
                ),
              ),
            ],
          ),

          // Dots
          if (orders.length > 1) ...[
            const SizedBox(height: 10),
            Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: List.generate(orders.length, (index) {
                return Container(
                  margin: const EdgeInsets.symmetric(horizontal: 3),
                  width: 8,
                  height: 8,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: index == _currentIndex ? const Color(0xFF1D5FD6) : Colors.grey.shade300,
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
              final ok = await _service.completeVisit(order.orderId, controller.text, order.otp);
              Navigator.pop(ctx);
              ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(ok ? "Visit completed!" : "Invalid OTP!")));
            },
            child: const Text("Verify"),
          ),
        ],
      ),
    );
  }
}
