#!/usr/bin/env python3
"""Ratchet the iOS (Kotlin/Native) unit-test failures instead of hiding them.

Why a ratchet and not a skip: CI's iOS leg used to compile only, so 42 tests that have never
executed on Kotlin/Native were silently unmeasured. Turning the new test step off again would
restore exactly that blindness; making it strictly green would force a large, unrelated
environment-investigation into the backup-encryption PR. So the step runs the whole suite and
blocks on anything **new**, while the known set is named, counted, and allowed to shrink only.

Same shape as the i18n gate's DISCLOSED_RESIDUALS: registration is required, and a stale
registration fails. A list nobody has to maintain is a list that quietly grows.

Usage:
  python3 scripts/ios_test_ratchet.py [--results DIR] [--known FILE]
Exit 0 = iOS run understood and no new failures.
Exit 1 = new failure, stale allowlist entry, or results that cannot be trusted (missing/empty).
"""

from pathlib import Path
import argparse
import re
import sys
import xml.etree.ElementTree as ET

# The K/N test binary runs without an app container, so these fail on environment assumptions
# (repo-relative files such as src/androidMain/AndroidManifest.xml and composeApp/schemas, plus
# DataStore/Room paths). They are NOT known-good; they are unmeasured on iOS until classified.
DEFAULT_RESULTS = Path("composeApp/build/test-results/iosSimulatorArm64Test")
DEFAULT_KNOWN = Path("scripts/ios_known_failures.txt")


def parse_results(results: Path) -> tuple[int, set[str], set[str]]:
    """Return (total case count, failing ids, passing ids) from JUnit XML files."""
    files = sorted(results.glob("*.xml"))
    if not files:
        raise FileNotFoundError(f"no JUnit XML under {results}")
    total = 0
    failing: set[str] = set()
    passed: set[str] = set()
    for path in files:
        text = path.read_text(encoding="utf-8")
        # 输入是 CI 自己产出的 JUnit XML，但这份判定会决定 CI 绿不绿，所以不做无谓的信任假设：
        # 含 DTD/实体声明的文件直接拒解析（默认 ElementTree 不取外部实体，但仍会展开内部实体）。
        if "<!DOCTYPE" in text or "<!ENTITY" in text:
            raise ValueError(f"{path}: refusing XML with DTD/ENTITY declarations")
        root = ET.fromstring(text)
        for case in root.iter("testcase"):
            classname = case.get("classname") or ""
            # Kotlin/Native 的 JUnit XML 把目标名留在 name 属性里
            # （如 `systemBackupIsDisabled…[iosSimulatorArm64]`）。不剥掉就和
            # scripts/ios_known_failures.txt 里的形式永远对不上——CI 上就是这么把
            # 42 条已登记的失败全读成「新增」的。
            name = re.sub(r"\[[^\]]*\]$", "", case.get("name") or "")
            case_id = f"{classname}.{name}"
            total += 1
            if case.find("failure") is not None or case.find("error") is not None:
                failing.add(case_id)
            elif case.find("skipped") is None:
                passed.add(case_id)
    return total, failing, passed


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--results", type=Path, default=DEFAULT_RESULTS)
    parser.add_argument("--known", type=Path, default=DEFAULT_KNOWN)
    args = parser.parse_args()

    known = {
        line.strip()
        for line in args.known.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.startswith("#")
    }
    try:
        total, failing, passed = parse_results(args.results)
    except (FileNotFoundError, ET.ParseError) as error:
        print(f"FAIL: cannot trust the iOS test results: {error}", file=sys.stderr)
        print("A missing/empty results dir means the task never ran the tests (e.g. compile error), "
              "which must not be reported as success.", file=sys.stderr)
        return 1

    new = sorted(failing - known)
    stale = sorted(c for c in known if c in passed)

    print(f"ios tests: {total} executed, {len(failing)} failed, "
          f"{len(known)} allowlisted")

    if new:
        print(f"FAIL: {len(new)} new iOS test failure(s) not in {args.known}:", file=sys.stderr)
        for case in new:
            print(f"  {case}", file=sys.stderr)
        print("Classify before allowing: an environment assumption (repo-relative path, no app "
              "container) differs from a real iOS defect, and only the first belongs in the list.",
              file=sys.stderr)
        return 1

    if stale:
        print(f"FAIL: {len(stale)} allowlisted test(s) now pass on iOS - shrink the list:",
              file=sys.stderr)
        for case in stale:
            print(f"  {case}", file=sys.stderr)
        return 1

    if failing:
        print(f"OK: iOS failures are exactly the {len(failing)} allowlisted environment cases "
              "(no regression). These remain unmeasured on Kotlin/Native until classified.")
    else:
        print("OK: no iOS test failures at all - the allowlist can be deleted.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
