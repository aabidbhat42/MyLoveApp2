import '../models/menstrual_cycle.dart';

/// Modular analyzer for recent menstrual cycle mood trends.
/// Logic can later be replaced with ML or API call.
class MoodAnalyzer {
  /// Predicts the user's overall mood phase based on the last 3 cycles.
  ///
  /// - If most moods are "Sad" or "Anxious": returns low-energy phase.
  /// - If most are "Happy" or "Calm": returns stable phase.
  /// - Otherwise: mood fluctuating.
  String predictMood(List<MenstrualCycle> recentCycles) {
    if (recentCycles.isEmpty) return "Not enough data.";
    final lastThree = recentCycles.take(3).toList();
    int lowEnergy = 0;
    int stable = 0;
    for (var cycle in lastThree) {
      switch (cycle.mood) {
        case 'Sad':
        case 'Anxious':
          lowEnergy++;
          break;
        case 'Happy':
        case 'Calm':
          stable++;
          break;
        default:
          break;
      }
    }
    if (lowEnergy >= 2) {
      return "Likely low-energy phase 💧";
    } else if (stable >= 2) {
      return "Likely stable phase ☀️";
    } else {
      return "Mood fluctuating 🌗";
    }
  }
}
