package com.termux.app.theme;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RawRes;
import androidx.annotation.StringRes;
import androidx.annotation.StyleRes;

import com.termux.R;

/**
 * The selectable themes, in the order in which they are shown. This is the only place that lists them.
 * Check docs/themes.md for the source of their colors.
 */
public enum OmaTermTheme {

    /** The default. The manifest themes are already based on it, so it needs no overlay. */
    EVERFOREST("everforest", R.string.theme_everforest, 0, R.raw.everforest_colors),
    SOLITUDE("solitude", R.string.theme_solitude, R.style.ThemeOverlay_OmaTerm_Solitude, R.raw.solitude_colors),
    ETHEREAL("ethereal", R.string.theme_ethereal, R.style.ThemeOverlay_OmaTerm_Ethereal, R.raw.ethereal_colors),
    TOKYO_NIGHT("tokyo-night", R.string.theme_tokyo_night, R.style.ThemeOverlay_OmaTerm_TokyoNight, R.raw.tokyo_night_colors);

    public static final OmaTermTheme DEFAULT = EVERFOREST;

    private final String mId;
    private final int mTitle;
    private final int mOverlay;
    private final int mTerminalColors;

    OmaTermTheme(String id, @StringRes int title, @StyleRes int overlay, @RawRes int terminalColors) {
        mId = id;
        mTitle = title;
        mOverlay = overlay;
        mTerminalColors = terminalColors;
    }

    /** The name of the theme in Omarchy. It is stored in the preferences, so it must not change. */
    @NonNull
    public String getId() {
        return mId;
    }

    @StringRes
    public int getTitle() {
        return mTitle;
    }

    /** The style that sets the {@code omaterm*} attributes, or {@code 0} for {@link #DEFAULT}. */
    @StyleRes
    public int getOverlay() {
        return mOverlay;
    }

    /** The terminal colors, in the format of {@code colors.properties}. */
    @RawRes
    public int getTerminalColors() {
        return mTerminalColors;
    }

    /** Get the theme for {@code id}, or {@link #DEFAULT} if it is not known. */
    @NonNull
    public static OmaTermTheme of(@Nullable String id) {
        for (OmaTermTheme theme : values())
            if (theme.mId.equals(id)) return theme;
        return DEFAULT;
    }

}
