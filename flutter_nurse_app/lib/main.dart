import 'package:flutter/material.dart';
import 'package:firebase_core/firebase_core.dart';
import 'screens/main_navigation_screen.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await Firebase.initializeApp();
  runApp(const NivaraNurseApp());
}

class NivaraNurseApp extends StatelessWidget {
  const NivaraNurseApp({Key? key}) : super(key: key);

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Nivaraone Nurse',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        primaryColor: const Color(0xFF1D5FD6),
        colorScheme: ColorScheme.fromSeed(
          seedColor: const Color(0xFF1D5FD6),
          primary: const Color(0xFF1D5FD6),
        ),
        useMaterial3: true,
      ),
      home: const MainNavigationScreen(),
    );
  }
}
