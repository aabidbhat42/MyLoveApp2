import 'package:flutter/material.dart';
import '../db/insight_database_helper.dart';
import '../models/insight.dart';

class InsightHistoryScreen extends StatefulWidget {
  const InsightHistoryScreen({Key? key}) : super(key: key);

  @override
  State<InsightHistoryScreen> createState() => _InsightHistoryScreenState();
}

class _InsightHistoryScreenState extends State<InsightHistoryScreen> with SingleTickerProviderStateMixin {
  late Future<List<Insight>> _insightsFuture;
  late AnimationController _animationController;

  @override
  void initState() {
    super.initState();
    _animationController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 500),
    );
    _insightsFuture = InsightDatabaseHelper.instance.getAllInsights();
  }

  @override
  void dispose() {
    _animationController.dispose();
    super.dispose();
  }

  Widget _moodIcon(String text) {
    // Crude mood parsing for demo icons
    if (text.contains('happy') || text.contains('bright') || text.contains('resilient')) {
      return const Text('😊', style: TextStyle(fontSize: 25));
    } else if (text.contains('anxious') || text.contains('stress')) {
      return const Text('😰', style: TextStyle(fontSize: 25));
    } else if (text.contains('tired') || text.contains('low')) {
      return const Text('💧', style: TextStyle(fontSize: 24));
    } else if (text.contains('changing') || text.contains('balance')) {
      return const Text('🌗', style: TextStyle(fontSize: 24));
    } else {
      return const Text('💡', style: TextStyle(fontSize: 24));
    }
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Mood Insights'),
        backgroundColor: colorScheme.primary,
        foregroundColor: colorScheme.onPrimary,
        centerTitle: true,
        elevation: 1.2,
      ),
      body: FutureBuilder<List<Insight>>(
        future: _insightsFuture,
        builder: (context, snapshot) {
          if (snapshot.connectionState != ConnectionState.done) {
            return const Center(child: CircularProgressIndicator());
          }
          final insights = snapshot.data ?? [];
          if (insights.isEmpty) {
            return Center(
              child: Text(
                'No insights yet. Generate your first AI insight! 💡',
                style: TextStyle(color: colorScheme.secondary, fontSize: 17),
                textAlign: TextAlign.center,
              ),
            );
          }
          return ListView.builder(
            physics: const BouncingScrollPhysics(),
            padding: const EdgeInsets.symmetric(vertical: 24, horizontal: 22),
            itemCount: insights.length,
            itemBuilder: (context, idx) {
              final insight = insights[insights.length - idx - 1];
              final dateStr = insight.date.substring(0, 10);
              return TweenAnimationBuilder<double>(
                tween: Tween(begin: 0, end: 1),
                duration: const Duration(milliseconds: 650),
                curve: Curves.easeOutBack,
                builder: (context, value, child) {
                  return Transform.scale(
                    scale: value,
                    child: Opacity(opacity: value.clamp(0, 1), child: child),
                  );
                },
                child: Card(
                  elevation: 3,
                  margin: const EdgeInsets.symmetric(vertical: 10),
                  color: colorScheme.surface.withOpacity(0.97),
                  shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(20),
                      side: BorderSide(color: colorScheme.secondary.withOpacity(0.13))),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(vertical: 18, horizontal: 18),
                    child: Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        _moodIcon(insight.text),
                        const SizedBox(width: 15),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(dateStr,
                                  style: TextStyle(color: colorScheme.secondary, fontSize: 13, fontWeight: FontWeight.w600)),
                              const SizedBox(height: 3),
                              Text(
                                insight.text,
                                style: TextStyle(
                                  fontSize: 16,
                                  height: 1.5,
                                  color: colorScheme.onSurface,
                                  fontWeight: FontWeight.w500,
                                  fontFamily: 'SansSerif',
                                ),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              );
            },
          );
        },
      ),
    );
  }
}
