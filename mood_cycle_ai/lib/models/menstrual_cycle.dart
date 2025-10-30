/// Model class representing a menstrual cycle entry.
/// Includes conversion methods for SQLite (toMap, fromMap).
class MenstrualCycle {
  /// Primary key (nullable, for entries not yet stored in database)
  final int? id;

  /// Start date of the cycle
  final DateTime startDate;

  /// End date of the cycle
  final DateTime endDate;

  /// Mood description (e.g., Happy, Sad, Irritable, etc.)
  final String mood;

  /// Optional notes about the cycle
  final String? notes;

  MenstrualCycle({
    this.id,
    required this.startDate,
    required this.endDate,
    required this.mood,
    this.notes,
  });

  /// Convert this MenstrualCycle to a map for SQLite storage.
  Map<String, dynamic> toMap() {
    return {
      'id': id,
      'startDate': startDate.toIso8601String(),
      'endDate': endDate.toIso8601String(),
      'mood': mood,
      'notes': notes,
    };
  }

  /// Create a MenstrualCycle from a map from SQLite.
  factory MenstrualCycle.fromMap(Map<String, dynamic> map) {
    return MenstrualCycle(
      id: map['id'] as int?,
      startDate: DateTime.parse(map['startDate'] as String),
      endDate: DateTime.parse(map['endDate'] as String),
      mood: map['mood'] as String,
      notes: map['notes'] as String?,
    );
  }
}
