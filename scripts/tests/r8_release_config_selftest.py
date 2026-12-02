#!/usr/bin/env python3
"""Assert release shrinking is enabled with scoped keep rules."""

from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def main() -> int:
    gradle = (ROOT / "composeApp" / "build.gradle.kts").read_text(encoding="utf-8")
    rules_path = ROOT / "composeApp" / "proguard-rules.pro"
    assert "isMinifyEnabled = true" in gradle, "release minification is disabled"
    assert "isShrinkResources = true" in gradle, "release resource shrinking is disabled"
    assert rules_path.is_file(), "proguard-rules.pro is missing"
    rules = rules_path.read_text(encoding="utf-8")
    assert "-keep class com.hstudy.app.**" not in rules, "blanket application keep rule is forbidden"
    for required in (
        "-keep class androidx.room.**",
        "-keep class kotlinx.serialization.**",
        "-keep class com.hstudy.app.data.backup.BackupHelper$DbBackupEnvelope",
        "-keep class com.google.firebase.**",
    ):
        assert required in rules, f"missing scoped keep rule: {required}"
    print("R8 release config self-test: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
