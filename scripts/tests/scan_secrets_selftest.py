#!/usr/bin/env python3
"""Self-test for full-history secret scanning, including unreachable blobs."""

from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts" / "scan_secrets.py"
SYNTHETIC_GITHUB_TOKEN = "ghp_" + "A" * 36
SYNTHETIC_AWS_KEY = "AKIA" + "B" * 16


def git(root: Path, *args: str, input_text: str | None = None) -> str:
    return subprocess.run(
        ["git", *args], cwd=root, input=input_text, text=True, capture_output=True, check=True
    ).stdout


def main() -> int:
    with tempfile.TemporaryDirectory(prefix="hstudy-secret-scan-") as temporary:
        root = Path(temporary)
        git(root, "init", "-q")
        git(root, "config", "user.email", "selftest@example.invalid")
        git(root, "config", "user.name", "Self Test")
        (root / "tracked.txt").write_text("token=" + SYNTHETIC_GITHUB_TOKEN + "\n", encoding="utf-8")
        git(root, "add", "tracked.txt")
        git(root, "commit", "-qm", "synthetic secret fixture")
        unreachable_sha = git(root, "hash-object", "-w", "--stdin", input_text=SYNTHETIC_AWS_KEY).strip()

        result = subprocess.run(
            [sys.executable, str(SCRIPT), "--root", str(root)], text=True, capture_output=True, check=False
        )
        assert result.returncode != 0, "synthetic secrets were accepted"
        assert "tracked.txt" in result.stdout, result.stdout + result.stderr
        assert unreachable_sha in result.stdout, "unreachable blob was not scanned"
        assert SYNTHETIC_GITHUB_TOKEN not in result.stdout, "scanner leaked a matched value"
        assert SYNTHETIC_AWS_KEY not in result.stdout, "scanner leaked a matched value"

        git(root, "rm", "-q", "tracked.txt")
        git(root, "commit", "-qm", "remove tracked fixture")
        result = subprocess.run(
            [sys.executable, str(SCRIPT), "--root", str(root)], text=True, capture_output=True, check=False
        )
        assert result.returncode != 0, "full-history scan ignored the removed blob"

    print("secret scan self-test: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
