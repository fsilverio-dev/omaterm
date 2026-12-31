package com.termux.app.fragments.settings;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.termux.R;
import com.termux.app.theme.OmaTermTheme;
import com.termux.app.theme.ThemePreview;

/** A card that shows a theme, and whether it is the current one. */
class ThemePreference extends Preference {

    private final OmaTermTheme mTheme;
    private final boolean mIsCurrent;

    ThemePreference(@NonNull Context context, @NonNull OmaTermTheme theme, boolean isCurrent) {
        super(context);
        mTheme = theme;
        mIsCurrent = isCurrent;

        setKey("theme_" + theme.getId());
        setPersistent(false);
        setLayoutResource(R.layout.preference_theme);
        setTitle(theme.getTitle());
        // The card has a radio button in place of an icon.
        setIconSpaceReserved(true);
    }

    @NonNull
    OmaTermTheme getTheme() {
        return mTheme;
    }

    boolean isCurrent() {
        return mIsCurrent;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);

        // The content is hidden from accessibility services, since the row describes all of it.
        holder.itemView.setContentDescription(getContext().getString(
            mIsCurrent ? R.string.theme_card_description_current : R.string.theme_card_description, getTitle()));

        holder.findViewById(R.id.theme_card).setBackgroundResource(
            mIsCurrent ? R.drawable.theme_card_background_current : R.drawable.theme_card_background);
        ((RadioButton) holder.findViewById(R.id.theme_radio)).setChecked(mIsCurrent);
        holder.findViewById(R.id.theme_current).setVisibility(mIsCurrent ? View.VISIBLE : View.GONE);
        ThemePreview.show((ViewGroup) holder.findViewById(R.id.theme_preview), mTheme);
    }

}
