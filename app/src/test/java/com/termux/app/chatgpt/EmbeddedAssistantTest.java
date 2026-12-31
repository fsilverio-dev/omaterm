package com.termux.app.chatgpt;

import android.net.Uri;
import android.view.View;
import android.widget.FrameLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class EmbeddedAssistantTest {

    private AppCompatActivity mActivity;
    private FrameLayout mContainer;
    private View mTerminal;
    private EmbeddedAssistant mAssistant;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(ChatGptLauncherTest.TestActivity.class).setup().get();
        mContainer = new FrameLayout(mActivity);
        mContainer.setVisibility(View.GONE);
        mTerminal = new View(mActivity);
        mAssistant = new EmbeddedAssistant(mActivity, mContainer, mTerminal);
    }

    @Test
    public void testDisabledByDefault() {
        Assert.assertFalse(EmbeddedAssistant.isEnabled(mActivity));
    }

    @Test
    public void testShowAndReturnToTerminal() {
        Assert.assertFalse(mAssistant.showLoaded());
        Assert.assertTrue(mAssistant.open(ChatGptUrl.HOME, null, null));
        Assert.assertTrue(mAssistant.isShown());
        Assert.assertEquals(View.INVISIBLE, mTerminal.getVisibility());

        mContainer.findViewById(R.id.assistant_terminal).performClick();
        Assert.assertFalse(mAssistant.isShown());
        Assert.assertEquals(View.VISIBLE, mTerminal.getVisibility());
        Assert.assertFalse("Back is left to the terminal", mAssistant.onBackPressed());
        Assert.assertTrue("The page is kept", mAssistant.showLoaded());
    }

    @Test
    public void testInAppUrls() {
        for (String url : new String[]{"https://chatgpt.com/c/abc", "https://auth.openai.com/log-in"})
            Assert.assertTrue(url, EmbeddedAssistant.isInAppUrl(Uri.parse(url)));
        for (String url : new String[]{"http://chatgpt.com/", "https://chatgpt.com.example.org/",
            "https://notopenai.com/", "https://accounts.google.com/", "https://user@chatgpt.com/", "intent://x"})
            Assert.assertFalse(url, EmbeddedAssistant.isInAppUrl(Uri.parse(url)));
    }

}
