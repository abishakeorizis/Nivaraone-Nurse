import 'package:flutter/material.dart';
import 'package:firebase_core/firebase_core.dart';
import 'screens/splash_screen.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  try {
    await Firebase.initializeApp(
      options: const FirebaseOptions(
        apiKey: "AIzaSyCqIZ2M3ZTeU8zf5m_MoTzVHDqnfJXHHT8",
        appId: "1:698380209121:ios:b5e729a87d0c3f5e",
        messagingSenderId: "698380209121",
        projectId: "nivaraone-healthcare",
        storageBucket: "nivaraone-healthcare.firebasestorage.app",
      ),
    );
  } catch (e) {
    debugPrint("Firebase initialization notice: $e");
  }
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
      home: const SplashScreen(),
    );
  }
}
