# Versioning

An OmaTerm APK has two versions. Both are set in `app/build.gradle`.

| Version | Value | Set by | Purpose |
| --- | --- | --- | --- |
| OmaTerm release | `0.3.0` (tag `v0.3.0`, not created yet) | `omatermReleaseVersion` | Shown at the top of **Settings → About OmaTerm**, and used for release notes and tags |
| Termux compatibility | `0.118.0`, code `118` | `versionName`, `versionCode` | The upstream version that packages and plugins see |

## Why the Android version stays at 0.118.0

The app exports its Android `versionName` to every shell as `TERMUX_VERSION` and `TERMUX_APP__VERSION_NAME`, and its
`versionCode` as `TERMUX_APP__VERSION_CODE`. Scripts, packages and plugins can compare these with upstream releases, so
`0.3.0` would look like a very old Termux. A lower `versionCode` would also be an Android downgrade.

As a result, Android's own **App info** screen shows `0.118.0` and not the OmaTerm version. CI builds append the commit
hash, like `0.118.0+abc1234`. APK file names also keep the upstream `termux-app_` format, which the workflows depend on.

## Changing the versions

- **New OmaTerm release:** change `omatermReleaseVersion` and the expected value in `OmaTermBrandingTest`.
- **Upstream merge:** take `versionName` and `versionCode` from upstream, and update the same test.
- **Before OMA-010:** two OmaTerm releases based on the same upstream version have the same `versionCode`, so Android
  cannot tell which is newer. Update management needs a solution for this.

The [welcome message](welcome-message.md) shows the OmaTerm version from when it was created, and is not changed by updates.
The header after `clear` is updated, unless its file was changed.

The `TERMUX_APP_VERSION_NAME` environment variable still overrides `versionName`, and not the OmaTerm version.

## Release strategy

v0.1.0, v0.2.0 and v0.3.0 are **source-only development pre-releases**: a tag and release notes, without APKs. No workflow
publishes a release. Signed APK releases are planned for OMA-010A, the next milestone.

- **v0.1.0** (OMA-002) has been published. Its tag must not be moved.
- **v0.2.0** (OMA-003) has been tagged. Its tag must not be moved.
- **v0.3.0** (OMA-008A) is implemented and accepted by the owner, but has not been tagged or published. Its pull request and
  GitHub CI are pending.

Two inherited workflows that run when a release is published were removed. They must not exist in a tagged commit, so do
not restore them when merging from upstream:

- `attach_debug_apks_to_release.yml` attaches debug APKs signed with the public test key, and deletes the release and its tag
  if the build fails.
- `trigger_library_builds_on_jitpack.yml` requests builds of the upstream `com.termux` libraries, which OmaTerm does not
  publish.

The build, unit test and Gradle wrapper workflows run for pushes and pull requests to `main` and `master`. All four checks of
the OMA-002 pull request, [#4](https://github.com/fsilverio-dev/omaterm/pull/4), passed before it was merged.

### Public test key

Debug builds, including the artifacts of the **Build** workflow, are signed with `app/testkey_untrusted.jks`. Upstream
publishes this key and its password in the repository, so:

- The signature does not show who built an APK. Anyone can sign another APK with the same key, and Android would accept it
  as an update.
- Such an APK cannot update a Termux or OmaTerm installation signed with another key, or be updated to a build with one.
  Changing the key later means uninstalling the app, which deletes `$HOME` and `$PREFIX`.
- Plugins must be signed with the same key as the app.

Use these builds only for development and testing, and do not distribute them. Release builds have no signing configuration.

### Before distributing an APK

- Create and protect an independent signing key, and complete the distribution review in OMA-010.
- Validate the software keyboard on a physical device.
- Validate the welcome message on a fresh installation.
- Close the other open items in the [validation record](../ROADMAP.md#validation-record).
