#!/usr/bin/env python3
"""Validate that Test Lab evidence belongs to the exact release APK and commit."""

from pathlib import Path
from urllib.parse import urlparse
from datetime import datetime
import argparse
import hashlib
import json
import re
import sys

REQUIRED_FIELDS = {
    "commit", "apkSha256", "matrixUrl", "result", "device", "apiLevel", "locale", "executedAt",
    "api34MatrixUrl", "api34Result", "api34Device", "api34ApiLevel", "api34Locale", "api34ExecutedAt",
}


def validate(
    manifest: Path,
    expected_commit: str,
    apk: Path,
    expected_matrix_url: str | None = None,
    expected_api34_matrix_url: str | None = None,
) -> list[str]:
    errors = []
    try:
        data = json.loads(manifest.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"manifest unreadable: {error}"]
    if not isinstance(data, dict):
        return ["manifest must be a JSON object"]
    missing = sorted(REQUIRED_FIELDS - data.keys())
    if missing:
        errors.append("missing fields: " + ", ".join(missing))

    commit = data.get("commit")
    if not isinstance(commit, str) or not re.fullmatch(r"[0-9a-f]{40}", commit):
        errors.append("commit must be a full lowercase SHA-1")
    elif commit != expected_commit:
        errors.append("commit does not match release commit")

    expected_hash = None
    if apk.is_file():
        digest = hashlib.sha256()
        with apk.open("rb") as stream:
            for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                digest.update(chunk)
        expected_hash = digest.hexdigest()
    if expected_hash is None:
        errors.append("APK does not exist")
    elif data.get("apkSha256") != expected_hash:
        errors.append("APK SHA-256 does not match evidence")

    matrix_url = data.get("matrixUrl")
    parsed = urlparse(matrix_url) if isinstance(matrix_url, str) else None
    if parsed is None or parsed.scheme != "https" or parsed.hostname != "console.firebase.google.com":
        errors.append("matrixUrl must be an HTTPS Firebase console URL")
    elif not re.search(
        r"/testlab/(?:matrix/matrix-[A-Za-z0-9_-]+|histories/[^/]+/matrices/[A-Za-z0-9_-]+)",
        parsed.path,
    ):
        errors.append("matrixUrl does not identify a Test Lab matrix")
    elif expected_matrix_url is not None and matrix_url != expected_matrix_url:
        errors.append("matrixUrl does not match TEST_LAB_EVIDENCE_URL")

    api34_matrix_url = data.get("api34MatrixUrl")
    parsed_api34 = urlparse(api34_matrix_url) if isinstance(api34_matrix_url, str) else None
    if parsed_api34 is None or parsed_api34.scheme != "https" or parsed_api34.hostname != "console.firebase.google.com":
        errors.append("api34MatrixUrl must be an HTTPS Firebase console URL")
    elif not re.search(
        r"/testlab/(?:matrix/matrix-[A-Za-z0-9_-]+|histories/[^/]+/matrices/[A-Za-z0-9_-]+)",
        parsed_api34.path,
    ):
        errors.append("api34MatrixUrl does not identify a Test Lab matrix")
    elif expected_api34_matrix_url is not None and api34_matrix_url != expected_api34_matrix_url:
        errors.append("api34MatrixUrl does not match TEST_LAB_API34_EVIDENCE_URL")

    if data.get("result") != "success":
        errors.append("Test Lab result must be success")
    if data.get("device") != "Pixel 5":
        errors.append("required device is Pixel 5")
    if data.get("apiLevel") != 30:
        errors.append("required API level is 30")
    if data.get("locale") != "en_US":
        errors.append("required locale is en_US")
    if data.get("api34Result") != "success":
        errors.append("API 34 Test Lab result must be success")
    if data.get("api34Device") != "Pixel 8":
        errors.append("required API 34 device is Pixel 8")
    if data.get("api34ApiLevel") != 34:
        errors.append("required API 34 level is 34")
    if data.get("api34Locale") != "en_US":
        errors.append("required API 34 locale is en_US")
    for field in ("executedAt", "api34ExecutedAt"):
        executed_at = data.get(field)
        try:
            parsed_time = datetime.fromisoformat(executed_at.replace("Z", "+00:00"))
            if parsed_time.tzinfo is None:
                errors.append(f"{field} must include a timezone")
        except (AttributeError, ValueError):
            errors.append(f"{field} must be an ISO-8601 timestamp")
    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--manifest", required=True, type=Path)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--matrix-url")
    parser.add_argument("--api34-matrix-url")
    args = parser.parse_args()
    errors = validate(args.manifest, args.commit, args.apk, args.matrix_url, args.api34_matrix_url)
    if errors:
        for error in errors:
            print(f"FAIL: {error}", file=sys.stderr)
        return 1
    print("Test Lab evidence gate: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
