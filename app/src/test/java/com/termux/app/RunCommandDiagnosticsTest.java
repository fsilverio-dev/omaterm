package com.termux.app;

import android.content.Intent;

import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.shell.command.ExecutionCommand.Runner;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class RunCommandDiagnosticsTest {

    @Test
    public void pluginInputDiagnosticsOmitPayloads() {
        ExecutionCommand command = new ExecutionCommand();
        command.isPluginExecutionCommand = true;
        command.runner = Runner.APP_SHELL.getName();
        command.arguments = new String[]{"argument-marker"};
        command.stdin = "stdin-marker";
        command.executable = "/path-marker";
        command.commandIntent = new Intent().putExtra("extra", "extra-marker");

        String expected = "Plugin command input: runner=app-shell, argument count=1";
        Assert.assertEquals(expected, command.toString());
        Assert.assertEquals(expected, ExecutionCommand.getExecutionInputLogString(command, false, true));
        Assert.assertEquals("argument-marker", command.arguments[0]);
        Assert.assertEquals("stdin-marker", command.stdin);
    }
}
