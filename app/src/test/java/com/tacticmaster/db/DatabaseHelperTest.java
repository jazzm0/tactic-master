package com.tacticmaster.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.res.AssetManager;
import android.database.sqlite.SQLiteDatabase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Arrays;

class DatabaseHelperTest {

    @Mock
    private Context mockContext;

    @Mock
    private AssetManager mockAssetManager;

    @Mock
    private File mockFilesDir;

    private DatabaseHelper databaseHelper;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockContext.getFilesDir()).thenReturn(mockFilesDir);
        when(mockFilesDir.getPath()).thenReturn("");
        when(mockContext.getAssets()).thenReturn(mockAssetManager);
    }

    @Test
    void testOnUpgradeNoChangeNeeded() {
        databaseHelper = new DatabaseHelper(mockContext);
        SQLiteDatabase mockDb = mock(SQLiteDatabase.class);

        // Version 4 to 4 should not trigger any upgrade logic
        databaseHelper.onUpgrade(mockDb, 4, 4);

        // Should complete without error since no upgrade logic runs
        assertNotNull(databaseHelper);
    }

    @Test
    void testOnUpgradeSkipsOlderVersions() {
        databaseHelper = new DatabaseHelper(mockContext);
        SQLiteDatabase mockDb = mock(SQLiteDatabase.class);

        // Version 1 to 2 should not trigger upgrade logic (no conditions match)
        databaseHelper.onUpgrade(mockDb, 1, 2);

        // Should complete without error since no upgrade conditions are met
        assertNotNull(databaseHelper);
    }

    @Test
    void testOnCreate() {
        databaseHelper = new DatabaseHelper(mockContext);
        SQLiteDatabase mockDb = mock(SQLiteDatabase.class);

        databaseHelper.onCreate(mockDb);

        // onCreate is empty, should complete without error
        assertNotNull(databaseHelper);
    }

    @Test
    void testDatabaseConstants() {
        assertEquals("puzzle.db", DatabaseHelper.DATABASE_NAME);
    }

    @Test
    void testCreateDatabaseDeclaresIOExceptionNotError() throws Exception {
        // Regression: createDatabase used to wrap IOException as java.lang.Error, which
        // signals JVM-level unrecoverable failures and bypasses normal catch(Exception) handlers.
        Method createDatabase = DatabaseHelper.class.getMethod("createDatabase");
        Class<?>[] thrown = createDatabase.getExceptionTypes();
        assertTrue(Arrays.asList(thrown).contains(IOException.class),
                "createDatabase should declare IOException, found: " + Arrays.toString(thrown));
        for (Class<?> t : thrown) {
            assertFalse(Error.class.isAssignableFrom(t),
                    "createDatabase must not declare java.lang.Error: " + t);
        }
    }

    @Test
    void testEnsureIndexesCreatesSolvedRatingIndexAndClosesConnection() {
        DatabaseHelper helper = spy(new DatabaseHelper(mockContext));
        SQLiteDatabase mockDb = mock(SQLiteDatabase.class);
        doReturn(mockDb).when(helper).openDatabase();

        helper.ensureIndexes();

        verify(mockDb).execSQL(DatabaseHelper.CREATE_SOLVED_RATING_INDEX);
        verify(mockDb).close();
    }

    @Test
    void testSolvedRatingIndexIsIdempotentAndCoversQueryColumns() {
        String sql = DatabaseHelper.CREATE_SOLVED_RATING_INDEX;
        assertTrue(sql.contains("IF NOT EXISTS"), "Index creation runs on every start, must be idempotent: " + sql);
        assertTrue(sql.contains("(" + PuzzleTable.COLUMN_SOLVED + ", " + PuzzleTable.COLUMN_RATING + ")"),
                "Index must lead with solved, then rating: " + sql);
    }
}
