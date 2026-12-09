package com.tacticmaster.db;

import static com.tacticmaster.db.PuzzleTable.COLUMN_PUZZLE_ID;
import static com.tacticmaster.db.PuzzleTable.COLUMN_RATING;
import static com.tacticmaster.db.PuzzleTable.COLUMN_SOLVED;
import static com.tacticmaster.db.PuzzleTable.COLUMN_THEMES;
import static com.tacticmaster.db.PuzzleTable.PUZZLE_TABLE_NAME;
import static java.util.Objects.isNull;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.tacticmaster.puzzle.Puzzle;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DatabaseAccessor {

    private final DatabaseHelper dbHelper;

    // A single connection is kept for the accessor's lifetime; opening the 36 MB
    // database for every query was a significant cost on the render path.
    private SQLiteDatabase database;

    // The bundled puzzle set never changes at runtime, and the solved count only
    // changes through setSolved(), so both are cached. -1 means "not loaded yet".
    private int allPuzzleCount = -1;
    private int solvedPuzzleCount = -1;

    public DatabaseAccessor(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
        try {
            dbHelper.createDatabase();
        } catch (IOException e) {
            Log.e("DatabaseAccessor", "Failed to create database", e);
        }
    }

    private SQLiteDatabase getDatabase() {
        if (isNull(database) || !database.isOpen()) {
            database = dbHelper.openDatabase();
        }
        return database;
    }

    /**
     * Closes the shared connection. The accessor reopens it lazily if used again.
     */
    public void close() {
        if (!isNull(database) && database.isOpen()) {
            database.close();
        }
        database = null;
    }

    public boolean wasNotSolved(String puzzleId) {
        SQLiteDatabase db = getDatabase();
        String query = "SELECT " + COLUMN_SOLVED + " FROM " + PUZZLE_TABLE_NAME + " WHERE " + COLUMN_PUZZLE_ID + " = ?";
        try (Cursor cursor = db.rawQuery(query, new String[]{puzzleId})) {
            if (cursor.moveToFirst()) {
                return cursor.getInt(0) != 1;
            }
        }
        return true;
    }

    public void setSolved(String puzzleId) {
        getDatabase().execSQL("UPDATE " + PUZZLE_TABLE_NAME + " SET " + COLUMN_SOLVED + " = 1 WHERE " + COLUMN_PUZZLE_ID + " = ?", new String[]{puzzleId});
        solvedPuzzleCount = -1;
    }

    public int getSolvedPuzzleCount() {
        if (solvedPuzzleCount < 0) {
            solvedPuzzleCount = queryCount("SELECT COUNT(*) FROM " + PUZZLE_TABLE_NAME + " WHERE " + COLUMN_SOLVED + " = 1");
        }
        return solvedPuzzleCount;
    }

    public int getAllPuzzleCount() {
        if (allPuzzleCount < 0) {
            allPuzzleCount = queryCount("SELECT COUNT(*) FROM " + PUZZLE_TABLE_NAME);
        }
        return allPuzzleCount;
    }

    private int queryCount(String query) {
        try (Cursor cursor = getDatabase().rawQuery(query, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        }
        return 0;
    }

    public List<Puzzle> getPuzzlesWithinRange(int lowestRating, int highestRating, Set<String> excludedPuzzleIds, Set<String> themes) {
        SQLiteDatabase db = getDatabase();
        List<String> selectionArgs = new ArrayList<>();

        StringBuilder queryBuilder = new StringBuilder("SELECT * FROM " + PUZZLE_TABLE_NAME +
                " WHERE " + COLUMN_RATING + " >= ?" +
                " AND " + COLUMN_RATING + " <= ?" +
                " AND " + COLUMN_SOLVED + " = 0");
        selectionArgs.add(String.valueOf(lowestRating));
        selectionArgs.add(String.valueOf(highestRating));

        if (!excludedPuzzleIds.isEmpty()) {
            StringBuilder placeholders = new StringBuilder();
            for (int i = 0; i < excludedPuzzleIds.size(); i++) {
                if (i > 0) {
                    placeholders.append(",");
                }
                placeholders.append("?");
            }
            queryBuilder.append(" AND ").append(COLUMN_PUZZLE_ID).append(" NOT IN (").append(placeholders).append(")");
            selectionArgs.addAll(excludedPuzzleIds);
        }

        if (!isNull(themes) && !themes.isEmpty()) {
            queryBuilder.append(" AND (");
            for (String theme : themes) {
                queryBuilder.append("(' ' || ").append(COLUMN_THEMES).append(" || ' ') LIKE ? OR ");
                selectionArgs.add("% " + theme + " %");
            }
            queryBuilder.setLength(queryBuilder.length() - 4);
            queryBuilder.append(")");
        }

        queryBuilder.append(" GROUP BY ").append(COLUMN_RATING).append(" ORDER BY RANDOM() LIMIT 5");

        return executeQuery(db, queryBuilder.toString(), selectionArgs.toArray(new String[0]));
    }

    public Puzzle getPuzzleById(String puzzleId) throws NoSuchElementException {
        SQLiteDatabase db = getDatabase();
        String query = "SELECT * FROM " + PUZZLE_TABLE_NAME +
                " WHERE " + COLUMN_PUZZLE_ID + " = ?";
        List<Puzzle> puzzles = executeQuery(db, query, new String[]{puzzleId});
        if (puzzles.isEmpty()) {
            throw new NoSuchElementException("Puzzle ID " + puzzleId + " not found");
        }
        return puzzles.get(0);
    }

    private List<Puzzle> executeQuery(SQLiteDatabase db, String query, String[] selectionArgs) {
        List<Puzzle> puzzles = new ArrayList<>();
        try (Cursor cursor = db.rawQuery(query, selectionArgs)) {
            int puzzleIdIndex = cursor.getColumnIndex(COLUMN_PUZZLE_ID);
            int fenIndex = cursor.getColumnIndex(PuzzleTable.COLUMN_FEN);
            int movesIndex = cursor.getColumnIndex(PuzzleTable.COLUMN_MOVES);
            int ratingIndex = cursor.getColumnIndex(COLUMN_RATING);
            int solvedIndex = cursor.getColumnIndex(COLUMN_SOLVED);
            int themesIndex = cursor.getColumnIndex(COLUMN_THEMES);
            while (cursor.moveToNext()) {
                if (puzzleIdIndex >= 0 && fenIndex >= 0 && movesIndex >= 0 && ratingIndex >= 0 && solvedIndex >= 0 && themesIndex >= 0) {
                    puzzles.add(new Puzzle(
                            cursor.getString(puzzleIdIndex),
                            cursor.getString(fenIndex),
                            cursor.getString(movesIndex),
                            cursor.getInt(ratingIndex),
                            cursor.getString(themesIndex),
                            cursor.getInt(solvedIndex) == 1
                    ));
                }
            }
        }
        return puzzles;
    }

    public Set<String> getPuzzleThemes() {
        String query = "SELECT DISTINCT " + COLUMN_THEMES + " FROM " + PUZZLE_TABLE_NAME + " WHERE " + COLUMN_THEMES + " IS NOT NULL AND " + COLUMN_THEMES + " != '' AND " + COLUMN_SOLVED + " = 0";

        try (Cursor cursor = getDatabase().rawQuery(query, null)) {
            Set<String> newThemes = ConcurrentHashMap.newKeySet();
            int themesIndex = cursor.getColumnIndex(COLUMN_THEMES);
            while (cursor.moveToNext()) {
                if (themesIndex >= 0) {
                    String themes = cursor.getString(themesIndex);
                    if (!isNull(themes) && !themes.isEmpty()) {
                        for (String theme : themes.split(" ")) {
                            if (!theme.isEmpty()) {
                                newThemes.add(theme);
                            }
                        }
                    }
                }
            }
            return newThemes;
        }
    }
}