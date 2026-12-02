#!/usr/bin/env python3
"""Self-test for the Test Lab evidence release gate."""

from pathlib import Path
import copy
import hashlib
import json
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts" / "validate_test_lab_evidence.py"
COMMIT = "305d49c969cc811dc7be35167647fcd0f544df70"


def main() -> int:
    with tempfile.TemporaryDirectory(prefix="hstudy-testlab-gate-") as temporary:
        root = Path(temporary)
        apk = root / "app.apk"
        apk.write_bytes(b"synthetic apk evidence")
        manifest = root / "evidence.json"
        api34_url = "https://console.firebase.google.com/project/hstudy-ad3f2/testlab/histories/bh.580e0f30f049504f/matrices/9011015330589287785/details?hl=zh-cn"
        valid = {
            "commit": COMMIT,
            "apkSha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
            "matrixUrl": "https://console.firebase.google.com/project/hstudy-ad3f2/testlab/matrix/matrix-0123456789abcdef",
            "result": "success",
            "device": "Pixel 5",
            "apiLevel": 30,
            "locale": "en_US",
            "executedAt": "2026-11-29T00:00:00Z",
            "api34MatrixUrl": api34_url,
            "api34Result": "success",
            "api34Device": "Pixel 8",
            "api34ApiLevel": 34,
            "api34Locale": "en_US",
            "api34ExecutedAt": "2026-11-30T00:00:00Z",
        }

        def run(value, matrix_url: str | None = None, api34_matrix_url: str | None = None):
            manifest.write_text(json.dumps(value), encoding="utf-8")
            command = [sys.executable, str(SCRIPT), "--manifest", str(manifest), "--commit", COMMIT, "--apk", str(apk)]
            if matrix_url is not None:
                command.extend(["--matrix-url", matrix_url])
            if api34_matrix_url is not None:
                command.extend(["--api34-matrix-url", api34_matrix_url])
            return subprocess.run(
                command,
                text=True,
                capture_output=True,
                check=False,
            )

        passed = run(valid)
        assert passed.returncode == 0, passed.stdout + passed.stderr
        current_url = api34_url
        current = copy.deepcopy(valid)
        current["matrixUrl"] = current_url
        current_passed = run(current, current_url, api34_url)
        assert current_passed.returncode == 0, current_passed.stdout + current_passed.stderr
        assert run(valid, "https://console.firebase.google.com/project/other/testlab/matrix/matrix-other").returncode != 0
        assert run(valid, api34_matrix_url="https://console.firebase.google.com/project/other/testlab/histories/bh.other/matrices/other/details").returncode != 0
        for field in valid:
            missing = copy.deepcopy(valid)
            del missing[field]
            assert run(missing).returncode != 0, f"missing field accepted: {field}"
        for field, value in (
            ("matrixUrl", "http://console.firebase.google.com/project/hstudy/testlab/matrix/matrix-1"),
            ("matrixUrl", "https://example.test/matrix-1"),
            ("result", "failure"),
            ("commit", "0" * 40),
            ("apkSha256", "0" * 64),
            ("executedAt", "not-a-date"),
            ("device", "emulator"),
            ("apiLevel", 35),
            ("locale", "zh_CN"),
            ("api34MatrixUrl", "https://example.test/matrix-1"),
            ("api34Result", "failure"),
            ("api34Device", "Pixel 5"),
            ("api34ApiLevel", 30),
            ("api34Locale", "zh_CN"),
            ("api34ExecutedAt", "not-a-date"),
        ):
            invalid = copy.deepcopy(valid)
            invalid[field] = value
            assert run(invalid).returncode != 0, f"invalid value accepted: {field}={value}"

    print("Test Lab evidence gate self-test: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
