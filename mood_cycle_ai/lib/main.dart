import 'package:flutter/material.dart';
import 'screens/add_cycle_screen.dart';
import 'screens/home_screen.dart';

void main() {
  runApp(const MoodCycleAIApp());
}

// Define the soft pink color
const Color kSoftPink = Color(0xFFF8BBD0);
const Color kPrimaryPink = Color(0xFFF06292);

class MoodCycleAIApp extends StatelessWidget {
  const MoodCycleAIApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Mood Cycle AI',
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: ColorScheme(
          brightness: Brightness.light,
          primary: kPrimaryPink,
          onPrimary: Colors.white,
          secondary: kSoftPink,
          onSecondary: Colors.black,
          error: Colors.red,
          onError: Colors.white,
          background: Colors.white,
          onBackground: Colors.black,
          surface: Colors.white,
          onSurface: Colors.black,
        ),
        cardTheme: CardThemeData(
          color: Colors.white,
          elevation: 3,
          shadowColor: kSoftPink.withOpacity(0.14),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
        ),
        scaffoldBackgroundColor: Colors.white,
        appBarTheme: AppBarTheme(
          backgroundColor: kPrimaryPink,
          foregroundColor: Colors.white,
          elevation: 1.5,
        ),
      ),
      home: const HomeScreen(),
      debugShowCheckedModeBanner: false,
    );
  }
}
