"""Run with: python3 -m unittest discover -s distribution -p 'test_*.py'"""

import hashlib
import json
import re
import tempfile
import unittest
import zipfile
from pathlib import Path

import release

CERTIFICATE = "ab" * 32
COMMIT = "c" * 40
SOURCE = {"releaseVersion": "0.4.0", "versionCode": 100001, "termuxVersionName": "0.118.0"}


class FakeTools:
    """Returns the output of the Android tools for a valid APK, with optional replacements."""

    def __init__(self, replace=("", ""), certificate=CERTIFICATE, aligned=True):
        self.replace = replace
        self.certificate = certificate
        self.aligned = aligned

    def badging(self, apk):
        variant = "apt-android-5" if re.search("android-5", Path(apk).name) else "apt-android-7"
        return (
            "package: name='com.termux' versionCode='100001' versionName='0.118.0' compileSdkVersion='36'\n"
            "meta-data: name='com.termux.OMATERM_VERSION_NAME' value='0.4.0' \n"
            f"meta-data: name='com.termux.OMATERM_PACKAGE_VARIANT' value='{variant}' \n"
        ).replace(*self.replace)

    def signature(self, apk):
        return (
            "Verifies\n"
            "Verified using v1 scheme (JAR signing): true\n"
            "Verified using v2 scheme (APK Signature Scheme v2): true\n"
            f"Signer #1 certificate SHA-256 digest: {self.certificate}\n"
        ).replace(*self.replace)

    def check_alignment(self, apk):
        release.require(self.aligned, "not aligned")


class ReleaseTest(unittest.TestCase):

    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.directory = Path(temporary.name)

    def fails(self, message, function, *arguments, **options):
        with self.assertRaisesRegex(release.ReleaseError, message):
            function(*arguments, **options)

    # Source

    def test_repository_versions(self):
        source = release.read_source()
        self.assertGreaterEqual(source["versionCode"], release.MIN_VERSION_CODE)
        self.assertRegex(source["termuxVersionName"], r"^0\.118\.")
        self.assertNotEqual(source["releaseVersion"], source["termuxVersionName"])

    def write_gradle(self, version_code):
        (self.directory / "app").mkdir(exist_ok=True)
        (self.directory / "app/build.gradle").write_text(
            f'    omatermReleaseVersion = "0.4.0"\n    omatermVersionCode = {version_code}\n'
            '        versionName "0.118.0"\n')

    def test_source_version_code(self):
        self.write_gradle(100001)
        self.assertEqual(SOURCE, release.read_source(self.directory))
        for invalid in (118, 100000, 2100000001):
            self.write_gradle(invalid)
            self.fails("must be between", release.read_source, self.directory)
        self.write_gradle("computed()")
        self.fails("literal omatermVersionCode", release.read_source, self.directory)

    def write_certificate(self, value):
        (self.directory / "distribution").mkdir(exist_ok=True)
        (self.directory / "distribution/signing-certificate-sha256.txt").write_text(f"# Comment\n{value}\n")

    def test_certificate(self):
        self.write_certificate(":".join(["AB"] * 32))
        self.assertEqual(CERTIFICATE, release.read_certificate(self.directory))
        for value, message in (("UNSET", "not set"), ("", "Expected one"), ("abcd", "not a SHA-256"),
                               (release.TEST_KEY_SHA256.upper(), "test key")):
            self.write_certificate(value)
            self.fails(message, release.read_certificate, self.directory)

    # Previous releases

    def write_previous(self, **changes):
        manifest = {"schemaVersion": 1, "applicationId": "com.termux", "releaseVersion": "0.3.9",
                    "versionCode": 100000, "signingCertificateSha256": CERTIFICATE, **changes}
        directory = self.directory / "previous" / "v0.3.9"
        directory.mkdir(parents=True, exist_ok=True)
        (directory / release.MANIFEST_NAME).write_text(json.dumps(manifest))

    def check_previous(self):
        release.check_previous(SOURCE, CERTIFICATE, self.directory / "previous")

    def test_previous_releases(self):
        self.fails("does not exist", self.check_previous)
        (self.directory / "previous").mkdir()
        self.check_previous()  # First release

        self.write_previous()
        self.check_previous()

        for changes, message in (
            ({"versionCode": 100001}, "not higher"),
            ({"versionCode": 100002}, "not higher"),
            ({"versionCode": "1"}, "Invalid versionCode"),
            ({"releaseVersion": "0.4.0"}, "already published"),
            ({"signingCertificateSha256": "cd" * 32}, "another certificate"),
            ({"applicationId": "com.example"}, "another application ID"),
            ({"schemaVersion": 2}, "Unsupported schema"),
        ):
            with self.subTest(changes):
                self.write_previous(**changes)
                self.fails(message, self.check_previous)

    def test_invalid_previous_manifest(self):
        (self.directory / "previous").mkdir()
        for content in ("{", "{}", "[]"):
            (self.directory / "previous" / release.MANIFEST_NAME).write_text(content)
            self.fails("Invalid previous manifest", self.check_previous)

    # APKs

    def write_apk(self, path, abis):
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("AndroidManifest.xml", "")
            for abi in abis:
                archive.writestr(f"lib/{abi}/libtermux.so", path.name)

    def verify(self, tools, abis=("arm64-v8a",), abi="arm64-v8a", variant="apt-android-7"):
        apk = self.directory / "app.apk"
        self.write_apk(apk, abis)
        release.verify_apk(apk, variant, abi, SOURCE, CERTIFICATE, tools)

    def test_valid_apk(self):
        self.verify(FakeTools())
        self.verify(FakeTools(), release.ABIS, "universal")

    def test_invalid_apk(self):
        for tools, message in (
            (FakeTools(("name='com.termux'", "name='com.example'")), "application ID"),
            (FakeTools(("100001", "118")), "versionCode"),
            (FakeTools(("0.118.0", "0.4.0")), "versionName"),
            (FakeTools(("value='0.4.0'", "value='0.3.0'")), "OmaTerm version"),
            (FakeTools(("package:", "application-debuggable\npackage:")), "debug build"),
            (FakeTools(("(JAR signing): true", "(JAR signing): false")), "no valid v1"),
            (FakeTools(("Scheme v2): true", "Scheme v2): false")), "no valid v2"),
            (FakeTools(certificate=release.TEST_KEY_SHA256), "is signed with"),
            (FakeTools(("Signer #1 certificate SHA-256 digest", "Unknown")), "is signed with"),
            (FakeTools(aligned=False), "not aligned"),
        ):
            with self.subTest(message):
                self.fails(message, self.verify, tools)
        self.fails("package variant", self.verify, FakeTools(), ("arm64-v8a",), "arm64-v8a", "apt-android-5")
        self.fails("has the ABIs", self.verify, FakeTools(), ("x86",))
        self.fails("has the ABIs", self.verify, FakeTools(), ("arm64-v8a",), "universal")

    def stage(self, variant):
        apks = self.directory / ("gradle-" + variant)
        apks.mkdir()
        for abi in (*release.ABIS, "universal"):
            self.write_apk(apks / f"termux-app_{variant}-release_{abi}.apk",
                           release.ABIS if abi == "universal" else (abi,))
        output = self.directory / ("staged-" + variant)
        release.stage(apks, variant, output, SOURCE, CERTIFICATE, FakeTools())
        return output

    def test_stage_requires_every_abi(self):
        (self.directory / "empty").mkdir()
        self.fails("Missing APK", release.stage, self.directory / "empty", "apt-android-7",
                   self.directory / "output", SOURCE, CERTIFICATE, FakeTools())

    def test_manifest(self):
        bundle = self.directory / "bundle"
        bundle.mkdir()
        for variant in release.VARIANTS:
            for apk in self.stage(variant).iterdir():
                apk.rename(bundle / apk.name)
        release.write_manifest(bundle, COMMIT, SOURCE, CERTIFICATE, FakeTools())

        manifest = json.loads((bundle / release.MANIFEST_NAME).read_text())
        self.assertEqual("v0.4.0", manifest["tag"])
        self.assertEqual(100001, manifest["versionCode"])
        self.assertEqual(COMMIT, manifest["commit"])
        self.assertEqual(CERTIFICATE, manifest["signingCertificateSha256"])
        self.assertEqual([("apt-android-7", 24, None), ("apt-android-5", 21, 23)],
                         [(v["id"], v["minSdk"], v["maxSdk"]) for v in manifest["variants"]])
        self.assertEqual("omaterm_0.4.0_android-7-and-newer_arm64-v8a.apk",
                         manifest["variants"][0]["apks"][0]["file"])

        checksums = dict(reversed(line.split("  "))
                         for line in (bundle / release.CHECKSUMS_NAME).read_text().splitlines())
        self.assertEqual({path.name for path in bundle.iterdir()} - {release.CHECKSUMS_NAME}, set(checksums))
        for name, digest in checksums.items():
            self.assertEqual(hashlib.sha256((bundle / name).read_bytes()).hexdigest(), digest)
        for variant in manifest["variants"]:
            for apk in variant["apks"]:
                self.assertEqual(checksums[apk["file"]], apk["sha256"])

    def test_manifest_requires_both_variants(self):
        self.fails("Unexpected or missing files", release.write_manifest, self.stage("apt-android-7"),
                   COMMIT, SOURCE, CERTIFICATE, FakeTools())

    # Private server

    def write_private(self, staged, tools=None, **options):
        release.write_private(staged, self.directory / "server", COMMIT, SOURCE, CERTIFICATE,
                              tools or FakeTools(), **options)

    def test_private_release(self):
        staged = self.stage("apt-android-7")
        self.write_private(staged)

        server = self.directory / "server"
        self.assertEqual({"latest.json", "v0.4.0"}, {path.name for path in server.iterdir()})
        index = json.loads((server / "latest.json").read_text())
        self.assertEqual({"schemaVersion": 1, "manifest": "v0.4.0/omaterm-release-manifest.json"}, index)

        manifest_path = server / index["manifest"]
        manifest = json.loads(manifest_path.read_text())
        self.assertEqual(1, manifest["schemaVersion"])
        self.assertEqual([("apt-android-7", 24, None)],
                         [(v["id"], v["minSdk"], v["maxSdk"]) for v in manifest["variants"]])
        apks = manifest["variants"][0]["apks"]
        self.assertEqual([*release.ABIS, "universal"], [apk["abi"] for apk in apks])
        for apk in apks:
            content = (manifest_path.parent / apk["file"]).read_bytes()
            self.assertEqual((len(content), hashlib.sha256(content).hexdigest()), (apk["size"], apk["sha256"]))
        self.assertTrue((manifest_path.parent / release.CHECKSUMS_NAME).is_file())
        self.assertEqual(5, len(list(staged.iterdir())), "Must not change the staged files")

    def test_private_release_with_both_variants(self):
        staged = self.stage("apt-android-7")
        for apk in self.stage("apt-android-5").iterdir():
            apk.rename(staged / apk.name)
        self.fails("Unexpected or missing files", self.write_private, staged)
        self.write_private(staged, variant_ids=["apt-android-5", "apt-android-7"])
        manifest = json.loads((self.directory / "server/v0.4.0" / release.MANIFEST_NAME).read_text())
        self.assertEqual(["apt-android-7", "apt-android-5"], [v["id"] for v in manifest["variants"]])

    def test_private_release_replaces_older_index(self):
        staged = self.stage("apt-android-7")
        server = self.directory / "server"
        (server / "v0.3.9").mkdir(parents=True)
        previous = {"schemaVersion": 1, "applicationId": "com.termux", "releaseVersion": "0.3.9",
                    "versionCode": 100000, "signingCertificateSha256": CERTIFICATE}
        (server / "v0.3.9" / release.MANIFEST_NAME).write_text(json.dumps(previous))
        (server / "latest.json").write_text("old")

        self.write_private(staged)
        self.assertIn("v0.4.0/", (server / "latest.json").read_text())
        self.assertTrue((server / "v0.3.9").is_dir())

        content = (server / "latest.json").read_text()
        self.fails("already published", self.write_private, staged)
        self.assertEqual(content, (server / "latest.json").read_text())

    def test_rejected_private_release_changes_nothing(self):
        staged = self.stage("apt-android-7")
        self.fails("is signed with", self.write_private, staged, FakeTools(certificate=release.TEST_KEY_SHA256))
        self.assertEqual([], list((self.directory / "server").iterdir()))
        (staged / "omaterm_0.4.0_android-7-and-newer_x86.apk").unlink()
        self.fails("Unexpected or missing files", self.write_private, staged)

    def test_private_release_requires_newer_version(self):
        staged = self.stage("apt-android-7")
        server = self.directory / "server"
        server.mkdir()
        (server / release.MANIFEST_NAME).write_text(json.dumps({
            "schemaVersion": 1, "applicationId": "com.termux", "releaseVersion": "0.5.0",
            "versionCode": 100002, "signingCertificateSha256": CERTIFICATE}))
        self.fails("not higher", self.write_private, staged)


if __name__ == "__main__":
    unittest.main()
