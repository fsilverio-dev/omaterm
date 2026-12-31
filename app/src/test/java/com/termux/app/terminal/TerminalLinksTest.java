package com.termux.app.terminal;

import android.app.Application;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;

import com.termux.shared.termux.settings.properties.TermuxPropertyConstants;
import com.termux.shared.termux.settings.properties.TermuxSharedProperties;
import com.termux.terminal.TerminalSession;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;

/** Checks which links are found at a position of the terminal, how they are opened, and the preference for it. */
@RunWith(RobolectricTestRunner.class)
public class TerminalLinksTest {

    private final Application mContext = RuntimeEnvironment.getApplication();

    private static TerminalSession createSession(String output) throws Exception {
        TerminalSession session = TerminalFixtures.createSession(20, 5, 100);
        TerminalFixtures.append(session, output);
        return session;
    }

    private static String findAt(TerminalSession session, int column, int row) {
        return TerminalLinks.findAt(session.getEmulator(), column, row);
    }

    @Test
    public void testFindsLinkOnlyWhereTapped() throws Exception {
        TerminalSession session = createSession("a http://b.example c\r\nno link");
        Assert.assertEquals("http://b.example", findAt(session, 2, 0));
        Assert.assertEquals("http://b.example", findAt(session, 17, 0));
        Assert.assertNull(findAt(session, 0, 0));
        Assert.assertNull(findAt(session, 1, 0));
        Assert.assertNull(findAt(session, 3, 1));
        Assert.assertNull("Empty row", findAt(session, 3, 4));

        Assert.assertNull("Must not be opened without a tap", Shadows.shadowOf(mContext).getNextStartedActivity());
    }

    @Test
    public void testFindsWrappedLink() throws Exception {
        String url = "https://example.com/a/long/path?q=1#x";
        TerminalSession session = createSession("see " + url + " now");
        for (int[] position : new int[][]{{4, 0}, {19, 0}, {0, 1}, {19, 1}, {0, 2}})
            Assert.assertEquals(url, findAt(session, position[0], position[1]));
        Assert.assertNull(findAt(session, 0, 0));
        Assert.assertNull(findAt(session, 3, 2));

        // Also after it was moved to the scrollback.
        TerminalFixtures.append(session, "\r\n1\r\n2\r\n3\r\n4\r\n5");
        Assert.assertEquals(url, findAt(session, 4, -3));
        Assert.assertEquals(url, findAt(session, 0, -1));
    }

    @Test
    public void testOnlyWebLinks() throws Exception {
        Assert.assertEquals("https://Example.com/A", findAt(createSession("HTTPS://Example.com/A"), 0, 0));

        for (String text : new String[]{"ftp://a.example", "file:///etc/hosts", "ssh://a.example", "intent://a#b",
            "market://details", "javascript:alert(1)", "tel:123", "example.com"})
            Assert.assertNull(text, findAt(createSession(text), 0, 0));
    }

    /** Programs with mouse support get the tap, and must not lose it to the browser. */
    @Test
    public void testNoLinksWhileProgramUsesMouse() throws Exception {
        TerminalSession session = createSession("http://b.example\033[?1000h");
        Assert.assertNull(findAt(session, 0, 0));
        TerminalFixtures.append(session, "\033[?1000l");
        Assert.assertEquals("http://b.example", findAt(session, 0, 0));
    }

    @Test
    public void testOpensInBrowser() {
        Assert.assertTrue(TerminalLinks.open(mContext, "https://example.com/a"));

        Intent intent = Shadows.shadowOf(mContext).getNextStartedActivity();
        Assert.assertNotNull(intent);
        Assert.assertEquals(Intent.ACTION_VIEW, intent.getAction());
        Assert.assertEquals("https://example.com/a", intent.getDataString());
        Assert.assertNotNull("Must not open another app for the site", intent.getSelector());
    }

    @Test
    public void testMissingBrowserIsReported() {
        Context context = new ContextWrapper(mContext) {
            @Override
            public void startActivity(Intent intent) {
                throw new ActivityNotFoundException();
            }
        };
        Assert.assertFalse(TerminalLinks.open(context, "https://example.com/a"));
    }

    private boolean isEnabled(String value) {
        return (boolean) TermuxSharedProperties.getInternalTermuxPropertyValueFromValue(mContext,
            TermuxPropertyConstants.KEY_TERMINAL_ONCLICK_URL_OPEN, value);
    }

    @Test
    public void testPreference() {
        Assert.assertTrue("Not set", isEnabled(null));
        Assert.assertTrue(isEnabled("true"));
        Assert.assertFalse(isEnabled("false"));
        Assert.assertFalse(isEnabled("False"));
    }

}
