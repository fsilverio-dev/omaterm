# Versioning

An OmaTerm APK has three versions. All are set in `app/build.gradle`.

| Version | Value | Set by | Purpose |
| --- | --- | --- | --- |
| OmaTerm release | `0.5.0` (tag `v0.5.0`, not created yet) | `omatermReleaseVersion` | Shown at the top of **Settings → About OmaTerm**, and used for release notes and tags |
| Android version code | `100002` | `omatermVersionCode` | Android and the updater use it to tell which release is newer |
| Termux compatibility | `0.118.0` | `versionName` | The upstream version that packages and plugins see |

## Why the Android version name stays at 0.118.0

The app exports its Android `versionName` to every shell as `TERMUX_VERSION` and `TERMUX_APP__VERSION_NAME`. Scripts, packages
and plugins can compare these with upstream releases, so `0.5.0` would look like a very old Termux.

As a result, Android's own **App info** screen shows `0.118.0` and not the OmaTerm version. CI builds append the commit
hash, like `0.118.0+abc1234`. Gradle also keeps the upstream `termux-app_` format for APK file names, which the workflows
depend on. Published APKs are renamed, see [releasing.md](releasing.md#installation-and-migration-risks).

## Android version code

Up to v0.3.0, the `versionCode` was the upstream `118`, so Android could not tell OmaTerm releases apart. Since v0.4.0 it
counts OmaTerm releases, starting at `100001`. v0.5.0 has `100002`:

- Increase it for **every** release, also for a pre-release or a fix. Never lower or reuse it.
- It is not calculated from the OmaTerm or Termux version, and is the same for all ABIs and both bootstrap variants.
- The build rejects values below `100001`, and the release workflow rejects one that is not higher than that of all
  [published releases](releasing.md#what-is-checked).

### Impact on `TERMUX_APP__VERSION_CODE`

The app exports the `versionCode` to every shell as `TERMUX_APP__VERSION_CODE`, which therefore changed from `118` to
`100001` in v0.4.0, and is `100002` in v0.5.0.
**It is no longer an upstream version code**, and OmaTerm does not translate it:

- A check for a minimum upstream version code always succeeds, even if that Termux version has features that OmaTerm lacks.
- A check for an exact or maximum upstream version code fails.
- Use `TERMUX_VERSION` or `TERMUX_APP__VERSION_NAME` to check for Termux features instead.

With the new signing key, `TERMUX_APP__APK_RELEASE` is `UNKNOWN`, since upstream only knows its own keys. This is intentional:
OmaTerm must not identify itself as an upstream release.

Older debug builds with code `118` or `100001` are a downgrade from `100002`, which Android rejects. Do not uninstall the app to install
one, since this deletes its data.

## Changing the versions

- **New OmaTerm release:** change `omatermReleaseVersion`, increase `omatermVersionCode`, and update the expected values in
  `OmaTermBrandingTest`.
- **Upstream merge:** take `versionName` from upstream, and update the same test. **Do not take the upstream `versionCode`.**

The [welcome message](welcome-message.md) shows the OmaTerm version from when it was created, and is not changed by updates.
The header after `clear` is updated, unless its file was changed.

The `TERMUX_APP_VERSION_NAME` environment variable still overrides `versionName`, and not the OmaTerm version. Do not set it
for a release: the release checks require the unchanged compatibility version.

## Release strategy

v0.1.0, v0.2.0 and v0.3.0 are **source-only development pre-releases**, without APKs. Their tags must not be moved.

- **v0.1.0** (OMA-002) has been published.
- **v0.2.0** (OMA-003) has been tagged.
- **v0.3.0** (OMA-008A) has been tagged, on the merge of [#7](https://github.com/fsilverio-dev/omaterm/pull/7).
- **v0.4.0** (OMA-010A1 to OMA-010A3) is the first version with signed APKs, for [private distribution](releasing.md#private-distribution)
  only. Its signed APK was built and installed.
- **v0.5.0** (OMA-011A, navigation and terminal usability) is prepared, also for private distribution only. Its signed build and
  the update from v0.4.0 are **pending**, and public distribution is **deferred**. See [releasing.md](releasing.md).

Only the manually started **Signed release** workflow can publish a release on GitHub, after an approval.

Two inherited workflows that run when a release is published were removed. They must not exist in a tagged commit, so do
not restore them when merging from upstream:

- `attach_debug_apks_to_release.yml` attaches debug APKs signed with the public test key, and deletes the release and its tag
  if the build fails.
- `trigger_library_builds_on_jitpack.yml` requests builds of the upstream `com.termux` libraries, which OmaTerm does not
  publish.

The build, unit test, Gradle wrapper and release tooling workflows run for pushes and pull requests to `main` and `master`.

### Public test key

Debug builds, including the artifacts of the **Build** workflow, are signed with `app/testkey_untrusted.jks`. Upstream
publishes this key and its password in the repository, so:

- The signature does not show who built an APK. Anyone can sign another APK with the same key, and Android would accept it
  as an update.
- Such an APK cannot update a Termux or OmaTerm installation signed with another key, or be updated to a build with one.
  Changing the key later means uninstalling the app, which deletes `$HOME` and `$PREFIX`.
- Plugins must be signed with the same key as the app.

Use these builds only for development and testing, and do not distribute them. Release builds never use this key, and fail
without an [independent one](releasing.md#signing-key).

### Before distributing an APK

- Create, back up and pin the independent signing key, and complete the distribution review in OMA-010.
- Test the signed release APK, and not only a debug build: only release builds are reduced with R8.
- Validate the software keyboard on a physical device.
- Validate the welcome message on a fresh installation.
- Close the other open items in the [validation record](../ROADMAP.md#validation-record).
