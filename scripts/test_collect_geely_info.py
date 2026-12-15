"""Exercise the macOS-compatible shell collector against a local, synthetic adb."""
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().with_name("collect_geely_info.sh")
CAR = "TEST_CAR"
APP = "io.github.xiaoshengwpp.diplay.geely"
BUILD = "rb-geely-idc20_oneos_kx11-a3-sop_bosch_dev_2026.12.3"
MOCK_ADB = r"""#!/bin/sh
echo "$*" >> "$HOME/calls"
if [ "$1" = devices ]; then
    echo 'List of devices attached'
    printf '%b\n' "$DEVICES"
    exit 0
fi
[ "$1" = -s ] || exit 2
shift 2
case "$*" in
    get-state) echo "$STATE" ;;
    'shell getprop ro.product.model') echo "$MODEL" ;;
    'shell getprop ro.build.display.id') echo "$DISPLAY_BUILD" ;;
    'shell getprop ro.build.version.incremental') echo "$INCREMENTAL" ;;
    'shell getprop ro.build.version.sdk') echo "$SDK" ;;
    'shell getprop ro.product.cpu.abilist') echo "$ABIS" ;;
    'shell getprop')
        echo '[persist.vendor.ihuid]: [PRIVATE-A]'
        echo '[vendor.car.XDSN]: [PRIVATE-B]'
        echo '[ro.serialno]: [PRIVATE-C]'
        echo "[ro.product.model]: [$MODEL]"
        echo "[ro.product.cpu.abilist]: [$ABIS]"
        echo "[ro.build.version.incremental]: [$INCREMENTAL]" ;;
    'shell wm size') printf 'Physical size: 1920x720\r\nOverride size: 1280x480\r\n' ;;
    'shell dumpsys display') printf '%b\r\n' "$SCREENS" 'Display 1: XDSN=PRIVATE-D' ;;
    'shell dumpsys audio') echo '01-01 09:10:11 I Audio: IHUID=PRIVATE-E XDSN: PRIVATE-F' ;;
    'shell pm list packages -u io.github.xiaoshengwpp.diplay.geely')
        printf '%b\r\n' "$PACKAGES"
        exit "$PM_EXIT" ;;
    'shell wm density'|'shell dumpsys '*|'shell pm list packages -f'|'shell service list') : ;;
    *) echo "Unexpected adb call: $*" >> "$HOME/errors"; exit 2 ;;
esac
"""


class CollectorTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.base = Path(temp.name)
        self.output = self.base / "capture"
        self.calls = self.base / "calls"
        adb = self.base / "adb"
        adb.write_text(MOCK_ADB, encoding="utf-8")
        adb.chmod(0o700)

    def run_collector(self, *args, status=0, answers="", **overrides):
        env = dict(os.environ, HOME=str(self.base), PATH=f"{self.base}:{os.environ['PATH']}",
                   LC_ALL="C.UTF-8", ANDROID_SERIAL="", DEVICES=CAR + "\tdevice", STATE="device",
                   MODEL="KX11-A3", DISPLAY_BUILD="other", INCREMENTAL=BUILD,
                   SDK="30", ABIS="arm64-v8a,armeabi-v7a", SCREENS="Logical Displays: size=3",
                   PACKAGES="", PM_EXIT="0")
        env.update(overrides)
        self.calls.write_text("")
        result = subprocess.run(
            ["bash", str(SCRIPT), *args, "--out", str(self.output)],
            input=answers, text=True, capture_output=True, timeout=12, env=env,
        )
        self.assertEqual(result.returncode, status, result.stdout + result.stderr)
        self.assertFalse((self.base / "errors").exists(), self.calls.read_text())
        return result.stdout + result.stderr

    def test_minimal_check_only_reads_target_and_writes_no_files(self):
        text = self.run_collector("--check", "--serial", CAR, DEVICES="phone\tdevice\n" + CAR + "\tdevice")
        self.assertIn("DiPlay-Geely（2025 款吉利星越 L） 安装前检查", text)
        self.assertIn("版本与已记录", text)
        self.assertIn("系统版本满足", text)
        self.assertIn("架构匹配", text)
        self.assertIn("1920x720", text)
        self.assertIn("逻辑屏幕数 3", text)
        self.assertNotIn("1280x480", text)
        for value in (CAR, BUILD, "PRIVATE-", "phone"):
            self.assertNotIn(value, text)
        self.assertFalse(self.output.exists())
        self.assertEqual(self.calls.read_text().splitlines(), [f"-s {CAR} {cmd}" for cmd in (
            "get-state", "shell getprop ro.product.model", "shell getprop ro.build.display.id",
            "shell getprop ro.build.version.incremental", "shell getprop ro.build.version.sdk",
            "shell getprop ro.product.cpu.abilist", "shell pm list packages -u " + APP,
            "shell wm size", "shell dumpsys display")])

    def test_exact_build_or_only_a_model_hint(self):
        matched = self.run_collector("--check", INCREMENTAL="", DISPLAY_BUILD=BUILD.upper(), MODEL="unknown")
        self.assertIn("版本与已记录", matched)
        text = self.run_collector("--check", INCREMENTAL=BUILD + "_other", MODEL="QTI KX11_A2")
        self.assertIn("具体版本待确认", text)
        self.assertNotIn("版本与已记录", text)

    def test_a3_model_and_conflicting_a2_are_distinguished(self):
        self.assertIn("KX11-A3", self.run_collector("--check", MODEL="KX11_A3", INCREMENTAL=""))
        other = self.run_collector("--check", MODEL="KX11_A2", INCREMENTAL=BUILD)
        self.assertIn("与目标 A3 不同", other)
        self.assertNotIn("版本与已记录", other)

    def test_unidentified_automatic_target_stops_before_package_lookup(self):
        self.run_collector("--check", MODEL="Phone", INCREMENTAL="", status=1)
        self.assertNotIn("list packages", self.calls.read_text())
        self.assertNotIn("dumpsys", self.calls.read_text())
        self.assertFalse(self.output.exists())

    def test_sdk_and_abi_limits_are_independent(self):
        text = self.run_collector("--check", SDK="24", ABIS="x86")
        self.assertIn("低于最低要求", text)
        self.assertIn("架构不匹配", text)
        text = self.run_collector("--check", SDK="25", ABIS="x86,armeabi-v7a")
        self.assertIn("满足最低要求", text)
        self.assertIn("架构匹配", text)
        text = self.run_collector("--check", SDK="", ABIS="")
        self.assertIn("系统版本未知", text)
        self.assertIn("架构未知", text)

    def test_unrecognized_display_report_does_not_guess_a_screen_count(self):
        text = self.run_collector("--check", SCREENS="Permission Denial")
        self.assertIn("逻辑屏幕数 未知", text)
        self.assertNotIn("PRIVATE-", text)

    def test_existing_package_or_data_is_distinct_from_debug_variant(self):
        text = self.run_collector("--check", PACKAGES=f"package:{APP}.hudtest\npackage:{APP}")
        self.assertIn("发现吉利版应用或保留数据", text)
        text = self.run_collector("--check", PACKAGES=f"package:{APP}.hudtest")
        self.assertIn("未查到同名应用记录", text)

    def test_failed_package_query_never_implies_absence(self):
        for pm_exit, output in (("1", ""), ("0", "Permission Denial")):
            text = self.run_collector("--check", PM_EXIT=pm_exit, PACKAGES=output)
            self.assertIn("无法确认", text)
            self.assertNotIn("未查到同名应用", text)

    def test_unattended_modes_do_not_pick_first_device(self):
        for mode in ("--quick", "--check"):
            for state in ("device", "unauthorized", "offline"):
                text = self.run_collector(mode, DEVICES=f"phone\tdevice\n{CAR}\t{state}", status=1)
                self.assertIn("--serial", text)
                self.assertEqual(self.calls.read_text().splitlines(), ["devices"])
                self.assertFalse(self.output.exists())

    def test_no_device_or_authorization_does_not_collect(self):
        for devices in ("", f"{CAR}\tunauthorized", f"{CAR}\toffline"):
            self.run_collector("--check", DEVICES=devices, status=1)
            self.assertEqual(self.calls.read_text().splitlines(), ["devices"])
        self.run_collector("--check", "--serial", CAR, STATE="offline", status=1)
        self.assertEqual(self.calls.read_text().splitlines(), [f"-s {CAR} get-state"])
        self.assertFalse(self.output.exists())

    def test_interactive_selection_uses_only_the_chosen_device(self):
        devices = f"phone\tdevice\n{CAR}\tdevice"
        self.run_collector(DEVICES=devices, answers="\nq\n")
        self.assertFalse(self.output.exists())
        self.run_collector(DEVICES=devices, answers="\n2\n\n\n\nn\nn\n")
        reads = [s for s in self.calls.read_text().splitlines() if s.endswith(" shell getprop")]
        self.assertEqual(reads, [f"-s {CAR} shell getprop"])

    def check_redaction(self, **options):
        self.run_collector("--quick", **options)
        raw = self.output / "raw_unredacted"
        self.assertIn("PRIVATE-A", (raw / "getprop.txt").read_text())
        self.assertIn("PRIVATE-E", (raw / "dumpsys_audio.txt").read_text())
        with tarfile.open(next(self.output.glob("geely_info_shareable_*.tar.gz"))) as archive:
            for entry in archive:
                self.assertEqual(Path(entry.name).parts[0], "shareable_redacted")
                if entry.isfile():
                    data = archive.extractfile(entry).read()
                    self.assertNotIn(b"PRIVATE-", data, entry.name)
        summary = (self.output / "shareable_redacted/SUMMARY.txt").read_text()
        self.assertIn("ro.product.cpu.abilist=arm64-v8a,armeabi-v7a", summary)
        self.assertIn("ro.build.version.incremental=" + BUILD, summary)

    def test_single_device_mac_and_shareable_archive(self):
        self.check_redaction()

    def test_fallback_redaction_without_python(self):
        for command in "bash date sed grep tr awk wc head cat mkdir basename tar gzip".split():
            (self.base / command).symlink_to(shutil.which(command))
        self.check_redaction(PATH=str(self.base))


if __name__ == "__main__":
    unittest.main()
