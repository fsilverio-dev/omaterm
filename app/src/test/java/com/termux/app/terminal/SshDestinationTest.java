package com.termux.app.terminal;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;

public class SshDestinationTest {

    private void assertArguments(String input, String... expected) {
        SshDestination destination = SshDestination.parse(input);
        Assert.assertNotNull(input, destination);
        Assert.assertArrayEquals(input, expected, destination.toArguments());
    }

    @Test
    public void testValidDestinations() {
        assertArguments("omarchy", "--", "omarchy");
        assertArguments("  me@omarchy.local  ", "--", "me@omarchy.local");
        assertArguments("me@192.168.1.5:2222", "-p", "2222", "--", "me@192.168.1.5");
        assertArguments("[::1]", "--", "::1");
        assertArguments("me@[fe80::1%wlan0]:22", "-p", "22", "--", "me@fe80::1%wlan0");
    }

    @Test
    public void testToStringCanBeParsedAgain() {
        for (String input : new String[]{"omarchy", "me@192.168.1.5:2222", "[::1]", "me@[fe80::1%wlan0]:22"}) {
            SshDestination destination = SshDestination.parse(input);
            Assert.assertNotNull(input, destination);
            Assert.assertEquals(input, destination.toString());
        }
    }

    @Test
    public void testParts() {
        SshDestination full = SshDestination.parse("me@[::1]:2222");
        Assert.assertNotNull(full);
        Assert.assertEquals("me", full.getUser());
        Assert.assertEquals("::1", full.getHost());
        Assert.assertEquals(Integer.valueOf(2222), full.getPort());

        SshDestination hostOnly = SshDestination.parse("omarchy");
        Assert.assertNotNull(hostOnly);
        Assert.assertNull(hostOnly.getUser());
        Assert.assertNull(hostOnly.getPort());
    }

    @Test
    public void testInvalidDestinations() {
        String[] inputs = {
            null, "", " ", "@host", "me@", "me@@host", "host:", "host:0", "host:65536", "host:22x", "fe80::1", "[host]",
            // Options.
            "-oProxyCommand=id", "-p", "me@-oProxyCommand=id", "-l@host",
            // Shell syntax.
            "host;id", "host && id", "host|id", "$(id)", "`id`@host", "host\nid", "a b", "me'@host", "host>f", "me$HOME@host"
        };
        for (String input : inputs)
            Assert.assertNull(input, SshDestination.parse(input));
    }

    @Test
    public void testReadConfigHosts() throws IOException {
        String config = "# Host commented\n" +
            "Host omarchy windows # note\n" +
            "    HostName 192.168.1.5\n" +
            "  host=laptop\n" +
            "Host \"quoted\"\n" +
            "Host * !secret *.example.com web?\n" +
            "Host -oProxyCommand=id $(id)\n" +
            "Host omarchy\n" +
            "Match host matched\n";

        Assert.assertEquals(Arrays.asList("omarchy", "windows", "laptop", "quoted"),
            SshDestination.readConfigHosts(new StringReader(config)));
    }

}
