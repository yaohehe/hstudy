#!/usr/bin/env python3
"""Scan every Git blob for credential material without printing matched values."""

from pathlib import Path
import argparse
import re
import subprocess
import sys

PATTERNS = {
    "github_token": re.compile(rb"gh[pousr]_[A-Za-z0-9]{36}"),
    "github_fine_grained_token": re.compile(rb"github_pat_[A-Za-z0-9_]{82}"),
    "aws_access_key": re.compile(rb"(?:AKIA|ASIA)[A-Z0-9]{16}"),
    "stripe_secret_key": re.compile(rb"sk_(?:live|test)_[A-Za-z0-9]{24,}"),
    "slack_token": re.compile(rb"xox[baprs]-[A-Za-z0-9-]{20,}"),
    "private_key": re.compile(rb"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----"),
}


def git_blob_paths(root: Path) -> dict[str, str]:
    result = subprocess.run(
        ["git", "rev-list", "--objects", "--all"], cwd=root, capture_output=True, check=True
    )
    paths = {}
    for line in result.stdout.decode("utf-8", errors="replace").splitlines():
        sha, separator, path = line.partition(" ")
        if separator:
            paths[sha] = path
    return paths


def scan(root: Path) -> tuple[int, list[str]]:
    paths = git_blob_paths(root)
    process = subprocess.Popen(
        ["git", "cat-file", "--batch-all-objects", "--batch"],
        cwd=root,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    assert process.stdout is not None
    findings = []
    blob_count = 0
    while True:
        header = process.stdout.readline()
        if not header:
            break
        fields = header.rstrip(b"\n").split()
        if len(fields) != 3:
            continue
        sha, object_type, size_text = fields
        try:
            size = int(size_text)
        except ValueError:
            continue
        data = process.stdout.read(size)
        process.stdout.read(1)
        if object_type != b"blob":
            continue
        blob_count += 1
        for pattern_name, pattern in PATTERNS.items():
            if pattern.search(data):
                findings.append(f"{pattern_name} | {paths.get(sha.decode(), '<unreachable>')} | {sha.decode()}")
    stderr = process.stderr.read().decode("utf-8", errors="replace") if process.stderr else ""
    code = process.wait()
    if code != 0:
        raise RuntimeError(f"git cat-file failed: {stderr.strip()}")
    return blob_count, findings


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path.cwd())
    args = parser.parse_args()
    try:
        blob_count, findings = scan(args.root)
    except (OSError, subprocess.CalledProcessError, RuntimeError) as error:
        print(f"secret scan error: {error}", file=sys.stderr)
        return 2
    for finding in findings:
        print(finding)
    print(f"Scanned {blob_count} Git blobs; findings: {len(findings)}")
    return 1 if findings else 0


if __name__ == "__main__":
    raise SystemExit(main())
