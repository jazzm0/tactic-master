package com.tacticmaster;

import static java.util.Objects.isNull;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.util.Log;

import com.tacticmaster.board.ChessboardView;
import com.tacticmaster.db.DatabaseAccessor;
import com.tacticmaster.puzzle.PuzzleGame;
import com.tacticmaster.puzzle.PuzzleManager;
import com.tacticmaster.puzzle.PuzzleThemesDialogHelper;
import com.tacticmaster.rating.EloRatingCalculator;
import com.tacticmaster.settings.SettingsManager;
import com.tacticmaster.sound.SoundPlayer;

import java.util.NoSuchElementException;
import java.util.Objects;

public class ChessboardController implements ChessboardView.PuzzleFinishedListener {

    private static final String TAG = "ChessboardController";
    private static final String LICHESS_TRAINING_URL = "https://lichess.org/training/";

    private final DatabaseAccessor databaseAccessor;
    private final ChessboardView chessboardView;
    private final PuzzleTextViews puzzleTextViews;
    private final PuzzleManager puzzleManager;
    private final PuzzleThemesDialogHelper puzzleThemesDialogHelper;
    private final SettingsManager settingsManager;

    private int playerRating;
    private boolean autoplay;
    private String pieceSet;

    public ChessboardController(
            DatabaseAccessor databaseAccessor,
            SettingsManager settingsManager,
            PuzzleManager puzzleManager,
            PuzzleThemesDialogHelper puzzleThemesDialogHelper,
            ChessboardView chessboardView,
            PuzzleTextViews puzzleTextViews) {

        if (isNull(databaseAccessor)) {
            throw new IllegalArgumentException("DatabaseAccessor cannot be null");
        }
        if (isNull(settingsManager)) {
            throw new IllegalArgumentException("SettingsManager cannot be null");
        }
        if (isNull(puzzleManager)) {
            throw new IllegalArgumentException("PuzzleManager cannot be null");
        }
        if (isNull(puzzleThemesDialogHelper)) {
            throw new IllegalArgumentException("PuzzleThemesDialogHelper cannot be null");
        }
        if (isNull(chessboardView)) {
            throw new IllegalArgumentException("ChessboardView cannot be null");
        }
        if (isNull(puzzleTextViews)) {
            throw new IllegalArgumentException("PuzzleTextViews cannot be null");
        }

        this.databaseAccessor = databaseAccessor;
        this.settingsManager = settingsManager;
        this.puzzleManager = puzzleManager;
        this.puzzleThemesDialogHelper = puzzleThemesDialogHelper;
        this.chessboardView = chessboardView;
        this.puzzleTextViews = puzzleTextViews;

        this.chessboardView.setPuzzleSolvedListener(this);
        this.playerRating = settingsManager.getPlayerRating();
        this.autoplay = settingsManager.isAutoplayEnabled();
        this.pieceSet = settingsManager.getPieceSet();
        Log.d(TAG, "ChessboardController initialized with player rating: " + playerRating);
    }

    private void updatePlayerRating(int opponentRating, double result) {
        var newRating = EloRatingCalculator.calculateNewRating(playerRating, opponentRating, result);
        settingsManager.setPlayerRating(newRating);
        puzzleTextViews.updatePlayerRating(playerRating, newRating);
        this.playerRating = newRating;
        puzzleManager.updateRating(newRating, false);
    }

    /**
     * Re-syncs cached settings (player rating, autoplay, piece set) from
     * {@link SettingsManager}. If the piece set changed, the board reloads its
     * bitmaps. If the player rating changed, the puzzle cache is cleared and a
     * fresh puzzle is loaded at the new band — in that case this method renders,
     * and returns {@code true} so the caller skips a redundant render.
     */
    public boolean refreshFromSettings() {
        this.autoplay = settingsManager.isAutoplayEnabled();

        String storedPieceSet = settingsManager.getPieceSet();
        if (!Objects.equals(storedPieceSet, pieceSet)) {
            this.pieceSet = storedPieceSet;
            chessboardView.reloadPieces(storedPieceSet);
        }

        int storedRating = settingsManager.getPlayerRating();
        if (storedRating == playerRating) {
            return false;
        }
        this.playerRating = storedRating;
        puzzleTextViews.setPlayerRating(storedRating);
        puzzleManager.updateRating(storedRating, true);
        loadNextPuzzle();
        return true;
    }


    public void renderPuzzle() {
        var puzzle = puzzleManager.getCurrentPuzzle();
        chessboardView.setPuzzle(puzzle);
        settingsManager.setLastPuzzleId(puzzle.getPuzzleId());

        puzzleTextViews.setPuzzleId(puzzle.getPuzzleId());
        puzzleTextViews.setPuzzleRating(puzzle.rating());
        puzzleTextViews.setPuzzlesSolvedCount(databaseAccessor.getSolvedPuzzleCount(), databaseAccessor.getAllPuzzleCount());
        puzzleTextViews.setPlayerRating(playerRating);
        puzzleTextViews.setPuzzleSolved(puzzle.solved());
        puzzleThemesDialogHelper.prepareDialogContent(chessboardView.getContext(), puzzleTextViews.getFilterButton(), puzzleTextViews.getFilterDropdown(), this::renderPuzzle);
    }

    public void loadPreviousPuzzle() {
        puzzleManager.moveToPreviousPuzzle();
        renderPuzzle();
    }

    public void loadNextPuzzle() {
        try {
            puzzleManager.moveToNextPuzzle();
        } catch (NoSuchElementException e) {
            chessboardView.makeText(R.string.no_more_puzzles);
            Log.w(TAG, "No more puzzles available", e);
            return;
        }
        renderPuzzle();
        Log.d(TAG, "Successfully loaded next puzzle");
    }

    public void restoreLastPuzzleOrLoadNext(String lastPuzzleId) {
        if (isNull(lastPuzzleId) || lastPuzzleId.trim().isEmpty()) {
            loadNextPuzzle();
            return;
        }
        try {
            puzzleManager.loadPuzzleById(lastPuzzleId);
        } catch (NoSuchElementException e) {
            Log.w(TAG, "Saved puzzle ID no longer available, loading next: " + lastPuzzleId, e);
            loadNextPuzzle();
            return;
        }
        renderPuzzle();
        Log.d(TAG, "Restored last puzzle: " + lastPuzzleId);
    }

    public void loadPuzzleById(String puzzleId) {
        if (isNull(puzzleId) || puzzleId.trim().isEmpty()) {
            Log.w(TAG, "Invalid puzzle ID provided: " + puzzleId);
            chessboardView.makeText(R.string.invalid_puzzle_id);
            return;
        }

        try {
            puzzleManager.loadPuzzleById(puzzleId);
        } catch (NoSuchElementException e) {
            chessboardView.makeText(R.string.invalid_puzzle_id);
            Log.w(TAG, "Invalid puzzle ID: " + puzzleId, e);
            return;
        }
        renderPuzzle();
        Log.d(TAG, "Successfully loaded puzzle by ID: " + puzzleId);
    }

    public void puzzleIdLinkClicked() {
        PuzzleGame currentPuzzle = puzzleManager.getCurrentPuzzle();
        if (isNull(currentPuzzle)) {
            Log.w(TAG, "No current puzzle available for sharing");
            return;
        }
        if (shareText(LICHESS_TRAINING_URL + currentPuzzle.getPuzzleId(), null)) {
            Log.d(TAG, "Shared puzzle link: " + currentPuzzle.getPuzzleId());
        }
    }

    public void shareFenClicked() {
        PuzzleGame currentPuzzle = puzzleManager.getCurrentPuzzle();
        if (isNull(currentPuzzle)) {
            Log.w(TAG, "No current puzzle available for sharing FEN");
            return;
        }
        String fen = currentPuzzle.fen();
        String chooserTitle = chessboardView.getContext().getString(R.string.share_fen_chooser_title);
        if (shareText(fen, chooserTitle)) {
            Log.d(TAG, "Shared puzzle FEN: " + fen);
        }
    }

    /**
     * Fires an ACTION_SEND chooser for the given text. Returns {@code true} if the
     * chooser launched, {@code false} if no app could handle it.
     */
    private boolean shareText(String text, String chooserTitle) {
        Intent sendIntent = new Intent();
        sendIntent.setAction(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_TEXT, text);
        sendIntent.setType("text/plain");

        Intent shareIntent = Intent.createChooser(sendIntent, chooserTitle);
        try {
            chessboardView.getContext().startActivity(shareIntent);
            return true;
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "No app available to handle share intent", e);
            return false;
        }
    }

    public void puzzleHintClicked() {
        chessboardView.puzzleHintClicked();
    }

    public void setAutoplay(boolean isChecked) {
        this.autoplay = isChecked;
        settingsManager.setAutoplayEnabled(isChecked);
    }

    public boolean getAutoplay() {
        return this.autoplay;
    }

    @Override
    public void onPuzzleSolved(PuzzleGame puzzle) {
        if (databaseAccessor.wasNotSolved(puzzle.getPuzzleId())) {
            databaseAccessor.setSolved(puzzle.getPuzzleId());
            updatePlayerRating(puzzle.rating(), 1.0);
            puzzle.setSolved(true);
            puzzleTextViews.setPuzzleSolved(true);
        }
    }

    @Override
    public void onPuzzleNotSolved(PuzzleGame puzzle) {
        if (databaseAccessor.wasNotSolved(puzzle.getPuzzleId())) {
            updatePlayerRating(puzzle.rating(), 0.0);
        }
    }

    @Override
    public void onAfterPuzzleFinished(PuzzleGame puzzle) {
        if (this.autoplay) {
            loadNextPuzzle();
        }
    }

    /**
     * Cleans up resources and cancels any running operations.
     * Should be called when the controller is no longer needed.
     */
    public void cleanup() {
        puzzleTextViews.cleanup();
        databaseAccessor.close();
        // Release sound player resources
        SoundPlayer.getInstance().release();
        Log.d(TAG, "ChessboardController cleanup completed");
    }
}
