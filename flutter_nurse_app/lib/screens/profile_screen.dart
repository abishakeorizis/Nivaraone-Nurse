import 'package:flutter/material.dart';
import '../services/firebase_service.dart';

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
        child: Column(
          children: [
            // Top Blue Profile Header (Matches Screenshot 3)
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
                      const CircleAvatar(
                        radius: 36,
                        backgroundColor: Colors.white24,
                        child: Icon(Icons.person, size: 44, color: Colors.white),
                      ),
                      Positioned(
                        right: 0,
                        bottom: 0,
                        child: Container(
                          padding: const EdgeInsets.all(4),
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
                  Text(user?.email?.split('@')[0] ?? "abi", style: const TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.bold)),
                  const SizedBox(height: 2),
                  const Text("7598969059", style: TextStyle(color: Colors.white70, fontSize: 13)),
                  const SizedBox(height: 8),

                  // Rating Pill
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 4),
                    decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(16)),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: const [
                        Text("3.6 ", style: TextStyle(fontWeight: FontWeight.bold, fontSize: 12, color: Color(0xFF1E293B))),
                        Text("★★★★", style: TextStyle(color: Color(0xFF1D5FD6), fontSize: 12)),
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
                        _buildStat("36", "Total Visits"),
                        Container(width: 1, height: 28, color: const Color(0xFFE2E8F0)),
                        _buildStat("27", "Completed"),
                        Container(width: 1, height: 28, color: const Color(0xFFE2E8F0)),
                        _buildStat("9", "Pending"),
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
                        _buildProfileMenuItem(Icons.calendar_month_outlined, "My Visits & Roster"),
                        const Divider(height: 1, color: Color(0xFFF1F5F9)),
                        _buildProfileMenuItem(Icons.settings_outlined, "Profile & Account Settings"),
                        const Divider(height: 1, color: Color(0xFFF1F5F9)),
                        _buildProfileMenuItem(Icons.notifications_none_outlined, "Duty Notifications"),
                        const Divider(height: 1, color: Color(0xFFF1F5F9)),
                        _buildProfileMenuItem(Icons.help_outline, "Help & Support"),
                      ],
                    ),
                  ),
                  const SizedBox(height: 24),

                  // Logout Red Outlined Button
                  OutlinedButton.icon(
                    style: OutlinedButton.styleFrom(
                      minimumSize: const Size.fromHeight(50),
                      shape: const StadiumBorder(),
                      side: const BorderSide(color: Color(0xFFDC2626), width: 1.5),
                    ),
                    onPressed: () => service.auth.signOut(),
                    icon: const Icon(Icons.logout, color: Color(0xFFDC2626), size: 18),
                    label: const Text("Logout", style: TextStyle(color: Color(0xFFDC2626), fontWeight: FontWeight.bold, fontSize: 14)),
                  ),
                ],
              ),
            ),
          ],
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

  Widget _buildProfileMenuItem(IconData icon, String title) {
    return ListTile(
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
