/// Model for a saved AI insight.
class Insight {
  final int? id;
  final String date;
  final String text;

  Insight({this.id, required this.date, required this.text});

  Map<String, dynamic> toMap() {
    return {
      'id': id,
      'date': date,
      'text': text,
    };
  }

  factory Insight.fromMap(Map<String, dynamic> map) {
    return Insight(
      id: map['id'] as int?,
      date: map['date'] as String,
      text: map['text'] as String,
    );
  }
}
