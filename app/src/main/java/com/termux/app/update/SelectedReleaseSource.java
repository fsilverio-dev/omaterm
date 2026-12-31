package com.termux.app.update;

import androidx.annotation.NonNull;

import com.termux.app.update.UpdateException.Reason;

/** Uses the source that is selected in the settings when a check starts, and never another one if it fails. */
final class SelectedReleaseSource implements ReleaseSource {

    private final UpdateSettings mSettings;
    private final HttpClient mClient;

    SelectedReleaseSource(@NonNull UpdateSettings settings, @NonNull HttpClient client) {
        mSettings = settings;
        mClient = client;
    }

    @NonNull
    @Override
    public CheckResult findUpdate(@NonNull InstalledApp app, @NonNull HttpRequests.Operation operation) throws UpdateException {
        if (mSettings.getSource() == UpdateSettings.Source.GITHUB)
            return new GitHubReleases(mClient).findUpdate(app, operation);

        HttpsUrl server = mSettings.getPrivateServer();
        if (server == null) throw new UpdateException(Reason.NOT_CONFIGURED, "The private server is not set");
        return new PrivateReleases(mClient, server).findUpdate(app, operation);
    }

}
