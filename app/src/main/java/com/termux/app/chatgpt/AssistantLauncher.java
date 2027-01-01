package com.termux.app.chatgpt;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import com.termux.R;
public final class AssistantLauncher {
    private AssistantLauncher() {}

    public static void openPreferred(FragmentActivity activity) {
        EmbeddedAssistant embedded = getEmbedded(activity);
        if (embedded != null && embedded.showLoaded()) return;
        AssistantProvider provider = AssistantSettings.preferred(activity);
        if (provider == null) AssistantPicker.show(activity);
        else open(activity, provider);
    }

    static void open(FragmentActivity activity, AssistantProvider provider) {
        AssistantSettings.select(activity, provider);
        EmbeddedAssistant embedded = getEmbedded(activity);
        if (embedded != null && embedded.open(provider)) return;
        openBrowser(activity, provider);
    }

    static void openBrowser(FragmentActivity activity, AssistantProvider provider) {
        try {
            activity.startActivity(createBrowserIntent(provider.home));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(activity, R.string.error_chatgpt_no_browser, Toast.LENGTH_LONG).show();
        }
    }

    @Nullable
    static EmbeddedAssistant getEmbedded(@NonNull FragmentActivity activity) {
        if (!(activity instanceof EmbeddedAssistant.Host)) return null;
        return ((EmbeddedAssistant.Host) activity).getEmbeddedAssistant();
    }

    /** An intent that only browsers accept, unlike provider links that Android may resolve to native apps. */
    @NonNull
    private static Intent createAnyBrowserIntent() {
        return new Intent(Intent.ACTION_VIEW, Uri.fromParts("http", "", null)).addCategory(Intent.CATEGORY_BROWSABLE);
    }

    /** Create an intent that opens {@code url} in the default browser, even if another app accepts such links. */
    @NonNull
    public static Intent createBrowserIntent(@NonNull String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
        // Android selects the app with this intent, and then sends it the one with the URL.
        intent.setSelector(createAnyBrowserIntent());
        // Without this, the browser would be opened in the task of the terminal.
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

}
