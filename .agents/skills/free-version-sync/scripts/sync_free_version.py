#!/usr/bin/env python3
"""Helper script for the `free-version-sync` skill.

Detects whether updates on `main` include non-payment changes, prepares an isolated
git worktree of `origin/free-version` (or rebuilds from scratch from `main` HEAD)
with all payment code stripped and all features unlocked, stamps
`versionCode = 1000<mainVersionCode>` and `versionName = <mainVersionName>.1`,
verifies cleanliness, and pushes to `origin/free-version` (with optional CI APK/AAB wait).
"""

from __future__ import annotations

import argparse
import fnmatch
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

MARKER_FILE = ".last_synced_main_commit"
FREE_BRANCH = "free-version"
COMPANION_FREE_DIR = Path("/Users/uriboiman/Documents/RadioLog Pro Android (Free Version)")

EXCLUDED_PATTERNS = [
    "app/src/main/java/com/example/billing/*",
    "app/src/main/java/com/example/security/AppIntegrityChecker.kt",
    "app/src/main/java/com/example/security/FailsafeStateSigner.kt",
    "app/src/main/java/com/example/ui/components/PremiumLockedContainer.kt",
    "app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt",
    "patch_billing.py",
    "patch_dialog.py",
    "split_dialog.py",
    "check_step.kt",
    "patch_onboard.py",
    "patch_onboard2.py",
    "patch_onboarding2.py",
    "patch_onboarding_final.py",
    "patch_onboarding_title.py",
]

FREE_VERSION_OWNED_FILES = {
    "AGENTS.md",
    "scripts/sync_from_main.py",
    "settings.gradle.kts",
    MARKER_FILE,
}

IGNORED_PATH_PREFIXES = (
    ".git/",
    ".agents/",
    ".agent/",
    ".gradle/",
    ".idea/",
    "app/build/",
    "build/",
    "__pycache__/",
    "release-aabs/",
    "release-apks/",
)

IGNORED_BASENAMES = {
    ".DS_Store",
    ".env",
    "local.properties",
    "debug.keystore",
    "AGENTS.md",
}

SENSITIVE_MODIFIED_FILES = {
    "gradle/libs.versions.toml",
    "app/build.gradle.kts",
    "app/src/main/AndroidManifest.xml",
    "app/proguard-rules.pro",
    "app/src/main/res/xml/backup_rules.xml",
    "app/src/main/res/xml/data_extraction_rules.xml",
    "app/src/main/java/com/example/RadioLogApp.kt",
    "app/src/main/java/com/example/MainActivity.kt",
    "app/src/main/java/com/example/data/AppSettings.kt",
    "app/src/main/java/com/example/data/AppSettingsDao.kt",
    "app/src/main/java/com/example/data/AppDatabase.kt",
    "app/src/main/java/com/example/data/QsoRepository.kt",
    "app/src/main/java/com/example/ui/QsoViewModel.kt",
    "app/src/main/java/com/example/ui/components/AutomaticDateTimeDialog.kt",
    "app/src/main/java/com/example/ui/screens/DxClusterScreen.kt",
    "app/src/main/java/com/example/ui/screens/OnboardingScreen.kt",
    "app/src/main/java/com/example/ui/screens/QsoEditScreen.kt",
    "app/src/main/java/com/example/ui/screens/QsoListScreen.kt",
    "app/src/main/java/com/example/ui/screens/SettingsScreen.kt",
    "app/src/test/java/com/example/ExampleRobolectricTest.kt",
    "app/src/test/java/com/example/SecurityAuditRegressionTest.kt",
    "app/src/test/java/com/example/SettingsScreenTest.kt",
}

SUBSCRIPTION_REGEX = re.compile(
    r"billing|premium|subscription|revenuecat|purchases|failsafe|paywall|AppIntegrityChecker|FailsafeStateSigner",
    re.IGNORECASE,
)

CONFLICT_MARKER_REGEX = re.compile(r"^(<<<<<<<|=======|>>>>>>>)(\s|$)")


def run_git(repo: Path, args: list[str], check: bool = True) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", "-C", str(repo), *args],
        text=True,
        capture_output=True,
        check=check,
    )


def git_show_bytes(repo: Path, rev_path: str) -> bytes | None:
    res = subprocess.run(
        ["git", "-C", str(repo), "show", rev_path],
        capture_output=True,
        check=False,
    )
    return res.stdout if res.returncode == 0 else None


def is_ignored_relpath(relpath: str) -> bool:
    norm = relpath.replace("\\", "/")
    if norm.startswith(IGNORED_PATH_PREFIXES):
        return True
    if Path(norm).name in IGNORED_BASENAMES:
        return True
    return False


def is_excluded_subscription_file(relpath: str) -> bool:
    norm = relpath.replace("\\", "/")
    return any(fnmatch.fnmatch(norm, pat) for pat in EXCLUDED_PATTERNS)


def parse_gradle_versions(content: str) -> tuple[int, str]:
    code_match = re.search(r"versionCode\s*=\s*(\d+)", content)
    name_match = re.search(r'versionName\s*=\s*"([^"]+)"', content)
    if not code_match or not name_match:
        raise RuntimeError("Could not parse versionCode / versionName from app/build.gradle.kts")
    return int(code_match.group(1)), name_match.group(1)


def compute_free_versions(main_code: int, main_name: str) -> tuple[int, str]:
    base_name = main_name[:-2] if main_name.endswith(".1") and main_name.count(".") >= 3 else main_name
    return int(f"1000{main_code}"), f"{base_name}.1"


def stamp_gradle_versions(gradle_file: Path, free_code: int, free_name: str) -> None:
    text = gradle_file.read_text(encoding="utf-8")
    text, n1 = re.subn(r"versionCode\s*=\s*\d+", f"versionCode = {free_code}", text, count=1)
    text, n2 = re.subn(r'versionName\s*=\s*"[^"]+"', f'versionName = "{free_name}"', text, count=1)
    if n1 == 0 or n2 == 0:
        raise RuntimeError(f"Failed to stamp versionCode/versionName in {gradle_file}")
    gradle_file.write_text(text, encoding="utf-8")


def get_changed_files(main_dir: Path, base_commit: str) -> tuple[set[str], set[str]]:
    updated: set[str] = set()
    deleted: set[str] = set()
    diff_res = run_git(main_dir, ["diff", "--name-status", f"{base_commit}..HEAD"], check=False)
    if diff_res.returncode == 0:
        for line in diff_res.stdout.splitlines():
            if not line.strip():
                continue
            parts = line.split("\t")
            status = parts[0]
            if status.startswith("R") and len(parts) >= 3:
                deleted.add(parts[1])
                updated.add(parts[2])
            elif status == "D" and len(parts) >= 2:
                deleted.add(parts[1])
            elif len(parts) >= 2:
                updated.add(parts[1])
    updated = {p for p in updated if not is_ignored_relpath(p)}
    deleted = {p for p in deleted if not is_ignored_relpath(p)}
    return updated, deleted


def file_diff_has_non_payment_changes(main_dir: Path, base_commit: str, relpath: str) -> bool:
    if is_excluded_subscription_file(relpath) or relpath in FREE_VERSION_OWNED_FILES:
        return False

    diff_res = run_git(main_dir, ["diff", "-U0", f"{base_commit}..HEAD", "--", relpath], check=False)
    if diff_res.returncode != 0:
        return True

    changed_lines: list[str] = []
    for line in diff_res.stdout.splitlines():
        if line.startswith(("+++", "---", "@@")):
            continue
        if line.startswith(("+", "-")):
            body = line[1:].strip()
            if body:
                changed_lines.append(body)

    if not changed_lines:
        return False

    if relpath == "app/build.gradle.kts":
        # Ignore pure versionCode bumps or billing/revenuecat dependency lines;
        # versionName changes or other build config changes DO trigger a new Free Version.
        meaningful = [
            ln for ln in changed_lines
            if not re.fullmatch(r"versionCode\s*=\s*\d+", ln)
            and not SUBSCRIPTION_REGEX.search(ln)
        ]
        return len(meaningful) > 0

    non_payment_lines = [ln for ln in changed_lines if not SUBSCRIPTION_REGEX.search(ln)]
    return len(non_payment_lines) > 0


def merge_three_way(free_file: Path, base_bytes: bytes, main_file: Path) -> tuple[bool, bytes]:
    with tempfile.TemporaryDirectory() as tmpdir:
        tmp = Path(tmpdir)
        cur_copy = tmp / "free"
        base_copy = tmp / "base"
        other_copy = tmp / "main"
        cur_copy.write_bytes(free_file.read_bytes())
        base_copy.write_bytes(base_bytes)
        other_copy.write_bytes(main_file.read_bytes())
        res = subprocess.run(
            [
                "git",
                "merge-file",
                "-p",
                "-L",
                "free-version",
                "-L",
                "main-base",
                "-L",
                "main-latest",
                str(cur_copy),
                str(base_copy),
                str(other_copy),
            ],
            capture_output=True,
            check=False,
        )
        return res.returncode != 0, res.stdout


def scan_worktree_issues(free_dir: Path) -> tuple[list[str], list[str], list[str]]:
    excluded_present: list[str] = []
    for rel in [p.relative_to(free_dir).as_posix() for p in free_dir.rglob("*") if p.is_file()]:
        if is_ignored_relpath(rel):
            continue
        if is_excluded_subscription_file(rel):
            excluded_present.append(rel)

    keyword_hits: list[str] = []
    conflict_hits: list[str] = []
    targets = [
        free_dir / "app" / "src",
        free_dir / "gradle",
        free_dir / "app" / "build.gradle.kts",
        free_dir / "app" / "proguard-rules.pro",
    ]
    for target in targets:
        if not target.exists():
            continue
        files = [target] if target.is_file() else [p for p in target.rglob("*") if p.is_file()]
        for file_path in files:
            try:
                content = file_path.read_text(encoding="utf-8")
            except UnicodeDecodeError:
                continue
            rel = file_path.relative_to(free_dir).as_posix()
            for idx, line in enumerate(content.splitlines(), start=1):
                if CONFLICT_MARKER_REGEX.search(line):
                    conflict_hits.append(f"{rel}:{idx}: {line.strip()}")
                if SUBSCRIPTION_REGEX.search(line):
                    keyword_hits.append(f"{rel}:{idx}: {line.strip()}")

    return sorted(excluded_present), conflict_hits, keyword_hits


def inspect_state(main_dir: Path) -> dict[str, object]:
    run_git(main_dir, ["fetch", "origin", FREE_BRANCH, "main"], check=False)
    main_head = run_git(main_dir, ["rev-parse", "HEAD"]).stdout.strip()

    marker_bytes = git_show_bytes(main_dir, f"origin/{FREE_BRANCH}:{MARKER_FILE}")
    if marker_bytes:
        base_commit = marker_bytes.decode("utf-8").strip()
    else:
        mb = run_git(main_dir, ["merge-base", "HEAD", f"origin/{FREE_BRANCH}"], check=False)
        base_commit = mb.stdout.strip() if mb.returncode == 0 and mb.stdout.strip() else main_head

    # Ensure base_commit exists locally; if commit was rebased away, fall back to merge-base or HEAD~1
    cat_res = run_git(main_dir, ["cat-file", "-e", f"{base_commit}^{{commit}}"], check=False)
    if cat_res.returncode != 0:
        mb = run_git(main_dir, ["merge-base", "HEAD", f"origin/{FREE_BRANCH}"], check=False)
        base_commit = mb.stdout.strip() if mb.returncode == 0 and mb.stdout.strip() else main_head

    main_gradle = (main_dir / "app" / "build.gradle.kts").read_text(encoding="utf-8")
    main_code, main_name = parse_gradle_versions(main_gradle)
    free_code, free_name = compute_free_versions(main_code, main_name)

    updated, deleted = get_changed_files(main_dir, base_commit)
    non_payment_files: list[str] = []
    payment_only_files: list[str] = []

    for rel in sorted(updated | deleted):
        if rel in deleted and not is_excluded_subscription_file(rel) and rel not in FREE_VERSION_OWNED_FILES:
            non_payment_files.append(f"DELETE:{rel}")
        elif file_diff_has_non_payment_changes(main_dir, base_commit, rel):
            non_payment_files.append(rel)
        else:
            payment_only_files.append(rel)

    return {
        "main_head": main_head,
        "base_commit": base_commit,
        "main_code": main_code,
        "main_name": main_name,
        "free_code": free_code,
        "free_name": free_name,
        "updated": updated,
        "deleted": deleted,
        "non_payment_files": non_payment_files,
        "payment_only_files": payment_only_files,
    }


def cmd_dry_run(main_dir: Path) -> int:
    state = inspect_state(main_dir)
    print(f"Main HEAD            : {state['main_head']}")
    print(f"Last synced commit   : {state['base_commit']}")
    print(f"Main version         : {state['main_name']} ({state['main_code']})")
    print(f"Target Free version  : {state['free_name']} ({state['free_code']})")
    print(f"Payment-only files   : {len(state['payment_only_files'])}")
    for f in state["payment_only_files"]:
        print(f"  [payment/skip] {f}")
    print(f"Non-payment files    : {len(state['non_payment_files'])}")
    for f in state["non_payment_files"]:
        print(f"  [non-payment]  {f}")
    print()
    if state["non_payment_files"]:
        print("RESULT: NON_PAYMENT_CHANGES_DETECTED")
    else:
        print("RESULT: PAYMENT_ONLY_OR_NO_CHANGES")
    return 0


def cmd_prepare(main_dir: Path, worktree_dir: Path) -> int:
    state = inspect_state(main_dir)
    base_commit = str(state["base_commit"])
    main_head = str(state["main_head"])
    free_code = int(state["free_code"])
    free_name = str(state["free_name"])
    updated: set[str] = state["updated"]  # type: ignore[assignment]
    deleted: set[str] = state["deleted"]  # type: ignore[assignment]

    if worktree_dir.exists():
        run_git(main_dir, ["worktree", "remove", "--force", str(worktree_dir)], check=False)
        if worktree_dir.exists():
            shutil.rmtree(worktree_dir)
    run_git(main_dir, ["worktree", "prune"], check=False)
    run_git(main_dir, ["worktree", "add", "--detach", str(worktree_dir), f"origin/{FREE_BRANCH}"])

    # Copy gitignored local SDK / env files so Gradle can run inside the worktree
    for local_cfg in ("local.properties", ".env"):
        src_cfg = main_dir / local_cfg
        if src_cfg.exists():
            shutil.copy2(src_cfg, worktree_dir / local_cfg)

    conflicts: list[str] = []
    for rel in sorted(deleted):
        if is_excluded_subscription_file(rel) or rel in FREE_VERSION_OWNED_FILES:
            continue
        target = worktree_dir / rel
        if target.exists():
            target.unlink()
            print(f"[DELETE] {rel}")

    for rel in sorted(updated):
        if is_excluded_subscription_file(rel) or rel in FREE_VERSION_OWNED_FILES or rel == "app/build.gradle.kts" and not file_diff_has_non_payment_changes(main_dir, base_commit, rel):
            continue
        src = main_dir / rel
        dst = worktree_dir / rel
        if not src.exists() or src.is_dir():
            continue

        if rel in SENSITIVE_MODIFIED_FILES and dst.exists():
            base_bytes = git_show_bytes(main_dir, f"{base_commit}:{rel}")
            if base_bytes is not None:
                had_conflict, merged_bytes = merge_three_way(dst, base_bytes, src)
                dst.parent.mkdir(parents=True, exist_ok=True)
                dst.write_bytes(merged_bytes)
                if had_conflict:
                    conflicts.append(rel)
                    print(f"[CONFLICT] {rel}")
                else:
                    print(f"[MERGED]   {rel}")
            else:
                conflicts.append(rel)
                print(f"[MANUAL]   {rel} (no base revision)")
        else:
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(src, dst)
            print(f"[COPIED]   {rel}")

    # Remove any excluded files that might have crept in
    for rel in [p.relative_to(worktree_dir).as_posix() for p in worktree_dir.rglob("*") if p.is_file()]:
        if not is_ignored_relpath(rel) and is_excluded_subscription_file(rel):
            (worktree_dir / rel).unlink()

    stamp_gradle_versions(worktree_dir / "app" / "build.gradle.kts", free_code, free_name)
    (worktree_dir / MARKER_FILE).write_text(main_head + "\n", encoding="utf-8")

    print(f"\nPrepared Free Version worktree at: {worktree_dir}")
    print(f"Stamped version: versionName={free_name}, versionCode={free_code}")
    return cmd_verify_clean(main_dir, worktree_dir) if not conflicts else 2


def cmd_from_scratch(main_dir: Path, worktree_dir: Path) -> int:
    """Build the Free Version worktree from scratch starting from main HEAD."""
    state = inspect_state(main_dir)
    base_commit = str(state["base_commit"])
    main_head = str(state["main_head"])
    free_code = int(state["free_code"])
    free_name = str(state["free_name"])

    if worktree_dir.exists():
        run_git(main_dir, ["worktree", "remove", "--force", str(worktree_dir)], check=False)
        if worktree_dir.exists():
            shutil.rmtree(worktree_dir)
    run_git(main_dir, ["worktree", "prune"], check=False)
    # Start directly from main HEAD
    run_git(main_dir, ["worktree", "add", "--detach", str(worktree_dir), "HEAD"])

    # Remove main-only .agents directory from the Free Version tree
    for main_only_dir in (".agents", ".agent"):
        d = worktree_dir / main_only_dir
        if d.exists():
            shutil.rmtree(d)

    # Remove all payment/billing/paywall files and dirs
    for rel in [p.relative_to(worktree_dir).as_posix() for p in worktree_dir.rglob("*") if p.is_file()]:
        if not rel.startswith(".git/") and is_excluded_subscription_file(rel):
            (worktree_dir / rel).unlink()
            print(f"[STRIPPED FILE] {rel}")
    billing_dir = worktree_dir / "app/src/main/java/com/example/billing"
    if billing_dir.exists():
        shutil.rmtree(billing_dir)

    # Transform all sensitive modified files by 3-way merging main HEAD with the payment-free delta
    conflicts: list[str] = []
    for rel in sorted(SENSITIVE_MODIFIED_FILES):
        dst = worktree_dir / rel
        if not dst.exists():
            continue
        free_bytes = git_show_bytes(main_dir, f"origin/{FREE_BRANCH}:{rel}")
        base_bytes = git_show_bytes(main_dir, f"{base_commit}:{rel}")
        if free_bytes is None:
            continue
        if base_bytes is not None:
            with tempfile.TemporaryDirectory() as tmpdir:
                free_tmp = Path(tmpdir) / "free_ref"
                free_tmp.write_bytes(free_bytes)
                had_conflict, merged_bytes = merge_three_way(free_tmp, base_bytes, dst)
            dst.write_bytes(merged_bytes)
            if had_conflict:
                conflicts.append(rel)
                print(f"[CONFLICT]      {rel}")
            else:
                print(f"[TRANSFORMED]   {rel}")
        else:
            dst.write_bytes(free_bytes)
            print(f"[TRANSFORMED]   {rel}")

    # Restore Free Version owned metadata files (AGENTS.md, settings.gradle.kts, scripts/sync_from_main.py)
    # and keep existing Free Version release artifacts until CI/local build replaces them
    for owned in (*FREE_VERSION_OWNED_FILES, "release-aabs/app-release.aab", "release-apks/app-release.apk"):
        if owned == MARKER_FILE:
            continue
        owned_bytes = git_show_bytes(main_dir, f"origin/{FREE_BRANCH}:{owned}")
        if owned_bytes is not None:
            out = worktree_dir / owned
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(owned_bytes)

    # Reparent onto origin/free-version so publishing is a clean fast-forward commit
    run_git(worktree_dir, ["reset", "--soft", f"origin/{FREE_BRANCH}"])

    # Copy gitignored local SDK / env files so Gradle can run inside the worktree
    for local_cfg in ("local.properties", ".env"):
        src_cfg = main_dir / local_cfg
        if src_cfg.exists():
            shutil.copy2(src_cfg, worktree_dir / local_cfg)

    stamp_gradle_versions(worktree_dir / "app" / "build.gradle.kts", free_code, free_name)
    (worktree_dir / MARKER_FILE).write_text(main_head + "\n", encoding="utf-8")

    print(f"\nBuilt Free Version worktree FROM SCRATCH at: {worktree_dir}")
    print(f"Stamped version: versionName={free_name}, versionCode={free_code}")
    return cmd_verify_clean(main_dir, worktree_dir) if not conflicts else 2


def cmd_verify_clean(main_dir: Path, worktree_dir: Path) -> int:
    main_code, main_name = parse_gradle_versions((main_dir / "app" / "build.gradle.kts").read_text(encoding="utf-8"))
    expected_code, expected_name = compute_free_versions(main_code, main_name)
    actual_code, actual_name = parse_gradle_versions((worktree_dir / "app" / "build.gradle.kts").read_text(encoding="utf-8"))

    excluded_present, conflict_hits, keyword_hits = scan_worktree_issues(worktree_dir)
    ok = True

    if (actual_code, actual_name) != (expected_code, expected_name):
        print(
            f"ERROR: Free Version gradle mismatch: got {actual_name} ({actual_code}), "
            f"expected {expected_name} ({expected_code})"
        )
        ok = False

    if not (worktree_dir / ".github" / "workflows" / "build-android.yml").exists():
        print("ERROR: Missing .github/workflows/build-android.yml (required to generate APK & AAB)")
        ok = False

    if excluded_present:
        print("ERROR: Excluded payment files present:")
        for item in excluded_present:
            print(f"  {item}")
        ok = False

    if conflict_hits:
        print("ERROR: Unresolved conflict markers:")
        for item in conflict_hits[:30]:
            print(f"  {item}")
        ok = False

    if keyword_hits:
        print("ERROR: Payment/subscription references remaining in Free Version:")
        for item in keyword_hits[:50]:
            print(f"  {item}")
        ok = False

    if ok:
        print(f"VERIFY CLEAN: OK (0 payment matches, version={actual_name} / {actual_code})")
        return 0
    return 1


def wait_for_ci_artifacts(main_dir: Path, pushed_sha: str, timeout_sec: int = 600) -> bool:
    print(f"Waiting up to {timeout_sec}s for GitHub Actions to generate & commit APK and AAB on origin/{FREE_BRANCH}...")
    deadline = time.time() + timeout_sec
    while time.time() < deadline:
        time.sleep(15)
        ls_res = run_git(main_dir, ["ls-remote", "origin", f"refs/heads/{FREE_BRANCH}"], check=False)
        if ls_res.returncode != 0 or not ls_res.stdout.strip():
            continue
        remote_sha = ls_res.stdout.split()[0]
        if remote_sha != pushed_sha:
            run_git(main_dir, ["fetch", "origin", FREE_BRANCH], check=False)
            msg = run_git(main_dir, ["log", "-1", "--pretty=%s", f"origin/{FREE_BRANCH}"], check=False).stdout.strip()
            has_aab = git_show_bytes(main_dir, f"origin/{FREE_BRANCH}:release-aabs/app-release.aab") is not None
            has_apk = git_show_bytes(main_dir, f"origin/{FREE_BRANCH}:release-apks/app-release.apk") is not None
            print(f"Detected new commit on origin/{FREE_BRANCH}: {remote_sha[:8]} ({msg})")
            if has_aab and has_apk:
                print("Verified both release-aabs/app-release.aab and release-apks/app-release.apk on origin/free-version!")
                return True
    print("WARNING: Timed out waiting for CI artifact commit; check GitHub Actions tab.", file=sys.stderr)
    return False


def cmd_publish(main_dir: Path, worktree_dir: Path, wait_artifacts: bool) -> int:
    if cmd_verify_clean(main_dir, worktree_dir) != 0:
        print("Aborting publish: worktree failed cleanliness verification.", file=sys.stderr)
        return 1

    main_code, main_name = parse_gradle_versions((main_dir / "app" / "build.gradle.kts").read_text(encoding="utf-8"))
    free_code, free_name = compute_free_versions(main_code, main_name)

    # Remove copied untracked local config files before git add -A
    for local_cfg in ("local.properties", ".env"):
        cfg = worktree_dir / local_cfg
        if cfg.exists():
            status = run_git(worktree_dir, ["ls-files", local_cfg], check=False).stdout.strip()
            if not status:
                cfg.unlink()

    run_git(worktree_dir, ["add", "-A"])
    diff_cached = run_git(worktree_dir, ["diff", "--cached", "--quiet"], check=False)
    if diff_cached.returncode == 0:
        print("No changes to commit in Free Version worktree.")
    else:
        commit_msg = f"Sync Free Version with main v{main_code} ({free_name} / {free_code})"
        run_git(worktree_dir, ["commit", "-m", commit_msg])
        pushed_sha = run_git(worktree_dir, ["rev-parse", "HEAD"]).stdout.strip()
        run_git(worktree_dir, ["push", "origin", f"HEAD:refs/heads/{FREE_BRANCH}"])
        print(f"Pushed {pushed_sha[:8]} -> origin/{FREE_BRANCH} ({commit_msg})")

        if wait_artifacts:
            wait_for_ci_artifacts(main_dir, pushed_sha)

    run_git(main_dir, ["worktree", "remove", "--force", str(worktree_dir)], check=False)
    run_git(main_dir, ["worktree", "prune"], check=False)

    # Keep companion local Free Version checkout fast-forwarded if present and clean
    if (COMPANION_FREE_DIR / ".git").exists():
        st = run_git(COMPANION_FREE_DIR, ["status", "--porcelain"], check=False)
        br = run_git(COMPANION_FREE_DIR, ["branch", "--show-current"], check=False)
        if st.returncode == 0 and not st.stdout.strip() and br.stdout.strip() == FREE_BRANCH:
            run_git(COMPANION_FREE_DIR, ["pull", "--ff-only", "origin", FREE_BRANCH], check=False)

    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Manage RadioLog Pro Free Version sync & release.")
    parser.add_argument(
        "--main-dir",
        type=Path,
        default=Path(__file__).resolve().parents[4],
        help="Path to main RadioLog Pro Android repository.",
    )
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--dry-run", action="store_true", help="Inspect main changes and report whether sync is needed.")
    group.add_argument("--prepare", type=Path, metavar="WORKTREE_DIR", help="Prepare Free Version worktree incrementally.")
    group.add_argument("--from-scratch", type=Path, metavar="WORKTREE_DIR", help="Build Free Version worktree from scratch from main HEAD.")
    group.add_argument("--verify-clean", type=Path, metavar="WORKTREE_DIR", help="Verify zero payment code and version.")
    group.add_argument("--publish", type=Path, metavar="WORKTREE_DIR", help="Commit, push to origin/free-version, and clean up.")
    parser.add_argument("--wait-for-artifacts", action="store_true", help="Wait for GitHub Actions to commit APK & AAB.")
    args = parser.parse_args()

    main_dir = args.main_dir.resolve()
    if args.dry_run:
        return cmd_dry_run(main_dir)
    if args.prepare:
        return cmd_prepare(main_dir, args.prepare.resolve())
    if args.from_scratch:
        return cmd_from_scratch(main_dir, args.from_scratch.resolve())
    if args.verify_clean:
        return cmd_verify_clean(main_dir, args.verify_clean.resolve())
    if args.publish:
        return cmd_publish(main_dir, args.publish.resolve(), args.wait_for_artifacts)
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
