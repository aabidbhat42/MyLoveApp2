import 'dart:convert';
import 'dart:math';
import '../models/menstrual_cycle.dart';

/// Provides AI-style insights over recent menstrual cycles.
/// This can later be extended to use real AI APIs.
class AIInsightService {
  /// Generates a personalized, empathetic insight from the most recent cycles.
  /// Adds gentle encouragement to the core message.
  String generateInsight(List<MenstrualCycle> recentCycles) {
    final lastFive = recentCycles.take(5).toList();
    if (lastFive.isEmpty) return addEmpathyTone("No cycles logged yet to analyze.");

    int happy = 0, sad = 0, anxious = 0, tired = 0, irritable = 0;
    for (final cycle in lastFive) {
      final mood = cycle.mood.toLowerCase();
      if (mood.contains('happy')) happy++;
      if (mood.contains('sad')) sad++;
      if (mood.contains('anxious')) anxious++;
      if (mood.contains('tired')) tired++;
      if (mood.contains('irritable')) irritable++;
      // Optionally analyze notes for keywords in the future
    }
    final maxCount = [happy, sad, anxious, tired, irritable].reduce((a, b) => a > b ? a : b);
    if (maxCount == 0) {
      return addEmpathyTone("Your mood pattern is changing 🌗. Note your triggers this week.");
    }
    final moodMap = {
      'happy': happy,
      'sad': sad,
      'anxious': anxious,
      'tired': tired,
      'irritable': irritable,
    };
    final majorities = moodMap.entries.where((e) => e.value == maxCount).map((e) => e.key).toList();
    if (majorities.length > 1) {
      return addEmpathyTone("Your mood pattern is changing 🌗. Note your triggers this week.");
    }
    String insight;
    switch (majorities.first) {
      case 'happy':
        insight = "You seem more balanced recently ☀️. Keep nurturing that calm energy.";
        break;
      case 'anxious':
        insight = "You seem to be under stress 🌧️. Try gentle movement or a relaxation ritual.";
        break;
      case 'tired':
        insight = "You’ve been feeling low energy lately 💧. Maybe treat yourself to something warm and comforting.";
        break;
      case 'sad':
        insight = "You've had some down days lately 😢. Let yourself rest—better moments are ahead.";
        break;
      case 'irritable':
        insight = "You’ve been on edge lately 😡. Journaling or talking it out might help you process.";
        break;
      default:
        insight = "Your mood pattern is changing 🌗. Note your triggers this week.";
    }
    return addEmpathyTone(insight);
  }

  /// Empathy helper: randomly adds a gentle encouragement phrase to the insight.
  String addEmpathyTone(String insight) {
    const encouragements = [
      "You’re doing better than you think.",
      "Your emotions are valid.",
      "It’s okay to slow down.",
      "One gentle day at a time.",
      "Remember: progress is non-linear.",
    ];
    final rand = Random();
    final phrase = encouragements[rand.nextInt(encouragements.length)];
    return "$insight\n$phrase";
  }

  /// (Optional) Call an online AI service (e.g. Gemini/OpenAI). Simulated for now.
  Future<String> generateOnlineInsight(List<MenstrualCycle> recentCycles) async {
    final cyclesJson = recentCycles.map((c) => c.toMap()).toList();
    final Map<String, dynamic> payload = {
      'cycles': cyclesJson,
      'timestamp': DateTime.now().toIso8601String(),
    };
    final String body = jsonEncode(payload);

    // TODO: Replace with your real endpoint & key:
    // final response = await http.post(...)

    await Future.delayed(const Duration(milliseconds: 900));
    const aiMessageTemplates = [
      "You’re emotionally resilient 🌼. This week might bring balance.",
      "You've shown real growth recently ✨. Keep being gentle with yourself.",
      "Patterns are stabilizing ⭐. Focus on hydration and self-time.",
      "Remember to take care of your spirit 🧘. Every mood is valid.",
    ];
    final random = Random();
    final rawMsg = aiMessageTemplates[random.nextInt(aiMessageTemplates.length)];
    return addEmpathyTone(rawMsg);
  }

  /// ---------------- Real AI API Integration (for the future) ----------------
  ///
  /// To connect the app to Gemini, OpenAI, or another online AI model:
  ///
  /// 1. Add `http` as a dependency in pubspec.yaml:
  ///    http: ^1.2.0
  ///
  /// 2. Import the package:
  ///    import 'package:http/http.dart' as http;
  ///
  /// 3. Prepare the data you want to send (cycles, mood, notes):
  ///
  ///        final jsonBody = jsonEncode({
  ///          'cycles': recentCycles.map((c) => c.toMap()).toList(),
  ///        });
  ///
  /// 4. Make your POST request with authorization:
  ///
  ///        final response = await http.post(
  ///          Uri.parse('https://api.openai.com/v1/your-endpoint'), // or Gemini
  ///          headers: {
  ///            'Content-Type': 'application/json',
  ///            'Authorization': 'Bearer YOUR_API_KEY',
  ///          },
  ///          body: jsonBody,
  ///        );
  ///
  /// 5. Check status and extract the AI’s response text:
  ///
  ///        if (response.statusCode == 200) {
  ///          final body = jsonDecode(response.body);
  ///          final aiText = body['choices'][0]['text'] ?? ''; // OpenAI format example
  ///          return aiText;
  ///        } else {
  ///          // Handle error gracefully
  ///          throw Exception('Failed to get AI insight');
  ///        }
  ///
  /// 6. Replace the content in generateOnlineInsight with this logic.
  ///
  /// NOTE: Never check your API key into source control!
}
