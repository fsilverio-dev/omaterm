package com.termux.app.fragments.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ProgressBar;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.termux.R;

/** Shows a progress bar below the summary. It is only named in XML, so it must be kept. */
@Keep
public class ProgressPreference extends Preference {

    private static final int INDETERMINATE = -1;

    private int mPercent = INDETERMINATE;

    public ProgressPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.preference_progress);
    }

    void setPercent(int percent) {
        if (percent == mPercent) return;
        mPercent = percent;
        notifyChanged();
    }

    void setIndeterminate() {
        setPercent(INDETERMINATE);
    }

    int getPercent() {
        return mPercent;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        ProgressBar progressBar = (ProgressBar) holder.findViewById(R.id.preference_progress_bar);
        progressBar.setIndeterminate(mPercent == INDETERMINATE);
        if (mPercent != INDETERMINATE) progressBar.setProgress(mPercent);
    }

}
