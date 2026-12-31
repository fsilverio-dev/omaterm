package com.termux.app.fragments.settings;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.preference.CheckBoxPreference;
import androidx.preference.PreferenceViewHolder;

import com.termux.R;
import com.termux.app.terminal.NavigationAction;

/** An action of the shortcut bar or More menu. A tap shows or hides it, and the buttons move it up or down. */
class NavigationPreference extends CheckBoxPreference {

    interface MoveListener {
        void onMove(boolean up);
    }

    private final boolean mCanMoveUp;
    private final boolean mCanMoveDown;
    private final MoveListener mMoveListener;

    NavigationPreference(@NonNull Context context, @NonNull NavigationAction action, boolean canMoveUp,
                         boolean canMoveDown, @NonNull MoveListener moveListener) {
        super(context);
        mCanMoveUp = canMoveUp;
        mCanMoveDown = canMoveDown;
        mMoveListener = moveListener;

        setPersistent(false);
        setTitle(action.getTitle());
        // The buttons leave little space on narrow screens.
        setSingleLineTitle(false);
        setIcon(action.getIcon());
        setWidgetLayoutResource(R.layout.preference_widget_navigation);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);

        // An action that cannot be shown or hidden can still be moved, so only the check box is disabled.
        holder.findViewById(android.R.id.checkbox).setEnabled(isSelectable());
        bindButton(holder.findViewById(R.id.navigation_move_up), true, mCanMoveUp, R.string.navigation_move_up);
        bindButton(holder.findViewById(R.id.navigation_move_down), false, mCanMoveDown, R.string.navigation_move_down);
    }

    private void bindButton(@NonNull View button, boolean up, boolean isEnabled, @StringRes int description) {
        button.setEnabled(isEnabled);
        button.setAlpha(isEnabled ? 1f : 0.3f);
        button.setContentDescription(getContext().getString(description, getTitle()));
        button.setOnClickListener(v -> mMoveListener.onMove(up));
    }

}
