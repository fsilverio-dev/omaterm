package com.termux.app.chatgpt;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowToast;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class AssistantLauncherTest {
    /** Records the started activities, or fails like Android does if none is found. */
    public static class TestActivity extends AppCompatActivity {
        final List<Intent> mStarted = new ArrayList<>();
        boolean mFails;

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            setTheme(R.style.Theme_TermuxActivity_DayNight_NoActionBar);
            super.onCreate(savedInstanceState);
        }

        @Override
        public void startActivity(Intent intent) {
            if (mFails) throw new ActivityNotFoundException();
            mStarted.add(intent);
        }

    }

    @Test
    public void opensExternalBrowserWhenEmbeddedHostIsUnavailable() {
        TestActivity activity = Robolectric.buildActivity(TestActivity.class).setup().get();
        AssistantLauncher.open(activity, AssistantProvider.CLAUDE);
        Intent intent = activity.mStarted.get(0);
        Assert.assertEquals(AssistantProvider.CLAUDE.home, intent.getDataString());
        Assert.assertEquals(Intent.ACTION_VIEW, intent.getSelector().getAction());
        Assert.assertTrue(intent.getSelector().hasCategory(Intent.CATEGORY_BROWSABLE));
        Assert.assertTrue((intent.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
        Assert.assertNull(intent.getExtras());
    }

    @Test
    public void missingExternalBrowserShowsFeedback() {
        TestActivity activity = Robolectric.buildActivity(TestActivity.class).setup().get();
        activity.mFails = true;
        AssistantLauncher.open(activity, AssistantProvider.GEMINI);
        Assert.assertEquals(activity.getString(R.string.error_chatgpt_no_browser), ShadowToast.getTextOfLatestToast());
    }
}
