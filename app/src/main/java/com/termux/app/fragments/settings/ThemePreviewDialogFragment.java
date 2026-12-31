package com.termux.app.fragments.settings;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.widget.FrameLayout;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.termux.R;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemeManager;
import com.termux.app.theme.ThemePreview;

/** Previews a theme in a dialog that uses it, and applies it if the user confirms. Nothing changes before that. */
@Keep
public class ThemePreviewDialogFragment extends DialogFragment {

    static final String TAG = "theme_preview";
    private static final String ARG_THEME = "theme";

    @NonNull
    static ThemePreviewDialogFragment newInstance(@NonNull OmaTermTheme theme) {
        Bundle arguments = new Bundle();
        arguments.putString(ARG_THEME, theme.getId());
        ThemePreviewDialogFragment fragment = new ThemePreviewDialogFragment();
        fragment.setArguments(arguments);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        OmaTermTheme theme = OmaTermTheme.of(requireArguments().getString(ARG_THEME));
        boolean isCurrent = theme == ThemeManager.getSelectedTheme(requireContext());

        AlertDialog.Builder builder = new AlertDialog.Builder(
            ThemeManager.createThemedContext(requireContext(), theme));
        Context context = builder.getContext();

        FrameLayout preview = new FrameLayout(context);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        preview.setPadding(padding, padding / 2, padding, 0);
        ThemePreview.show(preview, theme);

        builder.setTitle(getString(R.string.theme_preview_title, getString(theme.getTitle())))
            .setMessage(isCurrent ? R.string.msg_theme_preview_current : R.string.msg_theme_preview)
            .setView(preview)
            .setNegativeButton(android.R.string.cancel, null);
        if (!isCurrent)
            builder.setPositiveButton(R.string.action_theme_apply, (dialog, which) -> apply(theme));
        return builder.create();
    }

    private void apply(@NonNull OmaTermTheme theme) {
        Context context = requireContext();
        // The activity is about to be recreated, and must not restore the dialog.
        dismissAllowingStateLoss();
        ThemeManager.selectTheme(context, theme);
    }

}
