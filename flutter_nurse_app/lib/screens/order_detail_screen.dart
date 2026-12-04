import 'package:flutter/material.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:url_launcher/url_launcher.dart';
import '../models/order_model.dart';
import 'vitals_entry_screen.dart';

class OrderDetailScreen extends StatefulWidget {
  final OrderModel order;

  const OrderDetailScreen({Key? key, required this.order}) : super(key: key);

  @override
  State<OrderDetailScreen> createState() => _OrderDetailScreenState();
}

class _OrderDetailScreenState extends State<OrderDetailScreen> with SingleTickerProviderStateMixin {
  late TabController _tabController;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 4, vsync: this);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFEFF5FF),
      appBar: AppBar(
        backgroundColor: const Color(0xFF1D5FD6),
        elevation: 0,
        title: Text(widget.order.patientName, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
        bottom: TabBar(
          controller: _tabController,
          indicatorColor: Colors.white,
          isScrollable: true,
          labelStyle: const TextStyle(fontWeight: FontWeight.bold, fontSize: 12),
          tabs: const [
            Tab(text: "Patient Info"),
            Tab(text: "Medication Notes"),
            Tab(text: "Vitals"),
            Tab(text: "Care Timeline"),
          ],
        ),
      ),
      body: TabBarView(
        controller: _tabController,
        children: [
          _buildPatientInfoTab(),
          _buildMedicationTab(),
          _buildVitalsTab(),
          _buildTimelineTab(),
        ],
      ),
      bottomNavigationBar: Container(
        padding: const EdgeInsets.all(16),
        decoration: const BoxDecoration(
          color: Colors.white,
          boxShadow: [BoxShadow(color: Colors.black12, blurRadius: 6, offset: Offset(0, -2))],
        ),
        child: Row(
          children: [
            Expanded(
              child: ElevatedButton.icon(
                style: ElevatedButton.styleFrom(backgroundColor: const Color(0xFF1D5FD6), shape: const StadiumBorder()),
                onPressed: _openNavigation,
                icon: const Icon(IconData(0xe418, fontFamily: 'MaterialIcons'), color: Colors.white, size: 18),
                label: const Text("Navigate", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
              ),
            ),
            const SizedBox(width: 8),
            Expanded(
              child: ElevatedButton.icon(
                style: ElevatedButton.styleFrom(backgroundColor: const Color(0xFF0B3A94), shape: const StadiumBorder()),
                onPressed: _callPatient,
                icon: const Icon(Icons.phone, color: Colors.white, size: 18),
                label: const Text("Call Patient", style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildPatientInfoTab() {
    return SingleChildScrollView(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          _buildCard(
            title: "PATIENT INFORMATION",
            content: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(widget.order.patientName, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 18)),
                const SizedBox(height: 4),
                Text("Phone: ${widget.order.patientPhone}", style: const TextStyle(color: Color(0xFF1D5FD6), fontWeight: FontWeight.bold, fontSize: 13)),
                const SizedBox(height: 4),
                Text("Service: ${widget.order.serviceType}", style: const TextStyle(color: Colors.grey, fontSize: 12)),
                const SizedBox(height: 4),
                Text("Address: ${widget.order.address}", style: const TextStyle(color: Colors.grey, fontSize: 12)),
              ],
            ),
          ),
          const SizedBox(height: 12),
          _buildCard(
            title: "CLINICAL NOTES & DIAGNOSIS",
            content: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text("Diagnosis:", style: TextStyle(fontWeight: FontWeight.bold, fontSize: 12)),
                Text(widget.order.diagnosis.isNotEmpty ? widget.order.diagnosis : "—", style: const TextStyle(color: Colors.grey, fontSize: 12)),
                const SizedBox(height: 8),
                const Text("Present History:", style: TextStyle(fontWeight: FontWeight.bold, fontSize: 12)),
                Text(widget.order.presentHistory.isNotEmpty ? widget.order.presentHistory : "—", style: const TextStyle(color: Colors.grey, fontSize: 12)),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildMedicationTab() {
    return StreamBuilder<DocumentSnapshot>(
      stream: FirebaseFirestore.instance.collection('bookings').doc(widget.order.orderId).snapshots(),
      builder: (context, snapshot) {
        if (!snapshot.hasData) return const Center(child: CircularProgressIndicator());
        final data = snapshot.data!.data() as Map<String, dynamic>? ?? {};
        final meds = List<Map<String, dynamic>>.from(data['medicationNotes'] ?? []);

        if (meds.isEmpty) {
          return const Center(child: Text("No medication notes prescribed", style: TextStyle(color: Colors.grey)));
        }

        return ListView.builder(
          padding: const EdgeInsets.all(16),
          itemCount: meds.length,
          itemBuilder: (ctx, idx) {
            final m = meds[idx];
            return Card(
              margin: const EdgeInsets.only(bottom: 10),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
              child: ListTile(
                title: Text(m['name'] ?? 'Medicine', style: const TextStyle(fontWeight: FontWeight.bold)),
                subtitle: Text("${m['type'] ?? 'Tab'} · ${m['dosage'] ?? ''} · ${m['foodRelation'] ?? 'After Food'}"),
                trailing: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                  decoration: BoxDecoration(color: const Color(0xFFDBEAFE), borderRadius: BorderRadius.circular(8)),
                  child: Text(m['category'] ?? 'normal', style: const TextStyle(color: Color(0xFF0B3A94), fontWeight: FontWeight.bold, fontSize: 10)),
                ),
              ),
            );
          },
        );
      },
    );
  }

  Widget _buildVitalsTab() {
    return Padding(
      padding: const EdgeInsets.all(16.0),
      child: Column(
        children: [
          ElevatedButton.icon(
            style: ElevatedButton.styleFrom(
              backgroundColor: const Color(0xFF1D5FD6),
              minimumSize: const Size.fromHeight(48),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
            ),
            onPressed: () {
              Navigator.push(
                context,
                MaterialPageRoute(
                  builder: (ctx) => VitalsEntryScreen(
                    orderId: widget.order.orderId,
                    patientName: widget.order.patientName,
                  ),
                ),
              );
            },
            icon: const Icon(Icons.add, color: Colors.white),
            label: const Text("RECORD PATIENT VITALS", style: TextStyle(fontWeight: FontWeight.bold, color: Colors.white)),
          ),
          const SizedBox(height: 16),
          Expanded(
            child: StreamBuilder<QuerySnapshot>(
              stream: FirebaseFirestore.instance
                  .collection('bookings')
                  .doc(widget.order.orderId)
                  .collection('vitals')
                  .orderBy('timestamp', descending: true)
                  .snapshots(),
              builder: (context, snapshot) {
                if (!snapshot.hasData) return const Center(child: CircularProgressIndicator());
                final docs = snapshot.data!.docs;
                if (docs.isEmpty) return const Center(child: Text("No vitals recorded yet", style: TextStyle(color: Colors.grey)));

                return ListView.builder(
                  itemCount: docs.length,
                  itemBuilder: (ctx, idx) {
                    final v = docs[idx].data() as Map<String, dynamic>;
                    return Card(
                      margin: const EdgeInsets.only(bottom: 10),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                      child: Padding(
                        padding: const EdgeInsets.all(14),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text("BP: ${v['bp'] ?? '—'}  |  Pulse: ${v['pulse'] ?? '—'} bpm", style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14)),
                            const SizedBox(height: 4),
                            Text("Temp: ${v['temp'] ?? '—'} °F  |  SpO2: ${v['spo2'] ?? '—'} %  |  Sugar: ${v['sugar'] ?? '—'} mg/dL", style: const TextStyle(color: Colors.grey, fontSize: 12)),
                            if (v['notes'] != null && v['notes'].toString().isNotEmpty) ...[
                              const SizedBox(height: 4),
                              Text("Notes: ${v['notes']}", style: const TextStyle(fontSize: 12)),
                            ]
                          ],
                        ),
                      ),
                    );
                  },
                );
              },
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildTimelineTab() {
    return StreamBuilder<QuerySnapshot>(
      stream: FirebaseFirestore.instance
          .collection('bookings')
          .doc(widget.order.orderId)
          .collection('timeline')
          .orderBy('timestamp', descending: true)
          .snapshots(),
      builder: (context, snapshot) {
        if (!snapshot.hasData) return const Center(child: CircularProgressIndicator());
        final docs = snapshot.data!.docs;
        if (docs.isEmpty) return const Center(child: Text("No timeline events logged yet", style: TextStyle(color: Colors.grey)));

        return ListView.builder(
          padding: const EdgeInsets.all(16),
          itemCount: docs.length,
          itemBuilder: (ctx, idx) {
            final t = docs[idx].data() as Map<String, dynamic>;
            return Card(
              margin: const EdgeInsets.only(bottom: 10),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
              child: ListTile(
                leading: CircleAvatar(
                  backgroundColor: const Color(0xFF1D5FD6),
                  child: Text((t['type'] ?? 'E')[0], style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
                ),
                title: Text(t['type'] ?? 'Care Event', style: const TextStyle(fontWeight: FontWeight.bold)),
                subtitle: Text(t['details'] ?? ''),
                trailing: Text(t['careGivenTime'] ?? '', style: const TextStyle(fontSize: 11, color: Colors.grey)),
              ),
            );
          },
        );
      },
    );
  }

  Widget _buildCard({required String title, required Widget content}) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: const Color(0xFFDBEAFE)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: const TextStyle(fontSize: 11, fontWeight: FontWeight.bold, color: Color(0xFF1D5FD6))),
          const SizedBox(height: 8),
          content,
        ],
      ),
    );
  }

  void _openNavigation() async {
    final url = "https://www.google.com/maps/dir/?api=1&destination=${widget.order.latitude},${widget.order.longitude}";
    if (await canLaunchUrl(Uri.parse(url))) {
      await launchUrl(Uri.parse(url));
    }
  }

  void _callPatient() async {
    if (widget.order.patientPhone.isNotEmpty) {
      await launchUrl(Uri.parse("tel:${widget.order.patientPhone}"));
    }
  }
}
