package com.tacticmaster.db;

import static com.tacticmaster.db.PuzzleTable.COLUMN_PUZZLE_ID;
import static com.tacticmaster.db.PuzzleTable.COLUMN_RATING;
import static com.tacticmaster.db.PuzzleTable.COLUMN_SOLVED;
import static com.tacticmaster.db.PuzzleTable.COLUMN_THEMES;
import static com.tacticmaster.db.PuzzleTable.PUZZLE_TABLE_NAME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.tacticmaster.puzzle.Puzzle;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

class DatabaseAccessorTest {

    @Mock
    private DatabaseHelper mockDbHelper;

    @Mock
    private SQLiteDatabase mockDatabase;

    @Mock
    private Cursor mockCursor;

    private DatabaseAccessor databaseAccessor;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockDbHelper.openDatabase()).thenReturn(mockDatabase);
        when(mockDatabase.isOpen()).thenReturn(true);
        databaseAccessor = new DatabaseAccessor(mockDbHelper);
    }

    @Test
    void testSetSolved() {
        String puzzleId = "12345";
        databaseAccessor.setSolved(puzzleId);
        verify(mockDatabase).execSQL("UPDATE " + PUZZLE_TABLE_NAME + " SET " + COLUMN_SOLVED + " = 1 WHERE " + COLUMN_PUZZLE_ID + " = ?", new String[]{puzzleId});
    }

    @Test
    void testGetSolvedPuzzleCount() {
        when(mockDatabase.rawQuery("SELECT COUNT(*) FROM " + PUZZLE_TABLE_NAME + " WHERE " + COLUMN_SOLVED + " = 1", null)).thenReturn(mockCursor);
        when(mockCursor.moveToFirst()).thenReturn(true);
        when(mockCursor.getInt(0)).thenReturn(5);

        int count = databaseAccessor.getSolvedPuzzleCount();
        assertEquals(5, count);
    }

    @Test
    void testGetAllPuzzleCount() {
        when(mockDatabase.rawQuery("SELECT COUNT(*) FROM " + PUZZLE_TABLE_NAME, null)).thenReturn(mockCursor);
        when(mockCursor.moveToFirst()).thenReturn(true);
        when(mockCursor.getInt(0)).thenReturn(10);

        int count = databaseAccessor.getAllPuzzleCount();
        assertEquals(10, count);
    }

    @Test
    void testGetPuzzlesWithinRange() {
        Set<String> excludedIds = new HashSet<>();
        excludedIds.add("123");
        excludedIds.add("456");

        Set<String> themes = new HashSet<>();
        themes.add("theme1");
        themes.add("theme2");

        // Mock with any string array since the order of themes/IDs may vary
        when(mockDatabase.rawQuery(anyString(), any(String[].class))).thenReturn(mockCursor);

        when(mockCursor.moveToNext()).thenReturn(true, true, true, false); // 3 rows
        when(mockCursor.getColumnIndex(COLUMN_PUZZLE_ID)).thenReturn(0);
        when(mockCursor.getColumnIndex(PuzzleTable.COLUMN_FEN)).thenReturn(1);
        when(mockCursor.getColumnIndex(PuzzleTable.COLUMN_MOVES)).thenReturn(2);
        when(mockCursor.getColumnIndex(COLUMN_RATING)).thenReturn(3);
        when(mockCursor.getColumnIndex(COLUMN_SOLVED)).thenReturn(4);
        when(mockCursor.getColumnIndex(COLUMN_THEMES)).thenReturn(5);

        when(mockCursor.getString(0)).thenReturn("puzzle1", "puzzle2", "puzzle3");
        when(mockCursor.getString(1)).thenReturn("fen1", "fen2", "fen3");
        when(mockCursor.getString(2)).thenReturn("moves1", "moves2", "moves3");
        when(mockCursor.getInt(3)).thenReturn(1700, 1750, 1800);
        when(mockCursor.getInt(4)).thenReturn(0, 0, 0);
        when(mockCursor.getString(5)).thenReturn("theme1", "theme2", "theme3");

        List<Puzzle> puzzles = databaseAccessor.getPuzzlesWithinRange(1600, 1800, excludedIds, themes);

        assertEquals(3, puzzles.size());
        assertEquals("puzzle1", puzzles.get(0).puzzleId());
        assertEquals("puzzle2", puzzles.get(1).puzzleId());
        assertEquals("puzzle3", puzzles.get(2).puzzleId());
    }

    @Test
    public void testGetPuzzlesWithinRange_ratingsAreParameterizedNotInterpolated() {
        when(mockDatabase.rawQuery(anyString(), any(String[].class))).thenReturn(mockCursor);
        when(mockCursor.moveToNext()).thenReturn(false);

        databaseAccessor.getPuzzlesWithinRange(1600, 1800, new HashSet<>(), new HashSet<>());

        ArgumentCaptor<String> queryCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String[]> argsCaptor = ArgumentCaptor.forClass(String[].class);
        verify(mockDatabase).rawQuery(queryCaptor.capture(), argsCaptor.capture());

        String query = queryCaptor.getValue();
        // Ratings must be bound parameters, not interpolated.
        assertFalse(query.contains("1600"), "Lowest rating must not be interpolated into SQL: " + query);
        assertFalse(query.contains("1800"), "Highest rating must not be interpolated into SQL: " + query);
        assertTrue(query.contains(COLUMN_RATING + " >= ?"));
        assertTrue(query.contains(COLUMN_RATING + " <= ?"));

        String[] args = argsCaptor.getValue();
        assertEquals("1600", args[0]);
        assertEquals("1800", args[1]);
    }

    @Test
    public void testGetPuzzlesWithinRange_themeFilterUsesWordBoundary() {
        // Regression: LIKE '%mate%' incorrectly matched 'mateIn1', 'mateIn2', etc.
        // Theme matching must be on whole tokens.
        Set<String> themes = new HashSet<>();
        themes.add("mate");

        when(mockDatabase.rawQuery(anyString(), any(String[].class))).thenReturn(mockCursor);
        when(mockCursor.moveToNext()).thenReturn(false);

        databaseAccessor.getPuzzlesWithinRange(1000, 2000, new HashSet<>(), themes);

        ArgumentCaptor<String[]> argsCaptor = ArgumentCaptor.forClass(String[].class);
        verify(mockDatabase).rawQuery(anyString(), argsCaptor.capture());

        String[] args = argsCaptor.getValue();
        boolean foundBoundedMatch = false;
        for (String arg : args) {
            if ("% mate %".equals(arg)) {
                foundBoundedMatch = true;
                break;
            }
            assertNotEquals("%mate%", arg, "Theme LIKE pattern must be word-bounded ('% mate %'), not substring ('%mate%')");
        }
        assertTrue(foundBoundedMatch, "Theme arg must be word-bounded; got: " + java.util.Arrays.toString(args));
    }

    @Test
    void testGetPuzzleById() {
        String puzzleId = "1";
        when(mockDatabase.rawQuery("SELECT * FROM " + PUZZLE_TABLE_NAME +
                " WHERE " + COLUMN_PUZZLE_ID + " = ?", new String[]{puzzleId})).thenReturn(mockCursor);
        when(mockCursor.moveToNext()).thenReturn(true, false); // 1 row
        when(mockCursor.getColumnIndex(COLUMN_PUZZLE_ID)).thenReturn(0);
        when(mockCursor.getColumnIndex(PuzzleTable.COLUMN_FEN)).thenReturn(1);
        when(mockCursor.getColumnIndex(PuzzleTable.COLUMN_MOVES)).thenReturn(2);
        when(mockCursor.getColumnIndex(COLUMN_RATING)).thenReturn(3);
        when(mockCursor.getString(0)).thenReturn(puzzleId);
        when(mockCursor.getString(1)).thenReturn("fen1");
        when(mockCursor.getString(2)).thenReturn("moves1");
        when(mockCursor.getInt(3)).thenReturn(1700);
        when(mockCursor.getInt(4)).thenReturn(50);
        when(mockCursor.getInt(5)).thenReturn(100);
        when(mockCursor.getInt(6)).thenReturn(10);
        when(mockCursor.getString(7)).thenReturn("theme1");
        when(mockCursor.getString(8)).thenReturn("url1");
        when(mockCursor.getString(9)).thenReturn("opening1");

        Puzzle puzzle = databaseAccessor.getPuzzleById(puzzleId);

        assertEquals(puzzleId, puzzle.puzzleId());

        when(mockDatabase.rawQuery("SELECT * FROM " + PUZZLE_TABLE_NAME +
                " WHERE " + COLUMN_PUZZLE_ID + " = ?", new String[]{"2"})).thenReturn(mockCursor);
        when(mockCursor.moveToNext()).thenReturn(false); // 0 rows

        assertThrows(NoSuchElementException.class, () -> databaseAccessor.getPuzzleById("2"));
    }

    @Test
    void testWasNotSolved() {
        String puzzleId = "12345";

        when(mockDatabase.rawQuery("SELECT " + COLUMN_SOLVED + " FROM " + PUZZLE_TABLE_NAME + " WHERE " + COLUMN_PUZZLE_ID + " = ?", new String[]{puzzleId}))
                .thenReturn(mockCursor);
        when(mockCursor.moveToFirst()).thenReturn(true);
        when(mockCursor.getInt(0)).thenReturn(0);

        boolean result = databaseAccessor.wasNotSolved(puzzleId);
        assertTrue(result);

        when(mockCursor.getInt(0)).thenReturn(1);

        result = databaseAccessor.wasNotSolved(puzzleId);
        assertFalse(result);

        when(mockCursor.moveToFirst()).thenReturn(false);

        result = databaseAccessor.wasNotSolved(puzzleId);
        assertTrue(result);
    }

    @Test
    public void testGetPuzzleThemes_emptyResult() {
        when(mockDatabase.rawQuery(anyString(), any())).thenReturn(mockCursor);
        when(mockCursor.getColumnIndex(COLUMN_THEMES)).thenReturn(-1);
        when(mockCursor.moveToNext()).thenReturn(false);

        Set<String> themes = databaseAccessor.getPuzzleThemes();
        assertTrue(themes.isEmpty());
    }

    @Test
    public void testGetPuzzleThemes_singleTheme() {
        when(mockDatabase.rawQuery(anyString(), any())).thenReturn(mockCursor);
        when(mockCursor.getColumnIndex(COLUMN_THEMES)).thenReturn(0);
        when(mockCursor.moveToNext()).thenReturn(true, false);
        when(mockCursor.getString(0)).thenReturn("strategy");

        Set<String> themes = databaseAccessor.getPuzzleThemes();
        assertEquals(1, themes.size());
        assertTrue(themes.contains("strategy"));
    }

    @Test
    public void testGetPuzzleThemes_multipleThemes() {
        when(mockDatabase.rawQuery(anyString(), any())).thenReturn(mockCursor);
        when(mockCursor.getColumnIndex(COLUMN_THEMES)).thenReturn(0);
        when(mockCursor.moveToNext()).thenReturn(true, true, false);
        when(mockCursor.getString(0)).thenReturn("strategy tactics", "endgame");

        Set<String> themes = databaseAccessor.getPuzzleThemes();
        assertEquals(3, themes.size());
        assertTrue(themes.contains("strategy"));
        assertTrue(themes.contains("tactics"));
        assertTrue(themes.contains("endgame"));
    }

    @Test
    public void testGetPuzzleThemes_emptyAndNullThemes() {
        when(mockDatabase.rawQuery(anyString(), any())).thenReturn(mockCursor);
        when(mockCursor.getColumnIndex(COLUMN_THEMES)).thenReturn(0);
        when(mockCursor.moveToNext()).thenReturn(true).thenReturn(true).thenReturn(true).thenReturn(false);
        when(mockCursor.getString(0)).thenReturn("").thenReturn(null).thenReturn("  ");

        Set<String> themes = databaseAccessor.getPuzzleThemes();
        assertTrue(themes.isEmpty());
    }

    @Test
    public void testGetPuzzleThemes_queryConstruction() {
        String expectedQuery = "SELECT DISTINCT " + COLUMN_THEMES + " FROM " + PUZZLE_TABLE_NAME +
                " WHERE " + COLUMN_THEMES + " IS NOT NULL AND " +
                COLUMN_THEMES + " != '' AND " + COLUMN_SOLVED + " = 0";
        when(mockDatabase.rawQuery(expectedQuery, null)).thenReturn(mockCursor);
        when(mockCursor.getColumnIndex(COLUMN_THEMES)).thenReturn(0);
        when(mockCursor.moveToNext()).thenReturn(false);

        databaseAccessor.getPuzzleThemes();
        verify(mockDatabase, times(1)).rawQuery(expectedQuery, null);
    }

    @Test
    void testConnectionIsOpenedOnceAndReused() {
        when(mockDatabase.rawQuery(anyString(), any())).thenReturn(mockCursor);

        databaseAccessor.wasNotSolved("1");
        databaseAccessor.setSolved("1");
        databaseAccessor.getPuzzleThemes();
        databaseAccessor.getPuzzlesWithinRange(1000, 2000, new HashSet<>(), new HashSet<>());

        verify(mockDbHelper, times(1)).openDatabase();
        verify(mockDatabase, never()).close();
    }

    @Test
    void testCloseClosesConnectionAndNextQueryReopens() {
        when(mockDatabase.rawQuery(anyString(), any())).thenReturn(mockCursor);
        databaseAccessor.wasNotSolved("1");

        databaseAccessor.close();
        verify(mockDatabase).close();

        databaseAccessor.wasNotSolved("1");
        verify(mockDbHelper, times(2)).openDatabase();
    }

    @Test
    void testCloseWithoutOpenConnectionIsSafe() {
        databaseAccessor.close();
        databaseAccessor.close();

        verify(mockDbHelper, never()).openDatabase();
    }

    @Test
    void testAllPuzzleCountIsQueriedOnce() {
        String query = "SELECT COUNT(*) FROM " + PUZZLE_TABLE_NAME;
        when(mockDatabase.rawQuery(query, null)).thenReturn(mockCursor);
        when(mockCursor.moveToFirst()).thenReturn(true);
        when(mockCursor.getInt(0)).thenReturn(10);

        assertEquals(10, databaseAccessor.getAllPuzzleCount());
        assertEquals(10, databaseAccessor.getAllPuzzleCount());

        verify(mockDatabase, times(1)).rawQuery(query, null);
    }

    @Test
    void testSolvedPuzzleCountIsCachedUntilSetSolved() {
        String query = "SELECT COUNT(*) FROM " + PUZZLE_TABLE_NAME + " WHERE " + COLUMN_SOLVED + " = 1";
        when(mockDatabase.rawQuery(query, null)).thenReturn(mockCursor);
        when(mockCursor.moveToFirst()).thenReturn(true);
        when(mockCursor.getInt(0)).thenReturn(5, 6);

        assertEquals(5, databaseAccessor.getSolvedPuzzleCount());
        assertEquals(5, databaseAccessor.getSolvedPuzzleCount());
        verify(mockDatabase, times(1)).rawQuery(query, null);

        databaseAccessor.setSolved("12345");

        assertEquals(6, databaseAccessor.getSolvedPuzzleCount());
        verify(mockDatabase, times(2)).rawQuery(query, null);
    }
}
