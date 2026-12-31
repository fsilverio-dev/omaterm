package com.termux.app.theme;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.terminal.TerminalPalette;
import com.termux.terminal.TextStyle;

/** A sample of the terminal in a theme, with swatches of its 16 ANSI colors. */
public final class ThemePreview {

    private static final int GREEN = 2;
    private static final int YELLOW = 3;
    private static final int BLUE = 4;
    private static final int MAGENTA = 5;
    private static final int CYAN = 6;
    private static final int RED = 1;

    private ThemePreview() {}

    /** Replace the content of {@code container} with a preview of {@code theme}. */
    public static void show(@NonNull ViewGroup container, @NonNull OmaTermTheme theme) {
        Context context = ThemeManager.createThemedContext(container.getContext(), theme);
        int[] colors = TerminalPalette.getThemeColors(context, theme);

        container.removeAllViews();
        View view = LayoutInflater.from(context).inflate(R.layout.view_theme_preview, container, false);

        TextView terminal = view.findViewById(R.id.theme_preview_terminal);
        terminal.setBackgroundColor(colors[TextStyle.COLOR_INDEX_BACKGROUND]);
        terminal.setTextColor(colors[TextStyle.COLOR_INDEX_FOREGROUND]);
        terminal.setText(createSample(colors));

        addSwatches(view, R.id.theme_preview_colors, colors, 0);
        addSwatches(view, R.id.theme_preview_bright_colors, colors, 8);

        container.addView(view);
    }

    @NonNull
    private static CharSequence createSample(@NonNull int[] colors) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        append(text, "~/omaterm", colors[BLUE]);
        append(text, " main", colors[MAGENTA]);
        append(text, " $ ", colors[GREEN]);
        text.append("git status -s\n");
        append(text, "A  ", colors[GREEN]);
        text.append("themes  ");
        append(text, "M  ", colors[YELLOW]);
        text.append("README\n");
        append(text, "error", colors[RED]);
        text.append(": sample  ");
        append(text, "note", colors[CYAN]);
        text.append(": sample");
        return text;
    }

    private static void append(@NonNull SpannableStringBuilder text, @NonNull String part, int color) {
        text.append(part, new ForegroundColorSpan(color), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void addSwatches(@NonNull View view, @IdRes int rowId, @NonNull int[] colors, int firstColor) {
        LinearLayout row = view.findViewById(rowId);
        for (int i = 0; i < 8; i++) {
            View swatch = new View(row.getContext());
            swatch.setBackgroundColor(colors[firstColor + i]);
            row.addView(swatch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
    }

}
