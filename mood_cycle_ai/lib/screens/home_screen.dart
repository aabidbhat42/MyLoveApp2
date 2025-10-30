import 'package:flutter/material.dart';
import '../db/database_helper.dart';
import '../models/menstrual_cycle.dart';
import '../services/mood_analyzer.dart';
import '../services/ai_insight_service.dart';
import 'add_cycle_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  late Future<List<MenstrualCycle>> _cyclesFuture;

  @override
  void initState() {
    super.initState();
    _refreshCycles();
  }

  void _refreshCycles() {
    setState(() {
      _cyclesFuture = DatabaseHelper.instance.getAllCycles();
    });
  }

  void _navigateToAddCycle() async {
    await Navigator.of(context).push(_fadeRoute(const AddCycleScreen()));
    _refreshCycles();
  }

  Route _fadeRoute(Widget page) {
    return PageRouteBuilder(
      pageBuilder: (context, animation, secondaryAnimation) => page,
      transitionsBuilder: (context, animation, secondaryAnimation, child) {
        return FadeTransition(opacity: animation, child: child);
      },
      transitionDuration: const Duration(milliseconds: 350),
    );
  }

  String _moodEmoji(String mood) {
    switch (mood) {
      case 'Happy':
        return '😊';
      case 'Sad':
        return '😢';
      case 'Irritable':
        return '😡';
      case 'Calm':
        return '😌';
      case 'Anxious':
        return '😰';
      default:
        return '🙂';
    }
  }

  Future<void> _showAIInsightSheet() async {
    final cycles = await DatabaseHelper.instance.getAllCycles();
    final aiService = AIInsightService();
    final insight = aiService.generateInsight(cycles.reversed.toList());
    if (!mounted) return;
    showModalBottomSheet(
      context: context,
      useRootNavigator: true,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (context) {
        final theme = Theme.of(context);
        return Padding(
          padding: EdgeInsets.only(bottom: MediaQuery.of(context).viewInsets.bottom),
          child: Center(
            child: Container(
              constraints: const BoxConstraints(maxWidth: 430),
              margin: const EdgeInsets.all(24),
              decoration: BoxDecoration(
                gradient: const LinearGradient(
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                  colors: [Color(0xFFF8BBD0), Color(0xFFCEB6F7)],
                ),
                borderRadius: BorderRadius.circular(28),
                boxShadow: [
                  BoxShadow(
                    color: const Color(0xFFFFC1E3).withOpacity(0.32),
                    blurRadius: 22,
                    spreadRadius: 1,
                  ),
                  BoxShadow(
                    color: Colors.purpleAccent.withOpacity(0.10),
                    blurRadius: 26,
                    spreadRadius: 1,
                  ),
                ],
                border: Border.all(
                  color: const Color(0xFFF06292).withOpacity(0.36),
                  width: 3,
                  strokeAlign: BorderSide.strokeAlignCenter,
                ),
              ),
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 32, vertical: 38),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.center,
                  children: [
                    Text('AI Cycle Insight',
                        style: theme.textTheme.titleLarge?.copyWith(
                            color: theme.colorScheme.primary,
                            fontWeight: FontWeight.bold)),
                    const SizedBox(height: 16),
                    Text(
                      insight,
                      textAlign: TextAlign.center,
                      style: theme.textTheme.bodyLarge?.copyWith(
                          fontSize: 16.5,
                          fontWeight: FontWeight.w500,
                          color: theme.colorScheme.onSurface),
                    ),
                    const SizedBox(height: 2),
                  ],
                ),
              ),
            ),
          ),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Mood Cycle AI'),
        backgroundColor: colorScheme.primary,
        foregroundColor: colorScheme.onPrimary,
        centerTitle: true,
        elevation: 1.5,
      ),
      body: FutureBuilder<List<MenstrualCycle>>(
        future: _cyclesFuture,
        builder: (context, snapshot) {
          if (snapshot.connectionState != ConnectionState.done) {
            return const Center(child: CircularProgressIndicator());
          }
          final cycles = snapshot.data ?? [];
          final recentCycles = List<MenstrualCycle>.from(cycles)
            ..sort((a, b) => b.startDate.compareTo(a.startDate));
          final analyzer = MoodAnalyzer();
          final moodInsight = analyzer.predictMood(recentCycles.take(3).toList());
          return RefreshIndicator(
            onRefresh: () async => _refreshCycles(),
            child: ListView(
              padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 24),
              children: [
                Card(
                  margin: const EdgeInsets.only(bottom: 30),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(20),
                  ),
                  color: colorScheme.surface,
                  elevation: 3,
                  child: Padding(
                    padding: const EdgeInsets.all(24.0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Text(
                          'Your Recent Mood Insight',
                          style: TextStyle(fontWeight: FontWeight.bold, fontSize: 18),
                        ),
                        const SizedBox(height: 8),
                        Text(
                          moodInsight,
                          style: TextStyle(
                            color: colorScheme.primary,
                            fontSize: 16,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
                Text(
                  'Recent Cycles',
                  style: TextStyle(fontWeight: FontWeight.bold, fontSize: 17, color: colorScheme.primary),
                ),
                const SizedBox(height: 12),
                if (recentCycles.isEmpty)
                  Center(
                    child: Padding(
                      padding: const EdgeInsets.symmetric(vertical: 38),
                      child: Text(
                        'No cycles logged yet. Tap + to add! 😊',
                        style: TextStyle(color: colorScheme.secondary, fontSize: 15),
                      ),
                    ),
                  )
                else
                  ...recentCycles.take(5).map((cycle) => Card(
                        margin: const EdgeInsets.symmetric(vertical: 8),
                        elevation: 2,
                        color: colorScheme.surface,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(16),
                        ),
                        child: ListTile(
                          leading: Text(
                            _moodEmoji(cycle.mood),
                            style: const TextStyle(fontSize: 30),
                          ),
                          title: Text('${cycle.mood}',
                              style: const TextStyle(fontWeight: FontWeight.bold)),
                          subtitle: Text(
                              '${_formatDate(cycle.startDate)} - ${_formatDate(cycle.endDate)}'),
                          trailing: cycle.notes != null && cycle.notes!.isNotEmpty
                              ? const Icon(Icons.notes, size: 18, color: Colors.pink)
                              : null,
                        ),
                      )),
                const SizedBox(height: 64),
              ],
            ),
          );
        },
      ),
      floatingActionButton: SizedBox(
        height: 124,
        child: Column(
          mainAxisAlignment: MainAxisAlignment.end,
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            FloatingActionButton(
              heroTag: 'ai-fab',
              onPressed: _showAIInsightSheet,
              backgroundColor: colorScheme.secondary,
              foregroundColor: colorScheme.onSecondary,
              shape: const CircleBorder(),
              child: const Text('🤖', style: TextStyle(fontSize: 22)),
              tooltip: 'AI Insight',
              elevation: 2.5,
            ),
            const SizedBox(height: 18),
            FloatingActionButton(
              heroTag: 'add-cycle',
              onPressed: _navigateToAddCycle,
              backgroundColor: colorScheme.primary,
              foregroundColor: colorScheme.onPrimary,
              shape: const CircleBorder(),
              child: const Icon(Icons.add, size: 34),
              tooltip: 'Add Cycle',
              elevation: 2.3,
            ),
          ],
        ),
      ),
    );
  }

  String _formatDate(DateTime d) =>
      '${d.year}/${d.month.toString().padLeft(2, '0')}/${d.day.toString().padLeft(2, '0')}';
}
