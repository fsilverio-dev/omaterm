package com.termux.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.os.Bundle;

import com.termux.shared.models.ReportInfo;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.termux.plugins.TermuxPluginUtils;
import com.termux.shared.shell.command.ExecutionCommand.Runner;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;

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

    @Test
    public void pluginErrorNotificationAndAttachedReportOmitSensitivePayloads() {
        Context application = RuntimeEnvironment.getApplication();
        Context context = new ContextWrapper(application) {
            @Override
            public Context createPackageContext(String packageName, int flags) throws PackageManager.NameNotFoundException {
                // Use the same notification service when Termux looks up its own package.
                if (application.getPackageName().equals(packageName)) return application;
                return super.createPackageContext(packageName, flags);
            }
        };
        ExecutionCommand command = new ExecutionCommand();
        command.runner = Runner.APP_SHELL.getName();
        command.arguments = new String[]{"argument-marker"};
        command.stdin = "stdin-marker";
        command.executable = "/path-marker";
        command.resultData.stderr.append("echoed stdin-marker");
        command.resultData.exitCode = 2;
        Assert.assertTrue(command.setStateFailed(17, "Failed with argument-marker and stdin-marker"));
        Assert.assertTrue(command.isStateFailed());
        TermuxPluginUtils.processPluginExecutionCommandError(context, "Test", command, true);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        Assert.assertEquals(1, Shadows.shadowOf(manager).getAllNotifications().size());
        Notification notification = Shadows.shadowOf(manager).getAllNotifications().get(0);
        Intent reportIntent = Shadows.shadowOf(notification.contentIntent).getSavedIntent();
        Bundle extras = reportIntent.getExtras();
        Assert.assertNotNull(extras);
        ReportInfo report = null;
        for (String key : extras.keySet()) {
            if (extras.get(key) instanceof ReportInfo) report = (ReportInfo) extras.get(key);
        }
        Assert.assertNotNull(report);
        String text = report.reportString;
        Assert.assertTrue(text.contains("runner=app-shell, argument count=1"));
        Assert.assertTrue(text.contains("Exit code: 2"));
        Assert.assertTrue(text.contains("Error code: 17"));
        for (String marker : new String[]{"argument-marker", "stdin-marker", "path-marker"}) {
            Assert.assertFalse(text.contains(marker));
            Assert.assertFalse(notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains(marker));
        }
        ShadowLooper.idleMainLooper();
        Assert.assertEquals("Plugin execution error (17)", ShadowToast.getTextOfLatestToast());
        Assert.assertEquals("echoed stdin-marker", command.resultData.stderr.toString());
        Assert.assertEquals("stdin-marker", command.stdin);
        Assert.assertEquals("argument-marker", command.arguments[0]);
    }
}
