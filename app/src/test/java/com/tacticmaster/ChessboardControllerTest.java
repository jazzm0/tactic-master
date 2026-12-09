package com.tacticmaster;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.Intent;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.tacticmaster.board.ChessboardView;
import com.tacticmaster.db.DatabaseAccessor;
import com.tacticmaster.puzzle.Puzzle;
import com.tacticmaster.puzzle.PuzzleGame;
import com.tacticmaster.puzzle.PuzzleManager;
import com.tacticmaster.puzzle.PuzzleThemesDialogHelper;
import com.tacticmaster.settings.SettingsManager;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;

public class ChessboardControllerTest {

    @Mock
    private DatabaseAccessor databaseAccessor;

    @Mock
    SettingsManager settingsManager;

    @Mock
    private PuzzleThemesDialogHelper puzzleThemesDialogHelper;

    @Mock
    private ChessboardView chessboardView;

    @Mock
    private PuzzleTextViews puzzleTextViews;

    private ChessboardController chessboardController;

    private PuzzleGame puzzleGame;
    private Puzzle puzzleRecord;
    private List<PuzzleGame> puzzleGames;
    private List<Puzzle> puzzleRecords;

    @BeforeEach
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(settingsManager.getPlayerRating()).thenReturn(2333);
        when(settingsManager.isAutoplayEnabled()).thenReturn(false);
        String fen = "1rb2rk1/q5P1/4p2p/3p3p/3P1P2/2P5/2QK3P/3R2R1 b - - 0 29";
        String moves = "f8f7 c2h7 g8h7 g7g8q";
        this.puzzleGame = new PuzzleGame("1", fen, moves, 1049);
        this.puzzleRecord = new Puzzle("1", fen, moves, 1049);
        this.puzzleGames = new ArrayList<>();
        this.puzzleRecords = new ArrayList<>();
        this.puzzleRecords.add(this.puzzleRecord);
        this.puzzleGames.add(this.puzzleGame);
        this.puzzleRecords.add(new Puzzle("2", "fen1", "moves1", 1500));
        this.puzzleGames.add(new PuzzleGame("2", "fen1", "moves1", 1500));
        this.puzzleRecords.add(new Puzzle("3", "fen2", "moves2", 1600));
        this.puzzleGames.add(new PuzzleGame("3", "fen2", "moves2", 1600));
        this.puzzleRecords.add(new Puzzle("4", "fen3", "moves3", 1400));
        this.puzzleGames.add(new PuzzleGame("4", "fen3", "moves3", 1400));
        chessboardController = new ChessboardController(databaseAccessor, settingsManager, new PuzzleManager(databaseAccessor, 1600), puzzleThemesDialogHelper, chessboardView, puzzleTextViews);
        when(puzzleTextViews.getFilterDropdown()).thenReturn(mock(MaterialAutoCompleteTextView.class));
        when(puzzleTextViews.getFilterButton()).thenReturn(mock(MaterialButton.class));

    }

    @Test
    public void testLoadNextPuzzles() {
        when(databaseAccessor.getAllPuzzleCount()).thenReturn(256);
        when(databaseAccessor.getSolvedPuzzleCount()).thenReturn(5);
        when(settingsManager.getPlayerRating()).thenReturn(2333);
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet())).thenReturn(new ArrayList<>()).thenReturn(new ArrayList<>()).thenReturn(puzzleRecords);

        chessboardController.loadNextPuzzle();

        verify(databaseAccessor, times(3)).getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet());
        verify(chessboardView).setPuzzle(puzzleGame);
        verify(puzzleTextViews).setPuzzleId(puzzleGame.getPuzzleId());
        verify(puzzleTextViews).setPuzzleRating(puzzleGame.rating());
        verify(puzzleTextViews).setPuzzlesSolvedCount(5, 256);
        verify(puzzleTextViews).setPlayerRating(2333);
        verify(puzzleThemesDialogHelper).prepareDialogContent(any(), any(), any(), any());
    }

    @Test
    public void testLoadNextPuzzlesNoUnsolvedLeft() {
        when(databaseAccessor.getAllPuzzleCount()).thenReturn(256);
        when(databaseAccessor.getSolvedPuzzleCount()).thenReturn(5);
        when(settingsManager.getPlayerRating()).thenReturn(2333);
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet())).thenReturn(new ArrayList<>());

        chessboardController.loadNextPuzzle();

        // verify(databaseAccessor, atLeast(10)).getPuzzlesWithinRange(anyInt(), anyInt(), anyList());
        verify(chessboardView, never()).setPuzzle(any());
        verify(puzzleTextViews, never()).setPuzzleId(any());
    }

    @Test
    public void testLoadPuzzleById() {
        when(databaseAccessor.getPuzzleById("1")).thenReturn(puzzleRecord);

        // load puzzle that is not already in the loaded puzzles-List
        chessboardController.loadPuzzleById("1");

        verify(chessboardView, times(1)).setPuzzle(puzzleGame);
        verify(puzzleTextViews, times(1)).setPuzzleId(puzzleGame.getPuzzleId());
        verify(puzzleTextViews, times(1)).setPuzzleRating(puzzleGame.rating());

        puzzleGame.getNextMove();
        // load puzzle that is already in the loaded puzzles-List
        chessboardController.loadPuzzleById("1");

        verify(chessboardView, times(2)).setPuzzle(any());
        verify(puzzleTextViews, times(2)).setPuzzleId(puzzleGame.getPuzzleId());
        verify(puzzleTextViews, times(2)).setPuzzleRating(puzzleGame.rating());
    }

    @Test
    public void testLoadPreviousPuzzle() {
        // Mock the database to return a list of puzzles
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet())).thenReturn(puzzleRecords);

        // Load the first puzzle
        chessboardController.loadNextPuzzle();
        verify(chessboardView).setPuzzle(puzzleGames.get(0));

        // Load the second puzzle
        chessboardController.loadNextPuzzle();
        verify(chessboardView).setPuzzle(puzzleGames.get(1));

        // Go back to the previous puzzle
        chessboardController.loadPreviousPuzzle();
        verify(chessboardView, times(2)).setPuzzle(puzzleGames.get(0));

        // Wrap around to the last puzzle when going back from the first puzzle
        chessboardController.loadPreviousPuzzle();
        verify(chessboardView, atLeastOnce()).setPuzzle(puzzleGames.get(puzzleGames.size() - 1));
    }

    @Test
    public void testOnPuzzleSolved() {
        var newPuzzles = new ArrayList<Puzzle>();
        newPuzzles.add(new Puzzle("2", "fen", "moves", 1000));
        newPuzzles.add(new Puzzle("3", "fen", "moves", 1000));

        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords)
                .thenReturn(newPuzzles);

        when(databaseAccessor.wasNotSolved(any())).thenReturn(true);

        chessboardController.loadNextPuzzle();

        chessboardController.onPuzzleSolved(puzzleGame);

        verify(databaseAccessor).setSolved(puzzleGame.getPuzzleId());
        verify(settingsManager).setPlayerRating(anyInt());
        verify(puzzleTextViews, atLeastOnce()).setPlayerRating(anyInt());

        chessboardController.onAfterPuzzleFinished(puzzleGame);

        // check that chessboardController.loadNextPuzzle() was not executed again (because autoplay=false)
        verify(chessboardView, times(1)).setPuzzle(any());

        chessboardController.setAutoplay(true);
        chessboardController.onPuzzleSolved(puzzleGame);
        chessboardController.onAfterPuzzleFinished(puzzleGame);
        // check that chessboardController.loadNextPuzzle() was executed once more (because autoplay=true)
        verify(chessboardView, times(2)).setPuzzle(any());
    }

    @Test
    public void testOnPuzzleNotSolved() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet())).thenReturn(puzzleRecords);
        chessboardController.loadNextPuzzle();
        when(databaseAccessor.wasNotSolved(any())).thenReturn(true);

        chessboardController.onPuzzleNotSolved(puzzleGame);

        verify(settingsManager).setPlayerRating(anyInt());
        verify(puzzleTextViews, atLeastOnce()).setPlayerRating(anyInt());
        verify(puzzleThemesDialogHelper).prepareDialogContent(any(), any(), any(), any());
    }

    @Test
    public void testOnPuzzleSolvedUpdatesSolvedState() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet())).thenReturn(puzzleRecords);
        chessboardController.loadNextPuzzle();
        Assertions.assertFalse(puzzleGame.solved());
        when(databaseAccessor.wasNotSolved(puzzleGame.getPuzzleId())).thenReturn(true);

        chessboardController.onPuzzleSolved(puzzleGame);

        verify(databaseAccessor).setSolved(puzzleGame.getPuzzleId());
        Assertions.assertTrue(puzzleGame.solved());
        verify(puzzleThemesDialogHelper).prepareDialogContent(any(), any(), any(), any());
    }

    @Test
    public void testLoadPuzzleByIdDisplaysSolvedState() {
        when(databaseAccessor.getPuzzleById("1")).thenReturn(new Puzzle("1", "fen", "moves", 1000, "endgame", true));

        chessboardController.loadPuzzleById("1");

        verify(puzzleTextViews).setPuzzleSolved(true);
    }

    @Test
    public void testPuzzleIdLinkClicked() {
        String puzzleId = "12345";
        when(databaseAccessor.getPuzzleById(puzzleId)).thenReturn(new Puzzle(puzzleId, "fen", "moves", 1000));
        when(chessboardView.getContext()).thenReturn(mock(Context.class));
        chessboardController.loadPuzzleById(puzzleId);

        chessboardController.puzzleIdLinkClicked();

        Intent expectedIntent = new Intent(Intent.ACTION_SEND);
        expectedIntent.putExtra(Intent.EXTRA_TEXT, "https://lichess.org/training/" + puzzleId);
        expectedIntent.setType("text/plain");

        verify(chessboardView.getContext()).startActivity(Intent.createChooser(expectedIntent, null));
    }

    @Test
    public void testShareFenClicked() {
        String puzzleId = "12345";
        when(databaseAccessor.getPuzzleById(puzzleId)).thenReturn(new Puzzle(puzzleId, "somefen", "moves", 1000));
        Context context = mock(Context.class);
        when(chessboardView.getContext()).thenReturn(context);
        chessboardController.loadPuzzleById(puzzleId);

        chessboardController.shareFenClicked();

        Intent expectedIntent = new Intent(Intent.ACTION_SEND);
        expectedIntent.putExtra(Intent.EXTRA_TEXT, "somefen");
        expectedIntent.setType("text/plain");
        verify(context).startActivity(Intent.createChooser(expectedIntent,
                context.getString(R.string.share_fen_chooser_title)));
    }

    @Test
    public void testPuzzleIdLinkClicked_NoHandlerActivity_DoesNotCrash() {
        String puzzleId = "12345";
        when(databaseAccessor.getPuzzleById(puzzleId)).thenReturn(new Puzzle(puzzleId, "fen", "moves", 1000));
        Context context = mock(Context.class);
        when(chessboardView.getContext()).thenReturn(context);
        org.mockito.Mockito.doThrow(new android.content.ActivityNotFoundException())
                .when(context).startActivity(any());
        chessboardController.loadPuzzleById(puzzleId);

        // Must swallow ActivityNotFoundException rather than propagate.
        chessboardController.puzzleIdLinkClicked();

        verify(context).startActivity(any());
    }

    @Test
    public void testShareFenClicked_NoHandlerActivity_DoesNotCrash() {
        String puzzleId = "12345";
        when(databaseAccessor.getPuzzleById(puzzleId)).thenReturn(new Puzzle(puzzleId, "somefen", "moves", 1000));
        Context context = mock(Context.class);
        when(chessboardView.getContext()).thenReturn(context);
        org.mockito.Mockito.doThrow(new android.content.ActivityNotFoundException())
                .when(context).startActivity(any());
        chessboardController.loadPuzzleById(puzzleId);

        // Must swallow ActivityNotFoundException rather than propagate.
        chessboardController.shareFenClicked();

        verify(context).startActivity(any());
    }

    @Test
    void testConstructorWithNullDatabaseAccessorThrowsException() {
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                new ChessboardController(null, settingsManager, mock(PuzzleManager.class), mock(PuzzleThemesDialogHelper.class),
                        mock(ChessboardView.class), mock(PuzzleTextViews.class)));
    }

    @Test
    void testConstructorWithNullSettingsManagerThrowsException() {
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                new ChessboardController(mock(DatabaseAccessor.class), null, mock(PuzzleManager.class),
                        mock(PuzzleThemesDialogHelper.class), mock(ChessboardView.class), mock(PuzzleTextViews.class)));
    }

    @Test
    void testConstructorWithNullPuzzleManagerThrowsException() {
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                new ChessboardController(mock(DatabaseAccessor.class), settingsManager, null, mock(PuzzleThemesDialogHelper.class),
                        mock(ChessboardView.class), mock(PuzzleTextViews.class)));
    }

    @Test
    void testConstructorWithNullChessboardViewThrowsException() {
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                new ChessboardController(mock(DatabaseAccessor.class), settingsManager, mock(PuzzleManager.class),
                        mock(PuzzleThemesDialogHelper.class), null, mock(PuzzleTextViews.class)));
    }

    @Test
    void testConstructorWithNullPuzzleTextViewsThrowsException() {
        Assertions.assertThrows(IllegalArgumentException.class, () ->
                new ChessboardController(mock(DatabaseAccessor.class), settingsManager, mock(PuzzleManager.class),
                        mock(PuzzleThemesDialogHelper.class), mock(ChessboardView.class), null));
    }

    @Test
    void testLoadPuzzleByIdWithNullIdDoesNotLoad() {
        chessboardController.loadPuzzleById(null);

        verify(chessboardView).makeText(R.string.invalid_puzzle_id);
        verify(chessboardView, never()).setPuzzle(any());
    }

    @Test
    void testLoadPuzzleByIdWithEmptyIdDoesNotLoad() {
        chessboardController.loadPuzzleById("   ");

        verify(chessboardView).makeText(R.string.invalid_puzzle_id);
        verify(chessboardView, never()).setPuzzle(any());
    }

    @Test
    void testLoadNextPuzzleWithUnexpectedExceptionPropagates() {
        // Regression: loadNextPuzzle used to catch (Exception) and silently show
        // "no more puzzles" for any failure, hiding programming errors. Only
        // NoSuchElementException should be treated as "no more puzzles".
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenThrow(new RuntimeException("Database error"));

        Assertions.assertThrows(RuntimeException.class,
                () -> chessboardController.loadNextPuzzle());
        verify(chessboardView, never()).makeText(R.string.no_more_puzzles);
    }

    @Test
    void testLoadPuzzleByIdWithUnexpectedExceptionPropagates() {
        // Regression: loadPuzzleById used to catch (Exception) and silently show
        // "invalid puzzle id" for any failure. Only NoSuchElementException should
        // be treated as a missing puzzle.
        when(databaseAccessor.getPuzzleById("invalid"))
                .thenThrow(new RuntimeException("Database error"));

        Assertions.assertThrows(RuntimeException.class,
                () -> chessboardController.loadPuzzleById("invalid"));
        verify(chessboardView, never()).makeText(R.string.invalid_puzzle_id);
    }

    @Test
    void testLoadNextPuzzleShowsMessageOnNoSuchElement() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenThrow(new java.util.NoSuchElementException("none"));

        chessboardController.loadNextPuzzle();

        verify(chessboardView).makeText(R.string.no_more_puzzles);
    }

    @Test
    void testLoadPuzzleByIdShowsMessageOnNoSuchElement() {
        when(databaseAccessor.getPuzzleById("missing"))
                .thenThrow(new java.util.NoSuchElementException("none"));

        chessboardController.loadPuzzleById("missing");

        verify(chessboardView).makeText(R.string.invalid_puzzle_id);
    }

    @Test
    void testPuzzleHintClickedCallsChessboardView() {
        chessboardController.puzzleHintClicked();

        verify(chessboardView).puzzleHintClicked();
    }

    @Test
    void testSetAutoplayUpdatesStateAndDatabase() {
        chessboardController.setAutoplay(true);

        Assertions.assertTrue(chessboardController.getAutoplay());
        verify(settingsManager).setAutoplayEnabled(true);

        chessboardController.setAutoplay(false);

        Assertions.assertFalse(chessboardController.getAutoplay());
        verify(settingsManager).setAutoplayEnabled(false);
    }

    @Test
    void testRenderPuzzleUpdatesAllViews() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);
        when(databaseAccessor.getAllPuzzleCount()).thenReturn(100);
        when(databaseAccessor.getSolvedPuzzleCount()).thenReturn(25);

        chessboardController.loadNextPuzzle();

        verify(chessboardView).setPuzzle(any(PuzzleGame.class));
        verify(puzzleTextViews).setPuzzleId(anyString());
        verify(puzzleTextViews).setPuzzleRating(anyInt());
        verify(puzzleTextViews).setPuzzlesSolvedCount(25, 100);
        verify(puzzleTextViews).setPlayerRating(anyInt());
        verify(puzzleTextViews).setPuzzleSolved(any(Boolean.class));
        verify(puzzleThemesDialogHelper).prepareDialogContent(any(), any(), any(), any());
    }

    @Test
    void testOnPuzzleSolvedWithAlreadySolvedPuzzleDoesNotUpdate() {
        when(databaseAccessor.wasNotSolved(puzzleGame.getPuzzleId())).thenReturn(false);

        chessboardController.onPuzzleSolved(puzzleGame);

        verify(databaseAccessor, never()).setSolved(anyString());
        verify(settingsManager, never()).setPlayerRating(anyInt());
    }

    @Test
    void testOnPuzzleNotSolvedWithAlreadySolvedPuzzleDoesNotUpdate() {
        when(databaseAccessor.wasNotSolved(puzzleGame.getPuzzleId())).thenReturn(false);

        chessboardController.onPuzzleNotSolved(puzzleGame);

        verify(settingsManager, never()).setPlayerRating(anyInt());
    }

    @Test
    void testOnAfterPuzzleFinishedWithAutoplayLoadsNext() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        chessboardController.setAutoplay(true);
        chessboardController.loadNextPuzzle(); // Load first puzzle

        chessboardController.onAfterPuzzleFinished(puzzleGame);

        verify(chessboardView, times(2)).setPuzzle(any()); // Once for initial load, once for autoplay
    }

    @Test
    void testOnAfterPuzzleFinishedWithoutAutoplayDoesNotLoadNext() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        chessboardController.setAutoplay(false);
        chessboardController.loadNextPuzzle(); // Load first puzzle

        chessboardController.onAfterPuzzleFinished(puzzleGame);

        verify(chessboardView, times(1)).setPuzzle(any()); // Only once for initial load
    }

    @Test
    void testCleanupCallsPuzzleTextViewsCleanup() {
        chessboardController.cleanup();

        verify(puzzleTextViews).cleanup();
        verify(databaseAccessor).close();
    }

    @Test
    void testMultipleCleanupCallsAreSafe() {
        chessboardController.cleanup();
        chessboardController.cleanup();

        verify(puzzleTextViews, times(2)).cleanup();
    }

    @Test
    void testPlayerRatingUpdateFlow() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        String fen = "1rb2rk1/q5P1/4p2p/3p3p/3P1P2/2P5/2QK3P/3R2R1 b - - 0 29";
        String moves = "f8f7 c2h7 g8h7 g7g8q";

        var puzzleGame = new PuzzleGame("1", fen, moves, 2600);

        when(databaseAccessor.wasNotSolved(puzzleGame.getPuzzleId())).thenReturn(true);

        chessboardController.loadNextPuzzle();

        chessboardController.onPuzzleSolved(puzzleGame);

        verify(settingsManager).setPlayerRating(2359);
        verify(puzzleTextViews).updatePlayerRating(2333, 2359);
    }

    @Test
    public void testRefreshFromSettingsReturnsFalseWhenRatingUnchanged() {
        // Constructor cached playerRating=2333 from setUp.
        when(settingsManager.getPlayerRating()).thenReturn(2333);
        when(settingsManager.isAutoplayEnabled()).thenReturn(false);

        Assertions.assertFalse(chessboardController.refreshFromSettings());

        verify(databaseAccessor, never())
                .getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet());
        verify(puzzleTextViews, never()).setPlayerRating(anyInt());
    }

    @Test
    public void testRefreshFromSettingsLoadsNewPuzzleWhenRatingChanged() {
        when(databaseAccessor.getAllPuzzleCount()).thenReturn(256);
        when(databaseAccessor.getSolvedPuzzleCount()).thenReturn(5);
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);
        // Prime the manager so the cache has something to clear.
        chessboardController.loadNextPuzzle();

        when(settingsManager.getPlayerRating()).thenReturn(1800);

        Assertions.assertTrue(chessboardController.refreshFromSettings());

        verify(puzzleTextViews, atLeastOnce()).setPlayerRating(1800);
        // After refresh, render uses the freshly loaded puzzle.
        verify(chessboardView, atLeastOnce()).setPuzzle(any());
    }

    @Test
    public void testRefreshFromSettingsDoesNotCrashWhenNoPuzzlesAvailable() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(new ArrayList<>());
        when(settingsManager.getPlayerRating()).thenReturn(1800);

        // Must not throw even though DB has no puzzles for the new band.
        Assertions.assertTrue(chessboardController.refreshFromSettings());

        verify(puzzleTextViews, atLeastOnce()).setPlayerRating(1800);
    }

    @Test
    public void testRefreshFromSettingsRefreshesAutoplay() {
        // Constructor cached autoplay=false from setUp.
        when(settingsManager.isAutoplayEnabled()).thenReturn(true);
        when(settingsManager.getPlayerRating()).thenReturn(2333); // unchanged

        chessboardController.refreshFromSettings();

        Assertions.assertTrue(chessboardController.getAutoplay());
    }

    @Test
    public void testRefreshFromSettingsReloadsPiecesWhenSetChanged() {
        // setUp left getPieceSet() unstubbed, so the constructor cached null.
        when(settingsManager.getPieceSet()).thenReturn("lichess");
        when(settingsManager.getPlayerRating()).thenReturn(2333); // unchanged

        chessboardController.refreshFromSettings();

        verify(chessboardView).reloadPieces("lichess");
    }

    @Test
    public void testRefreshFromSettingsDoesNotReloadPiecesWhenSetUnchanged() {
        // Prime the cached piece set, then refresh with the same value.
        when(settingsManager.getPieceSet()).thenReturn("classic");
        when(settingsManager.getPlayerRating()).thenReturn(2333);
        chessboardController.refreshFromSettings(); // caches "classic", reloads once

        chessboardController.refreshFromSettings(); // same set — no further reload

        verify(chessboardView, times(1)).reloadPieces("classic");
    }

    @Test
    void testRenderPuzzlePersistsCurrentPuzzleId() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        chessboardController.loadNextPuzzle();

        verify(settingsManager).setLastPuzzleId(puzzleGame.getPuzzleId());
    }

    @Test
    void testRestoreLastPuzzleOrLoadNextWithNullFallsBackToLoadNext() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        chessboardController.restoreLastPuzzleOrLoadNext(null);

        verify(chessboardView).setPuzzle(puzzleGame);
    }

    @Test
    void testRestoreLastPuzzleOrLoadNextWithEmptyFallsBackToLoadNext() {
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        chessboardController.restoreLastPuzzleOrLoadNext("   ");

        verify(chessboardView).setPuzzle(puzzleGame);
    }

    @Test
    void testRestoreLastPuzzleOrLoadNextWithValidIdLoadsThatPuzzle() {
        when(databaseAccessor.getPuzzleById("1")).thenReturn(puzzleRecord);

        chessboardController.restoreLastPuzzleOrLoadNext("1");

        verify(chessboardView).setPuzzle(puzzleGame);
        verify(puzzleTextViews).setPuzzleId(puzzleGame.getPuzzleId());
    }

    @Test
    void testRestoreLastPuzzleOrLoadNextWithUnknownIdFallsBackToLoadNext() {
        when(databaseAccessor.getPuzzleById("gone"))
                .thenThrow(new java.util.NoSuchElementException("missing"));
        when(databaseAccessor.getPuzzlesWithinRange(anyInt(), anyInt(), anySet(), anySet()))
                .thenReturn(puzzleRecords);

        chessboardController.restoreLastPuzzleOrLoadNext("gone");

        // Falls back silently — no "invalid puzzle" toast, and the next puzzle is loaded.
        verify(chessboardView, never()).makeText(R.string.invalid_puzzle_id);
        verify(chessboardView).setPuzzle(puzzleGame);
    }
}
