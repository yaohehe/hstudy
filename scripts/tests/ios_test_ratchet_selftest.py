#!/usr/bin/env python3
"""Self-test for scripts/ios_test_ratchet.py.

The ratchet decides whether CI is green, so "it ran without erroring" is not evidence. These
fixtures prove all three branches actually fire: a new failure blocks, a stale allowlist entry
blocks, and an empty/missing results dir blocks (the case that would otherwise turn a crashed
test task into a silent pass).
"""

from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
SCRIPT = HERE.parent / "ios_test_ratchet.py"

XML_OK = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="S" tests="{total}" failures="{failed}" errors="0" skipped="0">
{cases}
</testsuite>
"""

# Kotlin/Native 的 JUnit XML 在 name 属性里带目标后缀；这里刻意保留它，
# 因为「带后缀的 XML 要能匹配不带后缀的名单」正是 CI 上踩过的那个坑。
CASE_PASS = '  <testcase classname="com.hstudy.app.a.B" name="{n}[iosSimulatorArm64]" time="0.1"/>'
CASE_FAIL = ('  <testcase classname="com.hstudy.app.a.B" name="{n}[iosSimulatorArm64]" '
             'time="0.1"><failure type="AssertionError">x</failure></testcase>')


def run(results: Path, known: Path) -> tuple[int, str]:
    proc = subprocess.run(
        [sys.executable, str(SCRIPT), "--results", str(results), "--known", str(known)],
        capture_output=True, text=True,
    )
    return proc.returncode, proc.stdout + proc.stderr


def write_results(root: Path, failing: list[str], passing: list[str]) -> Path:
    results = root / "results"
    results.mkdir(parents=True, exist_ok=True)
    cases = "".join(CASE_FAIL.format(n=n) for n in failing) + "".join(CASE_PASS.format(n=n) for n in passing)
    (results / "TEST-S.xml").write_text(
        XML_OK.format(total=len(failing) + len(passing), failed=len(failing), cases=cases), encoding="utf-8")
    return results


def main() -> int:
    failures: list[str] = []

    def expect(name: str, want: int, args_path: Path, known: Path) -> None:
        code, out = run(args_path, known)
        if code != want:
            failures.append(f"{name}: exit {code}, wanted {want}\n{out}")
        else:
            print(f"  ok  {name}")

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)

        known = root / "known.txt"
        known.write_text("com.hstudy.app.a.B.knownOne\n", encoding="utf-8")

        # 1. only allowlisted failures -> pass
        expect("allowlisted-only passes", 0,
               write_results(root / "a", ["knownOne"], ["other"]), known)

        # 2. a new failure -> block
        results = write_results(root / "b", ["knownOne", "brandNew"], ["other"])
        code, out = run(results, known)
        if code == 0 or "brandNew" not in out:
            failures.append(f"new failure did not block or was not named (exit {code})\n{out}")
        else:
            print("  ok  new failure blocks and is named")

        # 3. allowlisted entry that now passes -> stale -> block
        results = write_results(root / "c", [], ["knownOne", "other"])
        code, out = run(results, known)
        if code == 0 or "shrink" not in out:
            failures.append(f"stale allowlist did not block (exit {code})\n{out}")
        else:
            print("  ok  stale allowlist blocks (list must shrink)")

        # 4. empty results dir -> block, never a silent pass
        empty = root / "d" / "results"
        empty.mkdir(parents=True)
        code, out = run(empty, known)
        if code == 0:
            failures.append("missing JUnit XML reported success")
        else:
            print("  ok  missing results block (crash is not a pass)")

        # 5. DTD-bearing XML -> refuse to parse
        results = write_results(root / "e", ["knownOne"], [])
        payload = (results / "TEST-S.xml").read_text(encoding="utf-8")
        (results / "TEST-S.xml").write_text(
            payload.replace("<?xml version=\"1.0\" encoding=\"UTF-8\"?>",
                            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                            "<!DOCTYPE r [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"),
            encoding="utf-8")
        code, out = run(results, known)
        if code == 0:
            failures.append("DTD-bearing XML was accepted")
        else:
            print("  ok  DTD-bearing XML refused")

    # 6. the real allowlist file must stay consistent with its own rule
    real_known = HERE.parent / "ios_known_failures.txt"
    ids = [l.strip() for l in real_known.read_text(encoding="utf-8").splitlines()
           if l.strip() and not l.startswith("#")]
    if any(".security." in i for i in ids):
        failures.append("crypto tests must never be allowlisted")
    else:
        print(f"  ok  shipped allowlist has {len(ids)} ids and no crypto entries")

    # 7. replay the actual CI situation: every allowlisted id failing, with the K/N
    #    [iosSimulatorArm64] name suffix present. This is the regression that mattered -
    #    without suffix stripping the ratchet read all 42 known failures as new and blocked
    #    a run that should have passed.
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        results = root / "results"
        results.mkdir()
        grouped: dict[str, list[str]] = {}
        for case_id in ids:
            cls, method = case_id.rsplit(".", 1)
            grouped.setdefault(cls, []).append(method)
        for cls, methods in grouped.items():
            cases = "".join(
                f'  <testcase classname="{cls}" name="{m}[iosSimulatorArm64]" time="0.1">'
                f'<failure type="AssertionError">x</failure></testcase>' for m in methods
            )
            (results / f"TEST-{cls}.xml").write_text(
                XML_OK.format(total=len(methods), failed=len(methods), cases=cases), encoding="utf-8")
        replay_known = root / "known.txt"
        replay_known.write_text("\n".join(ids), encoding="utf-8")
        code, out = run(results, replay_known)
        if code != 0:
            failures.append(f"CI replay blocked although all {len(ids)} ids are allowlisted:\n{out}")
        else:
            print(f"  ok  CI replay: {len(ids)} suffixed allowlisted failures pass")

    print("ios_test_ratchet self-test: %d failure(s)" % len(failures))
    for failure in failures:
        print("FAIL " + failure)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
