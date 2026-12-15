"""Tests use ONLY inert text. They never download, generate or load genuine keys."""
import hashlib
import io
from pathlib import Path
import stat
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile
import owner_release as r
from geely_version import VERSION_FILE, read_version


class OwnerReleaseTests(unittest.TestCase):
    BADGING = (
        "package: name='io.github.xiaoshengwpp.diplay.geely' versionCode='41002' versionName='0.2.22.2'\n"
        "sdkVersion:'25'\ntargetSdkVersion:'37'\n"
        "launchable-activity: name='com.shilapi.xcertplay.DiPlayActivity'  label='' icon=''\n"
    )
    SIGNER = "Signer #1 certificate SHA-256 digest: " + r.RELEASE_CERTIFICATE_SHA256

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        # Test a synthetic release without authorizing this working tree for publication.
        self.original_lock = r.LOCK
        lock = patch.object(r, "LOCK", dict(r.LOCK, version_code="41002", version_name="0.2.22.2"))
        lock.start()
        self.addCleanup(lock.stop)
        self.source = self.root / "source"
        self.source.mkdir()
        (self.source / "gradle").mkdir()
        (self.source / "gradle/geely-version.properties").write_bytes(VERSION_FILE.read_bytes())
        self.apk = self.root / "inert.zip"

    def fixture(self, extra=()):
        with zipfile.ZipFile(self.apk, "w") as archive:
            for name in r.ASSETS:
                archive.writestr(name, "INERT SYNTHETIC TEXT, NOT A KEY OR CERTIFICATE")
            for name, content in extra:
                archive.writestr(name, content)
        return dict(r.LOCK, official_apk_bytes=self.apk.stat().st_size,
                    official_apk_sha256=hashlib.sha256(self.apk.read_bytes()).hexdigest())

    def extract(self, lock, destination=None):
        with patch.object(r, "LOCK", lock):
            r.extract(self.apk, destination or self.root / "auth", self.source)

    def test_historical_lock_rejects_current_version(self):
        with patch.object(r, "LOCK", self.original_lock), \
                patch.object(r.subprocess, "check_output", side_effect=[self.original_lock["source_commit"], ""]):
            with self.assertRaisesRegex(ValueError, "Source version mismatch"):
                r.check_source(self.source)

    def test_source_version_matches_before_sensitive_steps(self):
        with patch.object(r.subprocess, "check_output", side_effect=[r.LOCK["source_commit"], ""]):
            self.assertEqual(r.check_source(self.source), read_version()["versionName"])

    def test_only_verified_version_is_exported_to_the_workflow(self):
        with patch.object(sys, "argv", ["owner_release.py", "check-source", "--source", str(self.source)]), \
                patch.object(r.subprocess, "check_output", side_effect=[r.LOCK["source_commit"], ""]), \
                patch("sys.stdout", new_callable=io.StringIO) as output:
            r.main()
        self.assertEqual(output.getvalue(), f"version={read_version()['versionName']}\n")

    def test_source_wrong_revision_fails_before_sensitive_steps(self):
        path = self.source / "gradle/geely-version.properties"
        revision = read_version()["geelyRevision"]
        other = 2 if revision == 1 else 1
        path.write_text(path.read_text().replace(f"geelyRevision={revision}", f"geelyRevision={other}"))
        with patch.object(r.subprocess, "check_output", side_effect=[r.LOCK["source_commit"], ""]):
            with self.assertRaisesRegex(ValueError, "Source version mismatch"):
                r.check_source(self.source)

    def test_source_missing_version_fails_before_sensitive_steps(self):
        (self.source / "gradle/geely-version.properties").unlink()
        with patch.object(r.subprocess, "check_output", side_effect=[r.LOCK["source_commit"], ""]):
            with self.assertRaises(FileNotFoundError):
                r.check_source(self.source)

    def test_source_wrong_upstream_fails_before_sensitive_steps(self):
        path = self.source / "gradle/geely-version.properties"
        path.write_text(path.read_text().replace(read_version()["upstreamVersionName"], "0.2.19"))
        with patch.object(r.subprocess, "check_output", side_effect=[r.LOCK["source_commit"], ""]):
            with self.assertRaisesRegex(ValueError, "Source version mismatch"):
                r.check_source(self.source)

    def test_inert_success_exact_two_files(self):
        self.extract(self.fixture())
        r.validate_directory(self.root / "auth", self.source)
        self.assertEqual((self.root / "auth/offline-mfi/identity.pk8").stat().st_mode & 0o777, 0o600)

    def test_wrong_hash_fails_without_output(self):
        lock = self.fixture()
        lock["official_apk_sha256"] = "0" * 64
        with self.assertRaises(ValueError): self.extract(lock)
        self.assertFalse((self.root / "auth").exists())

    def test_wrong_size(self):
        lock = self.fixture(); lock["official_apk_bytes"] += 1
        with self.assertRaises(ValueError): self.extract(lock)

    def test_source_destination_rejected(self):
        with self.assertRaises(ValueError): self.extract(self.fixture(), self.source / "auth")

    def test_existing_destination_rejected(self):
        (self.root / "auth").mkdir()
        with self.assertRaises(ValueError): self.extract(self.fixture())

    def test_path_traversal_rejected_before_write(self):
        for path in ("../escape", "/absolute", "assets/../bad", "assets\\bad", "C:/bad"):
            with self.subTest(path=path), self.assertRaises(ValueError):
                self.extract(self.fixture([(path, "INERT")]))
        self.assertFalse((self.root / "auth").exists())

    def test_extra_identity_rejected(self):
        with self.assertRaises(ValueError):
            self.extract(self.fixture([("assets/offline-mfi/extra.txt", "INERT")]))

    def test_duplicate_rejected(self):
        import warnings
        with warnings.catch_warnings():
            warnings.simplefilter("ignore")
            lock = self.fixture([(r.ASSETS[0], "INERT")])
        with self.assertRaises(ValueError): self.extract(lock)

    def test_zip_symlink_rejected(self):
        entry = zipfile.ZipInfo("link")
        entry.create_system = 3; entry.external_attr = (stat.S_IFLNK | 0o777) << 16
        with self.assertRaises(ValueError): self.extract(self.fixture([(entry, "target")]))

    def test_parent_symlink_rejected(self):
        (self.root / "link").symlink_to(self.root, target_is_directory=True)
        with self.assertRaises(ValueError): self.extract(self.fixture(), self.root / "link/auth")

    def test_extra_input_and_input_symlink_rejected(self):
        self.extract(self.fixture())
        extra = self.root / "auth/extra"; extra.write_text("INERT")
        with self.assertRaises(ValueError): r.validate_directory(self.root / "auth", self.source)
        extra.unlink()
        target = self.root / "auth/offline-mfi/identity.pk8"; target.unlink(); target.symlink_to(self.apk)
        with self.assertRaises(ValueError): r.validate_directory(self.root / "auth", self.source)

    def test_public_metadata(self):
        badging = self.BADGING
        signatures = "Signer #1 certificate SHA-256 digest: " + r.RELEASE_CERTIFICATE_SHA256.upper()
        self.assertEqual(r.parse_public_metadata(badging, signatures), r.RELEASE_CERTIFICATE_SHA256)
        for bad, sig in ((badging.replace("41002", "38001"), signatures), (badging, ""), (badging, signatures + "\n" + signatures)):
            with self.assertRaises(ValueError): r.parse_public_metadata(bad, sig)

    def verify_fixture(self, extra=(), commit=None, dirty="", badging=BADGING, mismatch=False, signatures=SIGNER):
        self.fixture([(f"lib/{abi}/libINERT.so", "INERT NOT A LIBRARY") for abi in r.LOCK["abis"]] + list(extra))
        runtime = self.root / "runtime"
        (runtime / "offline-mfi").mkdir(parents=True, exist_ok=True)
        for name in r.ASSETS:
            (runtime / name.removeprefix("assets/")).write_text("MISMATCH INERT TEXT" if mismatch else "INERT SYNTHETIC TEXT, NOT A KEY OR CERTIFICATE")
        calls = [commit or r.LOCK["source_commit"], dirty, badging, signatures]
        with patch.object(r.subprocess, "check_output", side_effect=calls):
            r.verify(self.apk, self.source, runtime, "mock-aapt", "mock-apksigner", self.root / "delivery")

    def test_inert_verification_emits_exact_three_files(self):
        import json
        self.verify_fixture()
        output = self.root / "delivery"
        self.assertEqual({p.name for p in output.iterdir()}, {f"DiPlay-{read_version()['versionName']}.apk", "SHA256SUMS.txt", "build-manifest.json"})
        manifest = json.loads((output / "build-manifest.json").read_text())
        self.assertEqual(manifest["signing_certificate_sha256"], r.RELEASE_CERTIFICATE_SHA256)
        self.assertEqual(manifest["min_sdk"], 25)
        self.assertEqual(manifest["launcher_activity"], "com.shilapi.xcertplay.DiPlayActivity")
        self.assertFalse(manifest["vehicle_tested"])
        self.assertEqual(manifest["upstream_source_commit"], "27c342ab7f73c41286153629bd977b3d5c426504")
        self.assertEqual(manifest["official_apk_source_commit"], "e8d23603ccf5aa9c32ad5c999656c5fb492c83e6")
        self.assertEqual(manifest["official_apk_url"], "https://github.com/shihabal3amri/DiPlay/releases/download/v0.2.18/DiPlay-0.2.18.apk")
        self.assertNotIn("INERT", (output / "build-manifest.json").read_text())

    def test_other_valid_signer_cannot_be_delivered_as_an_update(self):
        with self.assertRaisesRegex(ValueError, "signing certificate does not match"):
            self.verify_fixture(signatures="Signer #1 certificate SHA-256 digest: " + "a" * 64)
        self.assertFalse((self.root / "delivery").exists())

    def test_changed_or_missing_min_sdk_stops_delivery(self):
        for replacement in ("sdkVersion:'35'", ""):
            with self.subTest(replacement=replacement), self.assertRaisesRegex(ValueError, "minimum Android version"):
                self.verify_fixture(badging=self.BADGING.replace("sdkVersion:'25'", replacement))
            self.assertFalse((self.root / "delivery").exists())

    def test_missing_or_different_launcher_stops_delivery(self):
        for badging in (self.BADGING.split("launchable-activity:")[0],
                        self.BADGING.replace("DiPlayActivity", "DiPlayActivityOther")):
            with self.subTest(badging=badging), self.assertRaisesRegex(ValueError, "launcher activity"):
                self.verify_fixture(badging=badging)
            self.assertFalse((self.root / "delivery").exists())

    def test_verification_rejects_mismatched_runtime_asset(self):
        with self.assertRaises(ValueError): self.verify_fixture(mismatch=True)
        self.assertFalse((self.root / "delivery").exists())

    def test_verification_rejects_wrong_commit(self):
        with self.assertRaises(ValueError): self.verify_fixture(commit="0" * 40)
        self.assertFalse((self.root / "delivery").exists())

    def test_verification_rejects_dirty_source(self):
        with self.assertRaises(ValueError): self.verify_fixture(dirty=" M build.gradle.kts")

    def test_verification_rejects_extra_abi(self):
        with self.assertRaises(ValueError): self.verify_fixture(extra=[("lib/x86/libINERT.so", "INERT")])

    def test_verification_rejects_loose_signing_container(self):
        with self.assertRaises(ValueError): self.verify_fixture(extra=[("assets/inert.jks", "INERT NOT A KEYSTORE")])

    def test_enabled_workflow_matches_reviewed_template(self):
        root = Path(__file__).resolve().parents[1]
        template = (root / "docs/templates/owner-release.yml.example").read_text()
        enabled = (root / ".github/workflows/owner-release.yml").read_text()
        self.assertEqual(template.splitlines()[1:], enabled.splitlines()[1:])
        self.assertEqual(enabled.count("workflow_dispatch:"), 1)
        self.assertIn("on:\n  workflow_dispatch:\n", enabled)
        self.assertEqual(enabled.count("default: false"), 2)
        self.assertIn("github.actor == 'xiaoshengwpp'", enabled)
        self.assertIn("github.ref == 'refs/heads/main'", enabled)
        self.assertIn("github.triggering_actor == 'xiaoshengwpp'", enabled)
        self.assertIn(r.LOCK["source_commit"], enabled)
        self.assertIn(r.LOCK["official_apk_url"], enabled)
        for automatic_event in ("push:", "pull_request:", "pull_request_target:", "schedule:", "workflow_run:", "repository_dispatch:"):
            self.assertNotIn(automatic_event, enabled)

    def test_workflow_checks_source_before_sensitive_steps(self):
        text = (Path(__file__).resolve().parents[1] / ".github/workflows/owner-release.yml").read_text()
        self.assertLess(text.index("check-source --source build-source"),
                        text.index("Owner-selected identity import and signed build"))
        self.assertIn("id: verified", text)
        self.assertIn('check-source --source build-source >> "$GITHUB_OUTPUT"', text)
        self.assertIn("owner-DiPlay-${{ steps.verified.outputs.version }}", text)
        self.assertIn("owner-delivery/DiPlay-${{ steps.verified.outputs.version }}.apk", text)
        self.assertIn("retention-days: 1", text)
        self.assertIn("if-no-files-found: error", text)
        self.assertIn("persist-credentials: false", text)
        self.assertNotIn("contents: write", text)
        self.assertNotIn("actions/cache", text)
        self.assertNotIn("source_ref:", text)

    def test_template_is_inactive_and_manual_only(self):
        text = (Path(__file__).resolve().parents[1] / "docs/templates/owner-release.yml.example").read_text()
        self.assertIn("workflow_dispatch:", text)
        self.assertNotIn("  push:", text); self.assertNotIn("  pull_request:", text)
        self.assertIn("github.triggering_actor == 'xiaoshengwpp'", text)
        self.assertIn("contents: read", text)
        self.assertNotIn("contents: write", text)
        self.assertIn(":mobile:assembleRelease", text)
        self.assertNotIn(":mobile:assembleStandaloneRelease", text)


if __name__ == "__main__":
    unittest.main()


