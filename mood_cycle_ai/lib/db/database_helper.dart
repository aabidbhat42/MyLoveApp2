import 'dart:async';
import 'package:path/path.dart';
import 'package:path_provider/path_provider.dart';
import 'package:sqflite/sqflite.dart';
import '../models/menstrual_cycle.dart';

/// Helper class to manage the local SQLite database for menstrual cycles.
class DatabaseHelper {
  // Private constructor (singleton pattern)
  DatabaseHelper._privateConstructor();
  static final DatabaseHelper instance = DatabaseHelper._privateConstructor();

  static Database? _database;

  /// Get the database (initialize if null).
  Future<Database> get database async {
    if (_database != null) return _database!;
    await initDatabase();
    return _database!;
  }

  /// Opens or creates the database (mood_cycle.db).
  /// Call this before using the database.
  Future<void> initDatabase() async {
    final documentsDirectory = await getApplicationDocumentsDirectory();
    final path = join(documentsDirectory.path, 'mood_cycle.db');
    _database = await openDatabase(
      path,
      version: 1,
      onCreate: (db, version) async {
        await db.execute('''
          CREATE TABLE cycles (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            startDate TEXT NOT NULL,
            endDate TEXT NOT NULL,
            mood TEXT NOT NULL,
            notes TEXT
          )
        ''');
      },
    );
  }

  /// Inserts a MenstrualCycle into the database.
  /// Returns the inserted row ID.
  Future<int> insertCycle(MenstrualCycle cycle) async {
    final db = await database;
    return await db.insert('cycles', cycle.toMap());
  }

  /// Retrieves all MenstrualCycles from the database.
  Future<List<MenstrualCycle>> getAllCycles() async {
    final db = await database;
    final List<Map<String, dynamic>> maps = await db.query('cycles', orderBy: 'startDate DESC');
    return maps.map((map) => MenstrualCycle.fromMap(map)).toList();
  }

  /// Deletes a MenstrualCycle by its ID.
  /// Returns number of rows affected.
  Future<int> deleteCycle(int id) async {
    final db = await database;
    return await db.delete('cycles', where: 'id = ?', whereArgs: [id]);
  }
}
