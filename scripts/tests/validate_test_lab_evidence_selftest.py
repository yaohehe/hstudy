#!/usr/bin/env python3
"""Self-test for the Test Lab evidence release gate."""

from pathlib import Path
import copy
import hashlib
import json
import subprocess
import sys
import tempfile
import re
import zipfile

SHA40_FULL = lambda x: bool(re.fullmatch(r"[0-9a-f]{40}", x or ""))

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts" / "validate_test_lab_evidence.py"
COMMIT = "305d49c969cc811dc7be35167647fcd0f544df70"
VCI_ENTRY = "META-INF/version-control-info.textproto"


def make_apk(path: Path, revision: str) -> Path:
    with zipfile.ZipFile(path, "w") as archive:
        archive.writestr("classes.dex", b"synthetic dex")
        archive.writestr(VCI_ENTRY,
                         'repositories {\n  system: GIT\n  local_root_path: "$PROJECT_DIR"\n'
                         '  revision: "%s"\n}\n' % revision)
    return path


def main() -> int:
    with tempfile.TemporaryDirectory(prefix="hstudy-testlab-gate-") as temporary:
        root = Path(temporary)
        apk = make_apk(root / "app.apk", COMMIT)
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
            ("apkSha256", "not-a-sha256"),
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

        # --- plan A: build-commit binding against a real git graph ---
        git_cases(valid, root)

        # --- C1: provenance is the signed version-control-info revision, hash drift is a NOTE ---
        wrong_rev = make_apk(root / "app-wrongrev.apk", "0" * 40)
        def run_with(apk_path):
            manifest.write_text(json.dumps(valid), encoding="utf-8")
            return subprocess.run(
                [sys.executable, str(SCRIPT), "--manifest", str(manifest), "--commit", COMMIT,
                 "--apk", str(apk_path)],
                text=True, capture_output=True, check=False,
            )
        rev_fail = run_with(wrong_rev)
        assert rev_fail.returncode != 0 and "version-control-info revision" in rev_fail.stderr, \
            "mismatched vci revision accepted:\n" + rev_fail.stdout + rev_fail.stderr
        notzip = root / "app-notzip.apk"
        notzip.write_bytes(b"not a zip")
        zip_fail = run_with(notzip)
        assert zip_fail.returncode != 0 and "no signed version-control-info" in zip_fail.stderr, \
            "APK without vci accepted:\n" + zip_fail.stdout + zip_fail.stderr
        drift = copy.deepcopy(valid)
        drift["apkSha256"] = "1" * 64
        manifest.write_text(json.dumps(drift), encoding="utf-8")
        drift_run = subprocess.run(
            [sys.executable, str(SCRIPT), "--manifest", str(manifest), "--commit", COMMIT,
             "--apk", str(apk)], text=True, capture_output=True, check=False,
        )
        assert drift_run.returncode == 0 and "NOTE" in drift_run.stdout, \
            "recorded-hash drift not handled as NOTE:\n" + drift_run.stdout + drift_run.stderr

    print("Test Lab evidence gate self-test: PASS")
    return 0


def git_cases(valid: dict, root: Path) -> None:
    import os

    env = {
        **os.environ,
        "GIT_AUTHOR_NAME": "selftest", "GIT_AUTHOR_EMAIL": "selftest@example.invalid",
        "GIT_COMMITTER_NAME": "selftest", "GIT_COMMITTER_EMAIL": "selftest@example.invalid",
        "GIT_CONFIG_COUNT": "1", "GIT_CONFIG_KEY_0": "commit.gpgsign", "GIT_CONFIG_VALUE_0": "false",
    }

    def git(repo: Path, *args: str) -> str:
        proc = subprocess.run(
            ["git", "-c", "core.autocrlf=false", *args],
            cwd=repo, env=env, check=True, capture_output=True, text=True,
        )
        return proc.stdout.strip()

    repo = root / "repo"
    repo.mkdir()
    git(repo, "init", "-q")
    (repo / "composeApp").mkdir()
    (repo / "composeApp" / "build.gradle.kts").write_text("constants only\n", encoding="utf-8")
    (repo / "docs").mkdir()
    (repo / "docs" / "release-v334.md").write_text("notes\n", encoding="utf-8")
    git(repo, "add", "-A")
    git(repo, "commit", "-q", "-m", "build commit A")
    build_commit = git(repo, "rev-parse", "HEAD")

    def run_against(release_commit: str, manifest_commit: str, tag: str) -> subprocess.CompletedProcess:
        value = copy.deepcopy(valid)
        value["commit"] = manifest_commit
        apk_path = root / f"app-{tag}.apk"
        make_apk(apk_path, release_commit if SHA40_FULL(release_commit) else COMMIT)
        value["apkSha256"] = hashlib.sha256(apk_path.read_bytes()).hexdigest()
        manifest_file = repo / "docs" / "evidence-case.json"
        manifest_file.write_text(json.dumps(value), encoding="utf-8")
        return subprocess.run(
            [sys.executable, str(SCRIPT), "--manifest", str(manifest_file),
             "--commit", release_commit, "--apk", str(apk_path), "--repo", str(repo)],
            text=True, capture_output=True, check=False,
        )

    repo_apk = root / "app.apk"  # keep name referenced below
    (repo / "docs" / "release").mkdir()
    (repo / "docs" / "release" / "test-lab-evidence-v334.json").write_text("placeholder\n", encoding="utf-8")
    git(repo, "add", "-A")
    git(repo, "commit", "-q", "-m", "docs commit D (manifest only delta)")
    docs_commit = git(repo, "rev-parse", "HEAD")

    ok = run_against(docs_commit, build_commit, "ancestor-docs")
    assert ok.returncode == 0, "ancestor + docs-only delta rejected:\n" + ok.stdout + ok.stderr

    (repo / "composeApp" / "build.gradle.kts").write_text("product change after D\n", encoding="utf-8")
    git(repo, "add", "-A")
    git(repo, "commit", "-q", "-m", "E touches non-docs paths")
    product_commit = git(repo, "rev-parse", "HEAD")
    bad_delta = run_against(product_commit, build_commit, "product-delta")
    assert bad_delta.returncode != 0 and "non-docs paths" in bad_delta.stdout + bad_delta.stderr, \
        "non-docs delta accepted:\n" + bad_delta.stdout + bad_delta.stderr

    unknown = run_against(docs_commit, "1" * 40, "unknown")
    assert unknown.returncode != 0 and "not found" in unknown.stdout + unknown.stderr, \
        "unknown build commit accepted:\n" + unknown.stdout + unknown.stderr

    descendant = run_against(build_commit, docs_commit, "descendant")
    assert descendant.returncode != 0 and "not an ancestor" in descendant.stdout + descendant.stderr, \
        "descendant build commit accepted:\n" + descendant.stdout + descendant.stderr

    bogus_release = run_against("not-a-sha", build_commit, "bogus")
    assert bogus_release.returncode != 0 and "release commit" in bogus_release.stdout + bogus_release.stderr, \
        "malformed release commit accepted:\n" + bogus_release.stdout + bogus_release.stderr


if __name__ == "__main__":
    raise SystemExit(main())
