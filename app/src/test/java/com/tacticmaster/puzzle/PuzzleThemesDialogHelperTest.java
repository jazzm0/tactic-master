package com.tacticmaster.puzzle;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.tacticmaster.db.DatabaseAccessor;

import org.junit.jupiter.api.Test;

import java.util.Set;

class PuzzleThemesDialogHelperTest {

    @Test
    void testThemeGroupsAreLoadedFromDatabaseOnlyOnce() {
        // Regression: prepareDialogContent() runs on every puzzle render, and each call
        // used to rescan all distinct themes in the database on the main thread.
        DatabaseAccessor databaseAccessor = mock(DatabaseAccessor.class);
        when(databaseAccessor.getPuzzleThemes()).thenReturn(Set.of("fork", "pin", "mateIn2"));

        Context context = mock(Context.class);
        when(context.getString(org.mockito.ArgumentMatchers.anyInt())).thenReturn("label");

        var helper = new PuzzleThemesDialogHelper(databaseAccessor, mock(PuzzleThemesDialogHelper.PuzzleThemesListener.class));
        MaterialButton filterButton = mock(MaterialButton.class);
        MaterialAutoCompleteTextView filterDropdown = mock(MaterialAutoCompleteTextView.class);

        helper.prepareDialogContent(context, filterButton, filterDropdown, () -> {
        });
        helper.prepareDialogContent(context, filterButton, filterDropdown, () -> {
        });
        helper.prepareDialogContent(context, filterButton, filterDropdown, () -> {
        });

        verify(databaseAccessor, times(1)).getPuzzleThemes();
    }
}
