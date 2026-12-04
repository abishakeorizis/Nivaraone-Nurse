import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';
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
    return Scaffold(
      backgroundColor: const Color(0xFFEFF5FF),
      appBar: AppBar(
        backgroundColor: const Color(0xFF1D5FD6),
        elevation: 0,
        title: const Text("Attendance & Shifts", style: TextStyle(fontWeight: FontWeight.bold)),
      ),
      body: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // Current Location Box
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: const Color(0xFFDBEAFE)),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text("CURRENT LOCATION", style: TextStyle(fontSize: 11, fontWeight: FontWeight.bold, color: Color(0xFF1D5FD6))),
                  const SizedBox(height: 6),
                  Text(
                    _currentPosition != null
                        ? "GPS: ${_currentPosition!.latitude.toStringAsFixed(4)}, ${_currentPosition!.longitude.toStringAsFixed(4)}"
                        : "Fetching GPS location...",
                    style: const TextStyle(fontSize: 13, fontWeight: FontWeight.bold, color: Color(0xFF1E293B)),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 16),

            // Punch Action Buttons
            Row(
              children: [
                Expanded(
                  child: ElevatedButton.icon(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: const Color(0xFF1D5FD6),
                      padding: const EdgeInsets.symmetric(vertical: 14),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                    ),
                    onPressed: _loading ? null : () => _handlePunch(true),
                    icon: const Icon(Icons.login, color: Colors.white),
                    label: const Text("PUNCH IN", style: TextStyle(fontWeight: FontWeight.bold, color: Colors.white)),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: ElevatedButton.icon(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: const Color(0xFFDC2626),
                      padding: const EdgeInsets.symmetric(vertical: 14),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                    ),
                    onPressed: _loading ? null : () => _handlePunch(false),
                    icon: const Icon(Icons.logout, color: Colors.white),
                    label: const Text("PUNCH OUT", style: TextStyle(fontWeight: FontWeight.bold, color: Colors.white)),
                  ),
                ),
              ],
            ),
          ],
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
