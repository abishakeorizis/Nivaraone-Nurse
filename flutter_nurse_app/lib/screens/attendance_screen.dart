import 'package:flutter/material.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:geolocator/geolocator.dart';
import 'package:intl/intl.dart';
import '../services/firebase_service.dart';

class AttendanceScreen extends StatefulWidget {
  const AttendanceScreen({Key? key}) : super(key: key);

  @override
  State<AttendanceScreen> createState() => _AttendanceScreenState();
}

class _AttendanceScreenState extends State<AttendanceScreen> {
  final FirebaseService _service = FirebaseService();
  Position? _currentPosition;
  bool _loading = false;

  @override
  void initState() {
    super.initState();
    _fetchLocation();
  }

  Future<void> _fetchLocation() async {
    bool serviceEnabled = await Geolocator.isLocationServiceEnabled();
    if (!serviceEnabled) return;

    LocationPermission permission = await Geolocator.checkPermission();
    if (permission == LocationPermission.denied) {
      permission = await Geolocator.requestPermission();
      if (permission == LocationPermission.denied) return;
    }

    final pos = await Geolocator.getCurrentPosition();
    setState(() => _currentPosition = pos);
  }

  @override
  Widget build(BuildContext context) {
    final now = DateTime.now();
    final dateDisplay = DateFormat('EEEE, dd MMMM yyyy').format(now);
    final todayStr = DateFormat('yyyy-MM-dd').format(now);
    final uid = _service.currentUser?.uid;
    final docId = uid != null ? "${uid}_${todayStr.replaceAll('-', '')}" : "";

    return Scaffold(
      backgroundColor: const Color(0xFFF8FAFC),
      body: SafeArea(
        top: false,
        child: Column(
          children: [
            // Header (Matches Screenshot 2)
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
                  const Text("Attendance", style: TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.bold)),
                  const SizedBox(height: 4),
                  Row(
                    children: [
                      const Icon(Icons.calendar_month, color: Colors.white70, size: 14),
                      const SizedBox(width: 4),
                      Text(dateDisplay, style: const TextStyle(color: Colors.white70, fontSize: 13)),
                    ],
                  ),
                ],
              ),
            ),

            Expanded(
              child: ListView(
                padding: const EdgeInsets.all(16),
                children: [
                  // Current Location Card
                  Container(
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
                        Row(
                          children: const [
                            Icon(Icons.location_on_outlined, color: Color(0xFF1D5FD6), size: 18),
                            SizedBox(width: 6),
                            Text("Current Location", style: TextStyle(fontSize: 13, fontWeight: FontWeight.bold, color: Color(0xFF1E293B))),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          _currentPosition != null
                              ? "GPS: ${_currentPosition!.latitude.toStringAsFixed(4)}, ${_currentPosition!.longitude.toStringAsFixed(4)} (Chennai, TN)"
                              : "Fetching GPS location...",
                          style: const TextStyle(fontSize: 13, color: Color(0xFF64748B), height: 1.3),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 16),

                  // PUNCH IN Button
                  ElevatedButton.icon(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: const Color(0xFF1D5FD6),
                      minimumSize: const Size.fromHeight(52),
                      shape: const StadiumBorder(),
                      elevation: 0,
                    ),
                    onPressed: _loading ? null : () => _handlePunch(true),
                    icon: const Icon(Icons.login, color: Colors.white, size: 20),
                    label: const Text("PUNCH IN", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold, fontSize: 14)),
                  ),
                  const SizedBox(height: 12),

                  // PUNCH OUT Outlined Button
                  OutlinedButton.icon(
                    style: OutlinedButton.styleFrom(
                      minimumSize: const Size.fromHeight(52),
                      shape: const StadiumBorder(),
                      side: const BorderSide(color: Color(0xFFDC2626), width: 1.5),
                    ),
                    onPressed: _loading ? null : () => _handlePunch(false),
                    icon: const Icon(Icons.logout, color: Color(0xFFDC2626), size: 20),
                    label: const Text("PUNCH OUT", style: TextStyle(color: Color(0xFFDC2626), fontWeight: FontWeight.bold, fontSize: 14)),
                  ),
                  const SizedBox(height: 20),

                  // Real-time Today's Summary Card from Firestore
                  StreamBuilder<DocumentSnapshot>(
                    stream: docId.isNotEmpty ? _service.db.collection('attendance').doc(docId).snapshots() : const Stream.empty(),
                    builder: (context, snapshot) {
                      final data = snapshot.data?.data() as Map<String, dynamic>? ?? {};
                      final inTs = data['punchInTime'] as Timestamp?;
                      final outTs = data['punchOutTime'] as Timestamp?;
                      final totalHrs = data['totalHours'] ?? '--';

                      final inStr = inTs != null ? DateFormat('hh:mm a').format(inTs.toDate()) : '--';
                      final outStr = outTs != null ? DateFormat('hh:mm a').format(outTs.toDate()) : '--';

                      return Container(
                        padding: const EdgeInsets.all(18),
                        decoration: BoxDecoration(
                          color: Colors.white,
                          borderRadius: BorderRadius.circular(20),
                          border: Border.all(color: const Color(0xFFE2E8F0)),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: const [
                                Icon(Icons.assignment_turned_in_outlined, color: Color(0xFF0B3A94), size: 18),
                                SizedBox(width: 6),
                                Text("Today's Summary", style: TextStyle(fontSize: 14, fontWeight: FontWeight.bold, color: Color(0xFF0B3A94))),
                              ],
                            ),
                            const SizedBox(height: 16),
                            Row(
                              children: [
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.start,
                                    children: [
                                      const Text("Punched In", style: TextStyle(color: Colors.grey, fontSize: 11)),
                                      const SizedBox(height: 2),
                                      Text(inStr, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16, color: Color(0xFF1E293B))),
                                    ],
                                  ),
                                ),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.start,
                                    children: [
                                      const Text("Punched Out", style: TextStyle(color: Colors.grey, fontSize: 11)),
                                      const SizedBox(height: 2),
                                      Text(outStr, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16, color: Color(0xFF1E293B))),
                                    ],
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 14),
                            Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                Row(
                                  children: const [
                                    Icon(Icons.access_time, color: Color(0xFF1D5FD6), size: 16),
                                    SizedBox(width: 6),
                                    Text("Total Hours", style: TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF0B3A94), fontSize: 13)),
                                  ],
                                ),
                                Container(
                                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
                                  decoration: BoxDecoration(color: const Color(0xFF0B3A94), borderRadius: BorderRadius.circular(12)),
                                  child: Text("$totalHrs", style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold, fontSize: 12)),
                                ),
                              ],
                            ),
                          ],
                        ),
                      );
                    },
                  ),
                  const SizedBox(height: 16),

                  // View Attendance History Button
                  OutlinedButton.icon(
                    style: OutlinedButton.styleFrom(
                      minimumSize: const Size.fromHeight(48),
                      shape: const StadiumBorder(),
                      side: const BorderSide(color: Color(0xFF1D5FD6)),
                    ),
                    onPressed: () => _showAttendanceHistoryModal(uid),
                    icon: const Icon(Icons.history, color: Color(0xFF1D5FD6), size: 18),
                    label: const Text("View Attendance History", style: TextStyle(color: Color(0xFF1D5FD6), fontWeight: FontWeight.bold, fontSize: 13)),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  void _showAttendanceHistoryModal(String? uid) {
    showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(24))),
      builder: (ctx) => Container(
        height: MediaQuery.of(context).size.height * 0.75,
        padding: const EdgeInsets.all(20),
        child: StreamBuilder<QuerySnapshot>(
          stream: uid != null
              ? _service.db.collection('attendance').where('nurseId', isEqualTo: uid).snapshots()
              : const Stream.empty(),
          builder: (context, snapshot) {
            final docs = snapshot.data?.docs ?? [];

            return Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Text("Attendance History", style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: Color(0xFF1E293B))),
                        const SizedBox(height: 2),
                        Text("(${docs.length} Records)", style: const TextStyle(fontSize: 12, color: Color(0xFF1D5FD6), fontWeight: FontWeight.bold)),
                      ],
                    ),
                    IconButton(icon: const Icon(Icons.close), onPressed: () => Navigator.pop(ctx)),
                  ],
                ),
                const SizedBox(height: 16),
                Expanded(
                  child: docs.isEmpty
                      ? const Center(child: Text("No attendance history found", style: TextStyle(color: Colors.grey)))
                      : ListView.builder(
                          itemCount: docs.length,
                          itemBuilder: (ctx, idx) {
                            final data = docs[idx].data() as Map<String, dynamic>;
                            final inTs = data['punchInTime'] as Timestamp?;
                            final outTs = data['punchOutTime'] as Timestamp?;
                            final inStr = inTs != null ? DateFormat('dd MMM, hh:mm a').format(inTs.toDate()) : '--';
                            final outStr = outTs != null ? DateFormat('hh:mm a').format(outTs.toDate()) : '--';
                            final status = data['status'] ?? 'PRESENT';

                            return Container(
                              margin: const EdgeInsets.only(bottom: 10),
                              padding: const EdgeInsets.all(14),
                              decoration: BoxDecoration(
                                color: Colors.white,
                                borderRadius: BorderRadius.circular(16),
                                border: Border.all(color: const Color(0xFFE2E8F0)),
                              ),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Row(
                                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                    children: [
                                      Text(data['date'] ?? 'Attendance Record', style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14)),
                                      Container(
                                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                                        decoration: BoxDecoration(color: const Color(0xFF3B82F6), borderRadius: BorderRadius.circular(8)),
                                        child: Text(status.toString().toUpperCase(), style: const TextStyle(color: Colors.white, fontSize: 10, fontWeight: FontWeight.bold)),
                                      ),
                                    ],
                                  ),
                                  const SizedBox(height: 10),
                                  Row(
                                    children: [
                                      Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [const Text("PUNCH IN", style: TextStyle(fontSize: 10, color: Colors.grey)), Text(inStr, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 12))])),
                                      Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [const Text("PUNCH OUT", style: TextStyle(fontSize: 10, color: Colors.grey)), Text(outStr, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 12))])),
                                      Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [const Text("TOTAL HOURS", style: TextStyle(fontSize: 10, color: Colors.grey)), Text("${data['totalHours'] ?? '--'}", style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 12, color: Color(0xFF1D5FD6)))]))
                                    ],
                                  ),
                                ],
                              ),
                            );
                          },
                        ),
                ),
                const SizedBox(height: 12),
                ElevatedButton(
                  style: ElevatedButton.styleFrom(backgroundColor: const Color(0xFF1D5FD6), minimumSize: const Size.fromHeight(48), shape: const StadiumBorder()),
                  onPressed: () => Navigator.pop(ctx),
                  child: const Text("CLOSE", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
                ),
              ],
            );
          },
        ),
      ),
    );
  }

  Future<void> _handlePunch(bool isPunchIn) async {
    if (_currentPosition == null) {
      await _fetchLocation();
      if (_currentPosition == null) {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("GPS location required to punch in/out")));
        return;
      }
    }

    setState(() => _loading = true);
    if (isPunchIn) {
      await _service.punchIn(_currentPosition!);
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Punched In Successfully! Status set to ON DUTY.")));
    } else {
      await _service.punchOut(_currentPosition!);
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text("Punched Out Successfully! Status set to OFF DUTY.")));
    }
    setState(() => _loading = false);
  }
}
