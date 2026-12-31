#!/usr/bin/env python3
"""Checks OmaTerm release APKs, and creates their manifest and checksums. See docs/releasing.md.

It never signs, publishes or installs anything, and only needs the Python standard library.
"""

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

APPLICATION_ID = "com.termux"
SCHEMA_VERSION = 1
MANIFEST_NAME = "omaterm-release-manifest.json"
CHECKSUMS_NAME = "SHA256SUMS"
MIN_VERSION_CODE = 100001
MAX_VERSION_CODE = 2100000000
TEST_KEY_SHA256 = "b6da01480eefd5fbf2cd3771b8d1021ec791304bdd6c4bf41d3faabad48ee5e1"

ABIS = ("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
# The Android versions that the bootstrap of each variant is for. The APKs do not enforce them.
VARIANTS = {
    "apt-android-7": {"label": "android-7-and-newer", "minSdk": 24, "maxSdk": None},
    "apt-android-5": {"label": "android-5-and-6", "minSdk": 21, "maxSdk": 23},
}

# The index of a private server, and the variants that it has unless others are requested.
INDEX_NAME = "latest.json"
INDEX_SCHEMA_VERSION = 1
PRIVATE_VARIANTS = ("apt-android-7",)


class ReleaseError(Exception):
    pass


def require(condition, message):
    if not condition:
        raise ReleaseError(message)


def read_source(root=ROOT):
    """Read the versions from app/build.gradle."""
    gradle = (root / "app/build.gradle").read_text(encoding="utf-8")

    def find(name, pattern):
        matches = re.findall(pattern, gradle, re.MULTILINE)
        require(len(matches) == 1, f"Expected one literal {name} in app/build.gradle, found {len(matches)}")
        return matches[0]

    version_code = int(find("omatermVersionCode", r"^\s*omatermVersionCode = (\d+)$"))
    require(MIN_VERSION_CODE <= version_code <= MAX_VERSION_CODE,
            f"versionCode {version_code} must be between {MIN_VERSION_CODE} and {MAX_VERSION_CODE}")
    return {
        "releaseVersion": find("omatermReleaseVersion",
                               r'^\s*omatermReleaseVersion = "(\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?)"$'),
        "versionCode": version_code,
        "termuxVersionName": find("versionName", r'^\s*versionName "([^"]+)"$'),
    }


def read_certificate(root=ROOT):
    """Read the pinned fingerprint of the release certificate."""
    text = (root / "distribution/signing-certificate-sha256.txt").read_text(encoding="utf-8")
    lines = [line.strip() for line in text.splitlines() if line.strip() and not line.startswith("#")]
    require(len(lines) == 1, "Expected one fingerprint in distribution/signing-certificate-sha256.txt")
    require(lines[0] != "UNSET", "The release certificate is not set in distribution/signing-certificate-sha256.txt")
    digest = lines[0].replace(":", "").lower()
    require(re.fullmatch(r"[0-9a-f]{64}", digest), "The pinned certificate fingerprint is not a SHA-256 digest")
    require(digest != TEST_KEY_SHA256, "The public Termux test key must not be used for releases")
    return digest


def check_previous(source, certificate, directory):
    """Compare a release with the manifests of all published ones. No manifests means the first release."""
    directory = Path(directory)
    require(directory.is_dir(), f"The directory of previous manifests does not exist: {directory}")
    for path in sorted(directory.rglob(MANIFEST_NAME)):
        try:
            previous = json.loads(path.read_text(encoding="utf-8"))
            schema = previous["schemaVersion"]
            application_id = previous["applicationId"]
            version = previous["releaseVersion"]
            version_code = previous["versionCode"]
            previous_certificate = previous["signingCertificateSha256"]
        except (ValueError, KeyError, TypeError) as e:
            raise ReleaseError(f"Invalid previous manifest {path}: {e!r}") from e
        require(schema == SCHEMA_VERSION, f"Unsupported schema version in {path}")
        require(type(version_code) is int, f"Invalid versionCode in {path}")
        require(application_id == APPLICATION_ID, f"Release {version} has another application ID")
        require(version != source["releaseVersion"], f"Release {version} is already published")
        require(source["versionCode"] > version_code,
                f"versionCode {source['versionCode']} is not higher than {version_code} of release {version}")
        require(previous_certificate == certificate, f"Release {version} is signed with another certificate")


class AndroidTools:
    """Runs the tools of the newest installed Android build-tools."""

    def __init__(self):
        sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
        require(sdk, "ANDROID_HOME is not set")
        versions = [path for path in Path(sdk, "build-tools").glob("*")
                    if re.fullmatch(r"\d+\.\d+\.\d+", path.name)]
        require(versions, f"No Android build-tools in {sdk}")
        self._directory = max(versions, key=lambda path: tuple(map(int, path.name.split("."))))

    def _run(self, tool, *arguments):
        result = subprocess.run([str(self._directory / tool), *map(str, arguments)],
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        require(result.returncode == 0, f"{tool} failed for {arguments[-1]}:\n{result.stdout}")
        return result.stdout

    def badging(self, apk):
        return self._run("aapt2", "dump", "badging", "--include-meta-data", apk)

    def signature(self, apk):
        return self._run("apksigner", "verify", "--verbose", "--print-certs", apk)

    def check_alignment(self, apk):
        self._run("zipalign", "-c", "-P", "16", "4", apk)


def verify_apk(apk, variant, abi, source, certificate, tools):
    """Check the identity, versions, ABIs, alignment and signature of an APK."""
    name = Path(apk).name
    badging = tools.badging(apk)

    package = re.search(r"^package: name='([^']*)' versionCode='([^']*)' versionName='([^']*)'",
                        badging, re.MULTILINE)
    require(package, f"{name}: cannot read the package information")
    metadata = dict(re.findall(r"^meta-data: name='([^']*)' value='([^']*)'", badging, re.MULTILINE))
    for label, actual, expected in (
        ("application ID", package[1], APPLICATION_ID),
        ("versionCode", package[2], str(source["versionCode"])),
        ("versionName", package[3], source["termuxVersionName"]),
        ("OmaTerm version", metadata.get("com.termux.OMATERM_VERSION_NAME"), source["releaseVersion"]),
        ("package variant", metadata.get("com.termux.OMATERM_PACKAGE_VARIANT"), variant),
    ):
        require(actual == expected, f"{name}: {label} is {actual!r}, expected {expected!r}")
    require("application-debuggable" not in badging, f"{name}: is a debug build")

    with zipfile.ZipFile(apk) as archive:
        actual_abis = {entry.split("/")[1] for entry in archive.namelist() if re.match(r"lib/[^/]+/.", entry)}
    expected_abis = set(ABIS) if abi == "universal" else {abi}
    require(actual_abis == expected_abis,
            f"{name}: has the ABIs {sorted(actual_abis)}, expected {sorted(expected_abis)}")

    tools.check_alignment(apk)

    signature = tools.signature(apk)
    for scheme in ("v1", "v2"):
        require(re.search(rf"^Verified using {scheme} scheme .*: true\s*$", signature, re.MULTILINE),
                f"{name}: has no valid {scheme} signature")
    digests = {digest.lower() for digest in
               re.findall(r"certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", signature)}
    require(digests == {certificate}, f"{name}: is signed with {sorted(digests)}, expected {certificate}")


def apk_name(source, variant, abi):
    return f"omaterm_{source['releaseVersion']}_{VARIANTS[variant]['label']}_{abi}.apk"


def new_directory(path):
    path = Path(path)
    require(not path.exists() or (path.is_dir() and not any(path.iterdir())), f"{path} is not empty")
    path.mkdir(parents=True, exist_ok=True)
    return path


def stage(apk_directory, variant, output, source, certificate, tools):
    """Verify the Gradle output of a variant, and copy it with the names used for the release."""
    output = new_directory(output)
    apks = {abi: Path(apk_directory, f"termux-app_{variant}-release_{abi}.apk") for abi in (*ABIS, "universal")}
    for abi, apk in apks.items():
        require(apk.is_file(), f"Missing APK: {apk}")
        verify_apk(apk, variant, abi, source, certificate, tools)
    for abi, apk in apks.items():
        shutil.copyfile(apk, output / apk_name(source, variant, abi))


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as file:
        while chunk := file.read(1024 * 1024):
            digest.update(chunk)
    return digest.hexdigest()


def check_files(directory, source, variant_ids):
    """Require exactly the APKs of these variants, and return their names."""
    expected = {apk_name(source, variant, abi) for variant in variant_ids for abi in (*ABIS, "universal")}
    actual = {path.name for path in Path(directory).iterdir()}
    require(actual == expected, f"Unexpected or missing files: {sorted(actual ^ expected)}")
    return expected


def write_manifest(directory, commit, source, certificate, tools, variant_ids=tuple(VARIANTS)):
    """Verify all staged APKs, and add the manifest and checksums. The result only depends on the input.

    Public releases need all variants, which is the default. Only write_private() uses fewer.
    """
    directory = Path(directory)
    require(re.fullmatch(r"[0-9a-f]{40}", commit), "The commit must be a full SHA-1")
    expected = check_files(directory, source, variant_ids)

    variants = []
    for variant in variant_ids:
        support = VARIANTS[variant]
        apks = []
        for abi in (*ABIS, "universal"):
            apk = directory / apk_name(source, variant, abi)
            verify_apk(apk, variant, abi, source, certificate, tools)
            apks.append({"abi": abi, "file": apk.name, "size": apk.stat().st_size, "sha256": sha256(apk)})
        variants.append({"id": variant, "minSdk": support["minSdk"], "maxSdk": support["maxSdk"], "apks": apks})

    manifest = {
        "schemaVersion": SCHEMA_VERSION,
        "applicationId": APPLICATION_ID,
        "releaseVersion": source["releaseVersion"],
        "tag": "v" + source["releaseVersion"],
        "versionCode": source["versionCode"],
        "termuxVersionName": source["termuxVersionName"],
        "commit": commit,
        "signingCertificateSha256": certificate,
        "variants": variants,
    }
    (directory / MANIFEST_NAME).write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    (directory / CHECKSUMS_NAME).write_text(
        "".join(f"{sha256(directory / name)}  {name}\n" for name in sorted(expected | {MANIFEST_NAME})),
        encoding="utf-8")


def write_private(staged, output, commit, source, certificate, tools, variant_ids=PRIVATE_VARIANTS):
    """Verify staged APKs, and add them as the latest release to the directory of a private server.

    The index is replaced last, so that it never refers to an incomplete release. Nothing is uploaded.
    """
    # In the order of the public manifest, and without duplicates.
    variant_ids = tuple(variant for variant in VARIANTS if variant in variant_ids)
    require(variant_ids, "No package variants")
    names = check_files(staged, source, variant_ids)

    output = Path(output)
    output.mkdir(parents=True, exist_ok=True)
    # Also fails if this version already exists, since clients could have downloaded it.
    check_previous(source, certificate, output)
    tag = "v" + source["releaseVersion"]
    release = output / tag
    require(not release.exists(), f"{release} already exists")

    # On the same file system, so that the results can be moved to their place at once.
    with tempfile.TemporaryDirectory(prefix=".omaterm-", dir=output) as temporary:
        bundle = Path(temporary, tag)
        bundle.mkdir()
        for name in sorted(names):
            shutil.copyfile(Path(staged, name), bundle / name)
        write_manifest(bundle, commit, source, certificate, tools, variant_ids)
        index = Path(temporary, INDEX_NAME)
        index.write_text(json.dumps({
            "schemaVersion": INDEX_SCHEMA_VERSION,
            "manifest": f"{tag}/{MANIFEST_NAME}",
        }, indent=2) + "\n", encoding="utf-8")

        bundle.rename(release)
        index.replace(output / INDEX_NAME)


def main(arguments=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)

    command = commands.add_parser("check", help="check the source versions against the published releases")
    command.add_argument("--previous", required=True, help="directory with the manifests of all published releases")
    command.add_argument("--tag", help="require this to be the tag of the release")

    command = commands.add_parser("stage", help="verify and rename the APKs of a package variant")
    command.add_argument("--variant", required=True, choices=VARIANTS)
    command.add_argument("--apks", required=True, help="output directory of assembleRelease")
    command.add_argument("--output", required=True)

    command = commands.add_parser("manifest", help="verify all staged APKs, and add the manifest and checksums")
    command.add_argument("--directory", required=True)
    command.add_argument("--commit", required=True)

    command = commands.add_parser("private", help="add verified staged APKs to the directory of a private server")
    command.add_argument("--staged", required=True, help="directory with only the staged APKs, which are copied")
    command.add_argument("--output", required=True, help="root directory of the private server")
    command.add_argument("--commit", required=True)
    command.add_argument("--variant", action="append", choices=VARIANTS,
                         help=f"can be repeated, default: {' '.join(PRIVATE_VARIANTS)}")

    options = parser.parse_args(arguments)
    try:
        source = read_source()
        certificate = read_certificate()
        if options.command == "check":
            if options.tag is not None:
                require(options.tag == "v" + source["releaseVersion"],
                        f"Tag {options.tag!r} does not match version {source['releaseVersion']}")
            check_previous(source, certificate, options.previous)
        elif options.command == "stage":
            stage(options.apks, options.variant, options.output, source, certificate, AndroidTools())
        elif options.command == "private":
            write_private(options.staged, options.output, options.commit, source, certificate, AndroidTools(),
                          options.variant or PRIVATE_VARIANTS)
        else:
            write_manifest(options.directory, options.commit, source, certificate, AndroidTools())
    except (ReleaseError, OSError, zipfile.BadZipFile) as e:
        print(f"error: {e}", file=sys.stderr)
        return 1
    print(f"{options.command}: OK for OmaTerm {source['releaseVersion']}, versionCode {source['versionCode']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
