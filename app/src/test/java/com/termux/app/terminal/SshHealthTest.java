package com.termux.app.terminal;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Runs scripts in place of ssh, with the shell of the build host. */
@RunWith(RobolectricTestRunner.class)
public class SshHealthTest {

    @Rule
    public final TemporaryFolder mBin = new TemporaryFolder();

    private File mSsh;

    @Before
    public void setUp() {
        mSsh = new File(mBin.getRoot(), "ssh");
    }

    private SshHealth.Result check(String script, long timeoutMillis) throws Exception {
        Files.write(mSsh.toPath(), ("#!/bin/sh\n" + script + "\n").getBytes(StandardCharsets.UTF_8));
        Assert.assertTrue(mSsh.setExecutable(true));
        return SshHealth.check(mSsh, System.getenv(), timeoutMillis);
    }

    @Test
    public void testMissing() {
        Assert.assertEquals(SshHealth.Status.MISSING, SshHealth.check(mSsh, System.getenv(), 1000).status);
    }

    @Test
    public void testNotExecutable() throws Exception {
        Assert.assertTrue(mSsh.createNewFile());
        Assert.assertEquals(SshHealth.Status.BROKEN, SshHealth.check(mSsh, System.getenv(), 1000).status);
    }

    @Test
    public void testHealthy() throws Exception {
        // ssh -V writes to standard error.
        SshHealth.Result result = check("[ \"$1\" = -V ] && echo OpenSSH_test >&2", SshHealth.TIMEOUT_MILLIS);
        Assert.assertEquals(SshHealth.Status.HEALTHY, result.status);
        Assert.assertEquals("OpenSSH_test", result.diagnostics);
    }

    @Test
    public void testLinkerError() throws Exception {
        SshHealth.Result result = check("echo 'CANNOT LINK EXECUTABLE \"ssh\": library \"libcrypto.so.4\" not found' >&2"
            + "\nexit 1", SshHealth.TIMEOUT_MILLIS);
        Assert.assertEquals(SshHealth.Status.BROKEN, result.status);
        Assert.assertTrue(result.diagnostics, result.diagnostics.contains("libcrypto.so.4"));
        Assert.assertTrue(result.isOpenSslMismatch());
    }

    @Test
    public void testOtherFailure() throws Exception {
        SshHealth.Result result = check("exit 3", SshHealth.TIMEOUT_MILLIS);
        Assert.assertEquals(SshHealth.Status.BROKEN, result.status);
        Assert.assertFalse(result.isOpenSslMismatch());
    }

    @Test
    public void testTimeout() throws Exception {
        // exec, so that no child keeps the output open.
        Assert.assertEquals(SshHealth.Status.INCONCLUSIVE, check("exec sleep 30", 200).status);
    }

    @Test
    public void testKilled() {
        Assert.assertEquals(SshHealth.Status.INCONCLUSIVE, SshHealth.classify(137, "").status);
    }

}
