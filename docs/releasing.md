# Signed releases

How OmaTerm APKs are signed, checked and published, starting with v0.4.0 (OMA-010A1).

> **Status:** OmaTerm is for personal use for now, and **public APK distribution is deferred**. The release certificate is
> pinned, and the signed v0.4.0 APK was built and installed. The [native updater](#native-updater) (OMA-010A2) and
> [private distribution](#private-distribution) (OMA-010A3) are implemented. v0.5.0 is prepared for private distribution, and its
> automated validation passed. **The signed v0.5.0 build, GitHub CI, the update from v0.4.0 and the final distribution approval are
> pending.**

## Installation and migration risks

- **OmaTerm cannot update Termux, or an OmaTerm debug build.** All use the package `com.termux`, and Android only accepts
  an update signed with the same key. They cannot be installed next to each other either.
- **Do not uninstall an existing app to get past a signature error without a tested backup.** Uninstalling deletes `$HOME`
  and `$PREFIX`, with all packages, SSH keys and files. No OmaTerm tool or workflow uninstalls anything. Prefer a separate
  device or emulator.
- **Termux plugins from other sources do not work with it.** The app and plugins share the user ID `com.termux`, so all must
  be signed with the same key. Android refuses to install a plugin with another key, and refuses OmaTerm while such a plugin
  is installed. There are no plugins signed with the OmaTerm key.
- **Choose the package for your Android version.** Both have the same package name, `versionCode` and minimum SDK, so Android
  does not prevent installing the wrong one, or replacing one with the other. The bootstrap in `$PREFIX` is not replaced by
  an update, so do not switch between them.

| File name contains | Bootstrap variant | For |
| --- | --- | --- |
| `android-7-and-newer` | `apt-android-7` | Android 7 or newer |
| `android-5-and-6` | `apt-android-5` | Android 5 or 6. Upstream has no package updates for these |

Each is available for `arm64-v8a` (most phones), `armeabi-v7a`, `x86_64` and `x86`, and as a larger `universal` APK.

### Verify a download

```bash
sha256sum --check --ignore-missing SHA256SUMS
apksigner verify --print-certs omaterm_0.5.0_android-7-and-newer_arm64-v8a.apk
```

The checksum only shows that the file is intact, since anyone who can replace the APK could replace `SHA256SUMS` too. The
certificate shows who signed it: its SHA-256 digest must be the one in
[`distribution/signing-certificate-sha256.txt`](../distribution/signing-certificate-sha256.txt).

## Signing key

Every release must be signed with the same key. **If it is lost, existing installations can never be updated again. If it
leaks, others can create updates that Android accepts.** The owner creates it once, outside of the repository:

```bash
mkdir -p -m 700 ~/.local/share/omaterm-signing
keytool -genkeypair -storetype PKCS12 -keystore ~/.local/share/omaterm-signing/omaterm-release.p12 \
  -alias omaterm-release -keyalg RSA -keysize 4096 -validity 10950
```

`keytool` asks for the password, so that it is not in the shell history. A PKCS12 key has the same password as its keystore.
The name entered is public in every APK.

**Backup:** before the first release, keep at least two encrypted copies of the keystore on separate offline media, in
different places, and the password in a password manager and not next to them. Test restoring a copy, by reading its
fingerprint. GitHub secrets cannot be read back, and are not a backup.

**Fingerprint:** show it, and copy the `SHA256:` value to `distribution/signing-certificate-sha256.txt` instead of `UNSET`.
Commit it through a reviewed pull request, and compare it with the backup copy. It is public information.

```bash
keytool -list -v -keystore ~/.local/share/omaterm-signing/omaterm-release.p12 -alias omaterm-release
```

### Local signed build

Set all four values, either in the environment or in `local.properties`, which Git ignores. If any variable is set,
`local.properties` is not used.

| Environment variable | `local.properties` |
| --- | --- |
| `OMATERM_RELEASE_STORE_FILE` | `omaterm.release.storeFile` |
| `OMATERM_RELEASE_STORE_PASSWORD` | `omaterm.release.storePassword` |
| `OMATERM_RELEASE_KEY_ALIAS` | `omaterm.release.keyAlias` |
| `OMATERM_RELEASE_KEY_PASSWORD` | `omaterm.release.keyPassword` |

```bash
TERMUX_SPLIT_APKS_FOR_RELEASE_BUILDS=1 TERMUX_PACKAGE_VARIANT=apt-android-7 ./gradlew :app:assembleRelease
python3 distribution/release.py stage --variant apt-android-7 \
  --apks app/build/outputs/apk/release --output /tmp/omaterm-staged
```

If a value is missing, or the key is the public Termux test key, `assembleRelease`, and so also `./gradlew build` and
`assemble`, fail before building. `assembleDebug` and `test` do not need a key.

## Private distribution

The updater can get releases from a private HTTPS server instead of GitHub. The files are static, so any web server works. This
uses [Tailscale Serve](https://tailscale.com/kb/1312/serve), which makes a local HTTP server available with HTTPS, only to the
devices of the tailnet.

### Prepare a release

1. For every release after v0.4.0, [change the versions](versioning.md#changing-the-versions). The updater only offers a higher
   `versionCode`. For v0.5.0 this is done: `100002`.
2. Commit everything, and check that `git status --short` shows nothing. The manifest contains the commit, and the tooling
   cannot check that the APKs were built from it.
3. Build and stage the APKs for Android 7 or newer as in [Local signed build](#local-signed-build), with a new or empty
   `--output` directory. The build needs the signing key, and the steps after it do not.
4. Add them to the directory of the server. `ANDROID_HOME` must be set, for the verification.

```bash
python3 distribution/release.py private --staged /tmp/omaterm-staged \
  --output ~/.local/share/omaterm-releases --commit "$(git rev-parse HEAD)"
```

This copies and verifies the APKs, creates their manifest and checksums, and replaces the index last:

```text
omaterm-releases/
├── latest.json
└── v0.5.0/
    ├── SHA256SUMS
    ├── omaterm-release-manifest.json
    └── omaterm_0.5.0_android-7-and-newer_….apk
```

It fails without changing the index if an APK is missing or not valid, if the version exists already, or if the `versionCode` is
not higher than that of all releases in the directory. It never signs or uploads anything. Only `apt-android-7` is included by
default. To include both variants, stage each one separately, move the APKs to one directory, and add `--variant apt-android-7 --variant apt-android-5`. The
`manifest` command for public releases still requires both.

If it is interrupted after creating the version directory but before replacing `latest.json`, clients still see the previous
release. Delete only the new version directory, and run it again.

### Host it with Tailscale Serve

Tailscale must run on the server and the phone, with MagicDNS and HTTPS certificates enabled for the tailnet.

```bash
python3 -m http.server 8080 --bind 127.0.0.1 --directory ~/.local/share/omaterm-releases
tailscale serve --bg 8080   # In another terminal
tailscale serve status      # Shows the HTTPS URL
curl --fail https://HOST.TAILNET.ts.net/latest.json
```

- Keep `--bind 127.0.0.1`. Otherwise the HTTP server is also available in the local network.
- Serve a directory with only releases, since all its files can be read by the devices that the tailnet policy allows.
- **Do not use Tailscale Funnel**, which publishes it on the internet.
- The names of the host and tailnet appear in public certificate logs when HTTPS is enabled. Do not add them to this repository.
- The HTTP server only runs until it is stopped. `tailscale serve reset` removes the **whole** Serve configuration of the host.

HTTPS connectivity to the private server was confirmed by the owner from both a ThinkPad and a Samsung Galaxy M51, recorded on
2026-12-31. This does not include a check, download or update with OmaTerm, which are **pending**.

### Configure the app

In **Settings → Updates → Update source**, keep **Private server** and enter the HTTPS URL of the directory with `latest.json`.
There is no default URL, and nothing can be checked without one. The updater never falls back to GitHub. Select **GitHub** to use
the official releases instead. The selection and URL are stored in the app. Changing either one forgets the results of the last
check.

### Protocol

`latest.json` refers to the manifest of one release:

```json
{
  "schemaVersion": 1,
  "manifest": "v0.5.0/omaterm-release-manifest.json"
}
```

- `manifest` is relative to `latest.json`, or an absolute URL. It must end with the tag of the release and the
  file name, as shown.
- The [release manifest](#release-manifest) has the same format as for GitHub. Its APK files are relative to the manifest.
- All URLs must use HTTPS and have the same host and port as the configured one. Redirects are not followed. URLs with a user
  name, password, query, fragment or escaped characters are rejected.
- Unknown fields are ignored. Another `schemaVersion` is rejected.

## GitHub setup

**Deferred:** this and the [release procedure](#release-procedure) are only needed for public releases. The owner does this
once, in the repository settings:

1. Create the environment **`release-signing`**, limited to `main` and `v*` tags, with these secrets. Do not create them as
   repository secrets, which other workflows could read.
   - `OMATERM_RELEASE_KEYSTORE_BASE64`, from `base64 -w0 omaterm-release.p12`
   - `OMATERM_RELEASE_STORE_PASSWORD`
   - `OMATERM_RELEASE_KEY_ALIAS`
   - `OMATERM_RELEASE_KEY_PASSWORD`
2. Create the environment **`release-publish`**, limited to `v*` tags, with the owner as a **required reviewer**. Publishing
   fails without one.
3. Add a tag ruleset for `v*` that blocks updates and deletion, and enable immutable releases.

## Release procedure

1. Increase `omatermVersionCode`, set `omatermReleaseVersion`, and update `OmaTermBrandingTest`. For v0.5.0 this is done:
   `100002`.
2. Close the APK gates in the [validation record](../ROADMAP.md#validation-record), except those that need the signed APK.
3. Merge the pull request with all checks passed.
4. Rehearse: run the **Signed release** workflow from `main`, without `publish`. It creates the `release-candidate` workflow
   artifact, and no release.
5. Create the tag, like `v0.5.0`, on the merged commit. Never move or reuse a tag.
6. Run the workflow **from that tag**, with `publish`. It waits for an approval after building.
7. Download `release-candidate` from this run. Verify the manifest identifies the commit that passed the release-branch
   checks and record the APK SHA-256, device model, Android API, and test outcomes. Test that exact APK on a physical
   device with a fresh installation and, for later releases, an update from the previous one.
   On the M51, exercise More in the terminal and Assistant, including Paste then Enter, Back, and the persistent toggle.
   Verify that a shell and SSH session survive Settings and Assistant navigation, and that the keyboard reaches the focused
   workspace. Check style reload, storage setup, plugin crash notices where a compatible plugin is installed, and the
   notification's wake-lock and Exit actions.
8. Approve `release-publish` only if the tests passed. The same files are then published as a pre-release. Otherwise reject it.

**The signed APKs are workflow artifacts before the approval.** In a public repository, any signed-in GitHub user can download
these for 35 days, also those of a rehearsal. Delete the artifacts of a rejected candidate, and use a new `versionCode` and
version for the next one if anyone has installed it.

**If publishing fails,** a draft release may remain. The workflow never deletes one, and refuses to continue while it exists.
Check it, delete only the draft and not the tag, and run the workflow again.

**A bad release** cannot be replaced, and Android does not allow downgrades. Publish a fix with a new version and a higher
`versionCode`.

## What is checked

| Check | By |
| --- | --- |
| No release APK without a signing key, or with the public test key | `app/build.gradle`, tested by the **Release tooling** workflow |
| Package name, `versionCode`, Termux `versionName`, OmaTerm version, variant and ABIs of each APK; not debuggable | `distribution/release.py` |
| Alignment, v1 and v2 signatures, and the pinned certificate | `distribution/release.py`, with `zipalign` and `apksigner` |
| `versionCode` higher than, and the same certificate as, all published releases | `distribution/release.py`, with their manifests |
| The tag matches the version, still has the built commit, and has no release | **Signed release** workflow |

Pushes to `release/**` and pull requests targeting those branches run the **Release tooling**, **Build**, **Unit tests**
and **Validate Gradle Wrapper** workflows without signing secrets. Use the release-branch push results for the exact
candidate SHA. **Unit tests** includes app lint for debug and release. **Signed release** starts manually and uses separate
signing and publishing environments.

The build is repeatable from a tag with pinned bootstrap checksums, but **bit-for-bit reproducibility has not been tested**,
and is not claimed.

## Release manifest

`omaterm-release-manifest.json` is for the [native updater](#native-updater), and can be read without installing an APK.
`SHA256SUMS` has the checksums of all APKs and of the manifest.

| Field | Meaning |
| --- | --- |
| `schemaVersion` | `1`. Readers must reject versions that they do not know |
| `applicationId`, `releaseVersion`, `tag`, `commit` | What was built, and from which source |
| `versionCode` | The Android version to compare with the installed one |
| `termuxVersionName` | The Termux compatibility version |
| `signingCertificateSha256` | The certificate of all APKs |
| `variants[]` | `id`, the supported `minSdk` and `maxSdk` (`null`: no limit), and `apks[]` with `abi`, `file`, `size` and `sha256` |

The manifest itself is not signed. The updater keeps the installed bootstrap variant, and checks the certificate of the
downloaded APK itself, instead of only trusting the manifest. It rejects a manifest with a missing or invalid field, and
ignores fields that it does not know. Anything that older versions must not ignore needs a new `schemaVersion`.

## Native updater

**Settings → Updates** shows the installed version and certificate, and checks for, downloads and installs releases. Each step
only runs when it is tapped. There are no scheduled checks, background services or notifications, and it needs no account.

**Source.** Releases come from a [private server](#private-distribution), which is the default and must be configured, or from
GitHub. Only finding a release differs. Selecting the ABI, the download, verification and installation are the same.

**Private server.** It reads `latest.json` and the manifest that it refers to, and offers this release if its `versionCode` is
higher than the installed one. An invalid index or manifest is shown as an error.

**GitHub.** It reads the 50 most recent releases of `fsilverio-dev/omaterm` from the GitHub API, including pre-releases, and
the manifests of up to 20. Drafts and releases without a manifest are ignored. Of those for the installed bootstrap variant and
Android version, it offers the one with the highest `versionCode`, if that is higher than the installed one. Version names and
the order of the releases are not used. A release with an invalid or unsupported manifest is ignored, and counted on the page.

**ABI.** It selects the APK for the ABI that the app already runs with, since the packages in `$PREFIX` are for the same one. The
universal APK is only used if there is none, and Android would choose the same ABI for it.

**Verification.** The APK is rejected and deleted unless all of these match:

| Check | Compared with |
| --- | --- |
| Size and SHA-256 | Manifest |
| Package name | `com.termux`, and the installed app |
| Certificate, read from the APK by Android | The installed app, **and** the fingerprint in `distribution/signing-certificate-sha256.txt`, which is built into the app |
| `versionCode` | Higher than the installed one, and equal to the manifest |
| Termux `versionName`, OmaTerm version, ABIs, not debuggable | Manifest |
| Bootstrap variant | The installed app, and the manifest |

These are repeated right before the installation, since terminal sessions could change the file.

**Installation.** After a confirmation, the package installer of Android opens and asks again. On Android 8 or newer, OmaTerm must
first be allowed to install apps. The updater never uninstalls or downgrades, and does not change `$HOME`, `$PREFIX` or settings.
**Installing an update ends all running sessions**, since Android stops the app.

**Result.** Android normally ends the app to update it, and may never report a result. OmaTerm therefore stores the `versionCode`
that it handed to the installer, and compares it with the installed one when the installer returns and when the Updates page is
opened again. If the update is installed, the page confirms it and deletes the APK. Otherwise it shows that the installation was
cancelled, failed or was not completed, and **Install** can be tapped again. If the app was restarted in between, check and tap
Download again, which only verifies the existing APK. Every attempt repeats the whole verification. The **Installing** screen itself
belongs to Android: OmaTerm cannot see its progress or close it. If it stalls, leave it and open the Updates page again.

**Files.** The APK is in the private cache of the app, `cache/updates`. The installer gets read access to this one file. Incomplete
and rejected files are deleted. A verified one is kept to try again, until a check finds no newer release.

### Limitations

- A build with another certificate, like a debug build, can check for releases but not download them.
- The installed app needs the updater. A v0.4.0 APK that was built before OMA-010A2 does not have it, and one that was built
  before OMA-010A3 can only use GitHub. The updater cannot replace either with a newer build of v0.4.0, since the `versionCode`
  is the same. Install that APK manually over the existing app once, without uninstalling it.
- The private server needs a certificate that Android trusts. Certificates installed by the user are not accepted, and Android
  7.0 may not trust those of Let's Encrypt, which Tailscale uses.
- Someone who controls the private server can hide releases, but not provide an APK that is signed with another key.
- Private releases have no release notes.
- A download stops if Android ends the app, and starts from the beginning the next time. An unfinished file is then deleted when
  the Updates page is opened.
- Some Android versions restart the app when it is allowed to install others. Check and tap Download again: the APK is still there,
  and is only verified.
- An installation with the `apt-android-5` variant on Android 7 or newer gets no updates, since the manifest limits this variant
  to Android 6, and the updater never changes the variant.
- On Android 5 and 6, the package installer does not support content URIs. The APK is made readable for other apps instead,
  which only exposes the public file. **This has not been tested on such a device.**
- GitHub limits requests without an account to 60 per hour and IP address. The page shows when to try again.
- The updater trusts the certificate, and not GitHub: someone who controls the repository could hide releases, but not
  provide an APK that is signed with another key.
- Neither certificate rotation nor a new release certificate is supported.

### Testing the updater

The unit tests use synthetic releases without network access. They do not cover the package installer, the APK inspection of a
real device, GitHub, or a real private server. **A real update is still pending**, and needs a private or published release with a
higher `versionCode` than an installed signed build that has the updater:

1. Install the older signed release on a test device, and create a file in `$HOME`, install a package and select another theme.
2. Select the source, and update in **Settings → Updates**. Cancel the installer once, and also cancel a download, rotate the screen and switch to
   airplane mode during one.
3. Check that the version changed, and that the file, the package, the theme and the bootstrap variant did not.
4. Repeat it with TalkBack and a keyboard, and on Android 5 or 6, 7, 9, and a current version.
