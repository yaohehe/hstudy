#!/usr/bin/env python3
"""Host driver for the v3.3.6 instrumented permission matrix.

Why this exists on the host side: *revoking* a capability kills the process holding
it. Measured on an API 35 emulator, 2026-12-10:

    pm revoke <pkg> android.permission.POST_NOTIFICATIONS
      -> ActivityManager: Killing <pid>:com.hstudy.app (adj 0): permissions revoked
    appops set <pkg> SCHEDULE_EXACT_ALARM deny
      -> ActivityManager: Killing <pid>:com.hstudy.app (adj 0): schedule_exact_alarm revoked

The instrumented process *is* the app process, so PermissionMatrixTest cannot move
either capability out of the granted state itself; it would only ever produce
`INSTRUMENTATION_RESULT: shortMsg=Process crashed.` with an empty crash buffer. Every
state is therefore set by this driver while the app is force-stopped, and each leg is
a separate `am instrument` invocation that passes the expected state as an
instrumentation argument for the test to verify.

Firebase Test Lab has no adb step between install and run, so it can only execute the
`unspecified` leg. That leg is still worth having: measured here, AndroidJUnitRunner
1.6.2 grants nothing automatically, so a Test Lab run exercises notifications-denied
plus exact-alarms-denied, which is the realistic degraded state for targetSdk 34.

Usage:
    python scripts/permission_matrix.py --serial emulator-5554
    python scripts/permission_matrix.py --serial <serial> --apk <app.apk> --test-apk <test.apk>
"""

from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

TEST_CLASS = "com.hstudy.app.platform.PermissionMatrixTest"
ESCALATION_CLASS = "com.hstudy.app.platform.PermissionMatrixEscalationTest"
TARGET_PKG = "com.hstudy.app"
RUNNER = "com.hstudy.app.test/androidx.test.runner.AndroidJUnitRunner"
POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"

RESULT_RE = re.compile(r"^(OK \(\d+ tests\)|FAILURES!!!|Tests run: \d+.*|INSTRUMENTATION_RESULT.*)$", re.M)

# (leg, `pm` action for POST_NOTIFICATIONS, -e notificationState,
#  `appops` mode for SCHEDULE_EXACT_ALARM, -e exactAlarmState)
LEGS: list[tuple[str, str | None, str | None, str | None, str | None]] = [
    ("notif=granted  exact=allow", "grant", "granted", "allow", "allow"),
    ("notif=granted  exact=deny", "grant", "granted", "deny", "deny"),
    ("notif=denied   exact=allow", "revoke", "denied", "allow", "allow"),
    ("notif=denied   exact=deny", "revoke", "denied", "deny", "deny"),
    ("device-default (no args)", None, None, None, None),
]

ADB_PATH = "adb"


def find_adb() -> str:
    for name in ("adb", "adb.exe"):
        found = shutil.which(name)
        if found:
            return found
    # Windows SDK layout: adb.exe lives in platform-tools, which is often not on PATH.
    for env in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        home = os.environ.get(env)
        if not home:
            continue
        for exe in ("adb.exe", "adb"):
            candidate = Path(home) / "platform-tools" / exe
            if candidate.is_file():
                return str(candidate)
    raise SystemExit("adb not found on PATH nor under $ANDROID_HOME/platform-tools")


def run(cmd: list[str]) -> subprocess.CompletedProcess[str]:
    return subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")


def adb(serial: str | None, *args: str) -> subprocess.CompletedProcess[str]:
    cmd = [ADB_PATH] + (["-s", serial] if serial else []) + list(args)
    return run(cmd)


def resolve(repo_root: Path, value: str | None, default: str) -> Path:
    path = Path(value) if value else repo_root / default
    if not path.is_file():
        raise SystemExit(f"APK not found: {path}")
    return path


def observed_states(serial: str | None) -> tuple[str, str]:
    """Read the device's own view of both capabilities, so a leg can never claim a state it did not get."""
    dump = adb(serial, "shell", "dumpsys", "package", TARGET_PKG).stdout
    appops = adb(serial, "shell", "appops", "get", TARGET_PKG, "SCHEDULE_EXACT_ALARM").stdout
    notif = re.search(r"POST_NOTIFICATIONS: granted=(true|false)", dump)
    exact = re.search(r"SCHEDULE_EXACT_ALARM:\s*(allow|deny|ignore|default|allow_raw)", appops)
    granted = {"true": "granted", "false": "denied"}.get(notif.group(1)) if notif else "unknown"
    return (
        granted,
        (exact.group(1) if exact else "unknown"),
    )


def instrument(serial: str | None, extra: dict[str, str]) -> tuple[bool, str]:
    cmd = ["shell", "am", "instrument", "-w", "-e", f"class {TEST_CLASS}"]
    for key, value in extra.items():
        cmd += ["-e", f"{key} {value}"]
    cmd.append(RUNNER)
    proc = adb(serial, *cmd)
    out = proc.stdout + proc.stderr
    summary = "\n".join(RESULT_RE.findall(out)) or out.strip()[-400:]
    ok = bool(re.search(r"^OK \(\d+ tests\)$", out, re.M)) and proc.returncode == 0
    return ok, summary


def reset_to_install_default(serial: str | None) -> None:
    """Emulate a fresh install so each escalation mode starts from the same device default."""
    adb(serial, "shell", "am", "force-stop", TARGET_PKG)
    adb(serial, "shell", "pm", "clear", TARGET_PKG)
    adb(serial, "shell", "appops", "set", TARGET_PKG, "SCHEDULE_EXACT_ALARM", "default")


def run_escalation(serial: str | None, mode: str) -> tuple[bool, str]:
    """Run the Test Lab-shaped legs: the test class raises state itself, grant direction only."""
    reset_to_install_default(serial)
    cmd = ["shell", "am", "instrument", "-w", "-e", f"class {ESCALATION_CLASS}", "-e", f"mode {mode}", RUNNER]
    proc = adb(serial, *cmd)
    out = proc.stdout + proc.stderr
    summary = "\n".join(RESULT_RE.findall(out)) or out.strip()[-400:]
    ok = bool(re.search(r"^OK \(\d+ tests\)$", out, re.M)) and proc.returncode == 0
    return ok, summary


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", default=None, help="adb serial (omit when a single device is attached)")
    parser.add_argument("--apk", default=None, help="debug app APK; defaults to composeApp/build/outputs/apk/debug")
    parser.add_argument("--test-apk", default=None, help="debug androidTest APK")
    parser.add_argument("--no-install", action="store_true", help="skip installing both APKs")
    parser.add_argument(
        "--escalation",
        action="store_true",
        help="run the Test Lab-shaped legs instead: PermissionMatrixEscalationTest raises state itself "
             "(grant direction only), once with mode=chain and once with mode=notifOnly",
    )
    ns = parser.parse_args()

    global ADB_PATH
    ADB_PATH = find_adb()
    if adb(ns.serial, "get-state").stdout.strip() != "device":
        raise SystemExit("no device visible to adb; boot an emulator or connect a device")

    if not ns.no_install:
        app = resolve(repo_root, ns.apk, "composeApp/build/outputs/apk/debug/HStudy-v3.3.6-debug.apk")
        test = resolve(
            repo_root, ns.test_apk,
            "composeApp/build/outputs/apk/androidTest/debug/HStudy-v3.3.6-debug-androidTest.apk",
        )
        for apk in (app, test):
            proc = adb(ns.serial, "install", "-r", str(apk))
            if proc.returncode != 0:
                raise SystemExit(f"install failed for {apk}: {proc.stdout}{proc.stderr}")

    if ns.escalation:
        escalated: list[tuple[str, str, str]] = []
        for mode in ("chain", "notifOnly"):
            ok, summary = run_escalation(ns.serial, mode)
            escalated.append((mode, "PASS" if ok else "FAIL", summary))
        print("\n=== escalation legs (what Test Lab can run) ===")
        for mode, verdict, summary in escalated:
            print(f"[{verdict}] mode={mode}\n    {summary.replace(chr(10), chr(10) + '    ')}")
        return 0 if all(v == "PASS" for _, v, _ in escalated) else 1

    results: list[tuple[str, str, str]] = []
    for name, notif_action, notif_state, exact_mode, exact_state in LEGS:
        # Set everything while the app is stopped: a live process would be killed by the revoke.
        adb(ns.serial, "shell", "am", "force-stop", TARGET_PKG)
        problems: list[str] = []
        if notif_action:
            proc = adb(ns.serial, "shell", "pm", notif_action, TARGET_PKG, POST_NOTIFICATIONS)
            text = (proc.stdout + proc.stderr).strip()
            if proc.returncode != 0 or "Exception" in text or "Error" in text:
                problems.append(f"pm {notif_action}: {text or proc.returncode}")
        if exact_mode:
            proc = adb(ns.serial, "shell", "appops", "set", TARGET_PKG, "SCHEDULE_EXACT_ALARM", exact_mode)
            text = (proc.stdout + proc.stderr).strip()
            if proc.returncode != 0 or "Exception" in text or "Error" in text:
                problems.append(f"appops set {exact_mode}: {text or proc.returncode}")

        observed_notif, observed_exact = observed_states(ns.serial)
        if problems:
            results.append((name, "SKIP", "; ".join(problems)))
            continue
        if notif_state and observed_notif != notif_state:
            results.append((name, "SKIP", f"device reports notif={observed_notif}, not {notif_state}"))
            continue
        if exact_state and observed_exact != exact_state:
            results.append((name, "SKIP", f"device reports exact={observed_exact}, not {exact_state}"))
            continue

        extra: dict[str, str] = {}
        if notif_state:
            extra["notificationState"] = notif_state
        if exact_state:
            extra["exactAlarmState"] = exact_state
        ok, summary = instrument(ns.serial, extra)
        results.append((name, "PASS" if ok else "FAIL", f"device notif={observed_notif} exact={observed_exact}\n{summary}"))

    print("\n=== permission matrix ===")
    for name, verdict, summary in results:
        print(f"[{verdict}] {name}\n    {summary.replace(chr(10), chr(10) + '    ')}")
    executed = sum(1 for _, verdict, _ in results if verdict in ("PASS", "FAIL"))
    skipped = len(results) - executed
    print(f"\n{executed}/{len(results)} legs executed" + (f"; {skipped} skipped by the device itself" if skipped else ""))
    if any(verdict == "FAIL" for _, verdict, _ in results):
        return 1
    if all(verdict == "SKIP" for _, verdict, _ in results):
        print("no leg actually executed")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
