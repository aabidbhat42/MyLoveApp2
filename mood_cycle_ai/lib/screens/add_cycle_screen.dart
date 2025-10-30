import 'package:flutter/material.dart';
import '../db/database_helper.dart';
import '../models/menstrual_cycle.dart';

class AddCycleScreen extends StatefulWidget {
  const AddCycleScreen({Key? key}) : super(key: key);

  @override
  State<AddCycleScreen> createState() => _AddCycleScreenState();
}

class _AddCycleScreenState extends State<AddCycleScreen> {
  DateTime? _startDate;
  DateTime? _endDate;
  final List<String> _moods = ['Happy', 'Sad', 'Irritable', 'Calm', 'Anxious'];
  String? _selectedMood;
  final TextEditingController _notesController = TextEditingController();

  Future<void> _pickDate({bool isStart = true}) async {
    final theme = Theme.of(context);
    final initialDate = isStart
        ? _startDate ?? DateTime.now()
        : _endDate ?? (_startDate ?? DateTime.now());
    final DateTime firstDate = DateTime(2010);
    final DateTime lastDate = DateTime(2101);
    final picked = await showDatePicker(
      context: context,
      initialDate: initialDate,
      firstDate: firstDate,
      lastDate: lastDate,
      builder: (context, child) {
        return Theme(
          data: theme.copyWith(
            colorScheme: theme.colorScheme,
            dialogBackgroundColor: theme.colorScheme.background,
          ),
          child: child!,
        );
      },
    );
    if (picked != null) {
      setState(() {
        if (isStart) {
          _startDate = picked;
        } else {
          _endDate = picked;
        }
      });
    }
  }

  Future<void> _saveCycle() async {
    if (_startDate == null || _endDate == null || _selectedMood == null || _selectedMood!.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Please complete all fields.')),
      );
      return;
    }
    if (_endDate!.isBefore(_startDate!)) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('End date can\'t be before start date.')),
      );
      return;
    }
    final cycle = MenstrualCycle(
      startDate: _startDate!,
      endDate: _endDate!,
      mood: _selectedMood!,
      notes: _notesController.text.isNotEmpty ? _notesController.text : null,
    );
    await DatabaseHelper.instance.insertCycle(cycle);
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('Cycle saved successfully!')),
    );
    await Future.delayed(const Duration(milliseconds: 500));
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    return Scaffold(
      backgroundColor: colorScheme.background,
      appBar: AppBar(
        title: const Text('Add Cycle'),
        backgroundColor: colorScheme.primary,
        foregroundColor: colorScheme.onPrimary,
        elevation: 1,
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            _CycleDateTile(
              label: 'Start Date',
              date: _startDate,
              accent: colorScheme.primary,
              onTap: () => _pickDate(isStart: true),
            ),
            const SizedBox(height: 16),
            _CycleDateTile(
              label: 'End Date',
              date: _endDate,
              accent: colorScheme.primary,
              onTap: () => _pickDate(isStart: false),
            ),
            const SizedBox(height: 22),
            DropdownButtonFormField<String>(
              value: _selectedMood,
              decoration: InputDecoration(
                labelText: 'Mood',
                filled: true,
                fillColor: colorScheme.surface,
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(14),
                  borderSide: BorderSide(color: colorScheme.primary.withOpacity(0.12)),
                ),
                prefixIcon: Icon(Icons.mood, color: colorScheme.primary),
              ),
              items: _moods
                  .map((mood) => DropdownMenuItem(
                        value: mood,
                        child: Text(mood),
                      ))
                  .toList(),
              onChanged: (value) {
                setState(() {
                  _selectedMood = value;
                });
              },
              icon: const Icon(Icons.arrow_drop_down),
            ),
            const SizedBox(height: 22),
            TextField(
              controller: _notesController,
              maxLines: 4,
              decoration: InputDecoration(
                labelText: 'Notes',
                alignLabelWithHint: true,
                filled: true,
                fillColor: colorScheme.surface,
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(14),
                ),
                prefixIcon: Icon(Icons.notes, color: colorScheme.primary),
              ),
            ),
            const SizedBox(height: 100),
          ],
        ),
      ),
      bottomNavigationBar: Padding(
        padding: const EdgeInsets.all(20.0),
        child: FilledButton(
          onPressed: _saveCycle,
          style: FilledButton.styleFrom(
            backgroundColor: colorScheme.primary,
            foregroundColor: colorScheme.onPrimary,
            padding: const EdgeInsets.symmetric(vertical: 18),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(24),
            ),
            elevation: 2,
          ),
          child: const Text(
            'Save Cycle',
            style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
          ),
        ),
      ),
    );
  }
}

class _CycleDateTile extends StatelessWidget {
  final String label;
  final DateTime? date;
  final VoidCallback onTap;
  final Color accent;
  const _CycleDateTile({
    required this.label,
    required this.date,
    required this.onTap,
    required this.accent,
  });

  @override
  Widget build(BuildContext context) {
    String text = date != null
        ? '${date!.year}/${date!.month.toString().padLeft(2, '0')}/${date!.day.toString().padLeft(2, '0')}'
        : 'Pick Date';
    final colorScheme = Theme.of(context).colorScheme;
    return Card(
      color: colorScheme.surface,
      elevation: 1.6,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(14),
        side: BorderSide(color: accent.withOpacity(0.10)),
      ),
      margin: const EdgeInsets.only(bottom: 0),
      child: ListTile(
        onTap: onTap,
        leading: Icon(Icons.event, color: accent),
        title: Text(label),
        subtitle: Text(text, style: const TextStyle(fontSize: 16)),
        trailing: const Icon(Icons.date_range),
      ),
    );
  }
}
