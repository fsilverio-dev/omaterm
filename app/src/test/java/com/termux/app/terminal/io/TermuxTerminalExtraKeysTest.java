package com.termux.app.terminal.io;

import com.termux.shared.termux.extrakeys.ExtraKeyButton;
import com.termux.shared.termux.extrakeys.ExtraKeysInfo;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.termux.settings.properties.TermuxPropertyConstants;

import org.json.JSONException;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class TermuxTerminalExtraKeysTest {

    private ExtraKeysInfo create(String extraKeys, boolean useDefaultIfEmpty) throws JSONException {
        return TermuxTerminalExtraKeys.createExtraKeysInfo(extraKeys,
            TermuxPropertyConstants.DEFAULT_IVALUE_EXTRA_KEYS_STYLE, useDefaultIfEmpty);
    }

    @Test
    public void testEmptyLayoutIsKeptUnlessDefaultIsRequested() throws JSONException {
        for (String empty : new String[]{"[]", "[[]]", "[[], []]"}) {
            Assert.assertFalse(empty, TermuxTerminalExtraKeys.hasKeys(create(empty, false)));

            ExtraKeyButton[][] keys = create(empty, true).getMatrix();
            Assert.assertEquals(empty, 2, keys.length);
            Assert.assertEquals(empty, "ESC", keys[0][0].getKey());
        }
        Assert.assertFalse(TermuxTerminalExtraKeys.hasKeys(null));
    }

    @Test
    public void testCustomLayoutIsNeverReplaced() throws JSONException {
        for (boolean useDefaultIfEmpty : new boolean[]{false, true}) {
            ExtraKeysInfo info = create("[['F1', 'F2']]", useDefaultIfEmpty);
            Assert.assertTrue(TermuxTerminalExtraKeys.hasKeys(info));
            Assert.assertEquals(1, info.getMatrix().length);
            Assert.assertEquals(2, info.getMatrix()[0].length);
            Assert.assertEquals("F1", info.getMatrix()[0][0].getKey());
        }
    }

    @Test
    public void testDefaultKeysAreOptIn() {
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(RuntimeEnvironment.getApplication());
        Assert.assertNotNull(preferences);
        Assert.assertFalse(preferences.shouldUseDefaultExtraKeysIfEmpty());

        preferences.setUseDefaultExtraKeysIfEmpty(true);
        Assert.assertTrue(preferences.shouldUseDefaultExtraKeysIfEmpty());
    }

}
