import 'dart:async';
import 'package:path/path.dart';
import 'package:path_provider/path_provider.dart';
import 'package:sqflite/sqflite.dart';
import '../models/insight.dart';

/// Singleton helper for storing and retrieving insights from local SQLite db.
class InsightDatabaseHelper {
  InsightDatabaseHelper._privateConstructor();
  static final InsightDatabaseHelper instance = InsightDatabaseHelper._privateConstructor();
  static Database? _database;

  Future<Database> get database async {
    if (_database != null) return _database!;
    await initDatabase();
    return _database!;
  }

  /// Open or create insights database/table
  Future<void> initDatabase() async {
    final dir = await getApplicationDocumentsDirectory();
    final path = join(dir.path, 'insights.db');
    _database = await openDatabase(
      path,
      version: 1,
      onCreate: (db, version) async {
        await db.execute('''
          CREATE TABLE insights (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date TEXT NOT NULL,
            text TEXT NOT NULL
          )
        ''');
      },
    );
  }

  /// Insert a new insight, returns row id
  Future<int> insertInsight(Insight insight) async {
    final db = await database;
    return await db.insert('insights', insight.toMap());
  }

  /// Get all saved insights (ordered by date desc)
  Future<List<Insight>> getAllInsights() async {
    final db = await database;
    final maps = await db.query('insights', orderBy: 'date DESC');
    return maps.map((m) => Insight.fromMap(m)).toList();
  }

  /// Delete an insight by id
  Future<int> deleteInsight(int id) async {
    final db = await database;
    return db.delete('insights', where: 'id = ?', whereArgs: [id]);
  }
}
