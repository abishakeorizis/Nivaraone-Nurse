import 'package:flutter/material.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:url_launcher/url_launcher.dart';
import '../services/firebase_service.dart';
import 'login_screen.dart';

class ProfileScreen extends StatelessWidget {
  const ProfileScreen({Key? key}) : super(key: key);

  @override
  Widget build(BuildContext context) {
    final FirebaseService service = FirebaseService();
    final user = service.currentUser;

    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      body: SafeArea(
        top: false,
        child: StreamBuilder<DocumentSnapshot>(
          stream: user != null ? service.db.collection('nurses').doc(user.uid).snapshots() : const Stream.empty(),
          builder: (context, snapshot) {
            final data = snapshot.data?.data() as Map<String, dynamic>? ?? {};
            final nurseName = data['name'] ?? data['fullName'] ?? 'abi';
            final phone = data['phone'] ?? '7598969059';
            final rating = (data['rating'] ?? 3.6).toDouble();
            final profilePicUrl = (data['profileImageUrl'] ?? data['photoUrl'] ?? '').toString();
            final totalVisits = data['totalOrders'] ?? 36;
            final completedVisits = data['completedOrders'] ?? 27;
            final pendingVisits = data['pendingOrders'] ?? 9;

            return Column(
              children: [
                // Top Blue Profile Header (Matches Screenshot 1)
                Container(
                  width: double.infinity,
                  padding: const EdgeInsets.fromLTRB(20, 48, 20, 24),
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
                      // Avatar with Camera Icon
                      Stack(
                        children: [
                          Container(
                            width: 76,
                            height: 76,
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
                                        child: Icon(Icons.person, size: 44, color: Colors.white),
                                      ),
                                    )
                                  : const CircleAvatar(
                                      backgroundColor: Colors.white24,
                                      child: Icon(Icons.person, size: 44, color: Colors.white),
                                    ),
                            ),
                          ),
                          Positioned(
                            right: 0,
                            bottom: 0,
                            child: Container(
                              padding: const EdgeInsets.all(5),
                              decoration: BoxDecoration(
                                color: Colors.white,
                                shape: BoxShape.circle,
                                border: Border.all(color: const Color(0xFF1D5FD6), width: 1.5),
                              ),
                              child: const Icon(Icons.camera_alt_outlined, color: Color(0xFF1D5FD6), size: 14),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 10),
                      Text(nurseName, style: const TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.bold)),
                      const SizedBox(height: 2),
                      Text(phone, style: const TextStyle(color: Colors.white70, fontSize: 13)),
                      const SizedBox(height: 8),

                      // Rating Pill
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 4),
                        decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(16)),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Text("${rating.toStringAsFixed(1)} ", style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 12, color: Color(0xFF1E293B))),
                            const Text("★★★★", style: TextStyle(color: Color(0xFF1D5FD6), fontSize: 12)),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),

                Expanded(
                  child: ListView(
                    padding: const EdgeInsets.all(16),
                    children: [
                      // Stat Cards Row
                      Container(
                        padding: const EdgeInsets.symmetric(vertical: 16, horizontal: 12),
                        decoration: BoxDecoration(
                          color: Colors.white,
                          borderRadius: BorderRadius.circular(20),
                          border: Border.all(color: const Color(0xFFE2E8F0)),
                          boxShadow: const [BoxShadow(color: Colors.black12, blurRadius: 4, offset: Offset(0, 2))],
                        ),
                        child: Row(
                          mainAxisAlignment: MainAxisAlignment.spaceAround,
                          children: [
                            _buildStat("$totalVisits", "Total Visits"),
                            Container(width: 1, height: 28, color: const Color(0xFFE2E8F0)),
                            _buildStat("$completedVisits", "Completed"),
                            Container(width: 1, height: 28, color: const Color(0xFFE2E8F0)),
                            _buildStat("$pendingVisits", "Pending"),
                          ],
                        ),
                      ),
                      const SizedBox(height: 16),

                      // Menu List Items Container
                      Container(
                        decoration: BoxDecoration(
                          color: Colors.white,
                          borderRadius: BorderRadius.circular(20),
                          border: Border.all(color: const Color(0xFFE2E8F0)),
                        ),
                        child: Column(
                          children: [
                            _buildProfileMenuItem(context, Icons.calendar_month_outlined, "My Visits & Roster", () {
                              ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Opening Roster & Visits...")));
                            }),
                            const Divider(height: 1, color: Color(0xFFF1F5F9)),
                            _buildProfileMenuItem(context, Icons.settings_outlined, "Profile & Account Settings", () {
                              ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Profile Settings...")));
                            }),
                            const Divider(height: 1, color: Color(0xFFF1F5F9)),
                            _buildProfileMenuItem(context, Icons.notifications_none_outlined, "Duty Notifications", () {
                              ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Notifications enabled.")));
                            }),
                            const Divider(height: 1, color: Color(0xFFF1F5F9)),
                            _buildProfileMenuItem(context, Icons.help_outline, "Help & Support", () async {
                              await launchUrl(Uri.parse("tel:7598969059"));
                            }),
                          ],
                        ),
                      ),
                      const SizedBox(height: 24),

                      // Logout Red Outlined Button (Clear stack to Login)
                      OutlinedButton.icon(
                        style: OutlinedButton.styleFrom(
                          minimumSize: const Size.fromHeight(50),
                          shape: const StadiumBorder(),
                          side: const BorderSide(color: Color(0xFFDC2626), width: 1.5),
                        ),
                        onPressed: () async {
                          await FirebaseAuth.instance.signOut();
                          if (context.mounted) {
                            Navigator.pushAndRemoveUntil(
                              context,
                              MaterialPageRoute(builder: (ctx) => const LoginScreen()),
                              (route) => false,
                            );
                          }
                        },
                        icon: const Icon(Icons.logout, color: Color(0xFFDC2626), size: 18),
                        label: const Text("Logout", style: TextStyle(color: Color(0xFFDC2626), fontWeight: FontWeight.bold, fontSize: 14)),
                      ),
                    ],
                  ),
                ),
              ],
            );
          },
        ),
      ),
    );
  }

  Widget _buildStat(String val, String label) {
    return Column(
      children: [
        Text(val, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: Color(0xFF1D5FD6))),
        const SizedBox(height: 2),
        Text(label, style: const TextStyle(fontSize: 11, color: Color(0xFF64748B))),
      ],
    );
  }

  Widget _buildProfileMenuItem(BuildContext context, IconData icon, String title, VoidCallback onTap) {
    return ListTile(
      onTap: onTap,
      leading: Container(
        padding: const EdgeInsets.all(8),
        decoration: BoxDecoration(color: const Color(0xFFEFF5FF), borderRadius: BorderRadius.circular(12)),
        child: Icon(icon, color: const Color(0xFF1D5FD6), size: 20),
      ),
      title: Text(title, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14, color: Color(0xFF1E293B))),
      trailing: const Icon(Icons.chevron_right, color: Colors.grey, size: 18),
    );
  }
}
