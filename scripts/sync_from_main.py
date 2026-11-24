#!/usr/bin/env python3
"""Sync non-subscription code changes from the local main RadioLog Pro Android project
into RadioLog Pro Android (Free Version).

Usage:
    python3 scripts/sync_from_main.py [--main-dir PATH] [--apply] [--mark-synced]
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
from pathlib import Path

DEFAULT_MAIN_DIR = Path("/Users/uriboiman/Documents/RadioLog Pro Android")
MARKER_FILE = ".last_synced_main_commit"

# Files that exist solely for billing/subscriptions/paywalls and must never exist in Free Version.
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

# Files owned specifically by the Free Version project that should not be overwritten from main.
FREE_VERSION_OWNED_FILES = {
    "AGENTS.md",
    "scripts/sync_from_main.py",
    "settings.gradle.kts",
    MARKER_FILE,
}

# Build/local/generated directories and files to always ignore when scanning the local main project.
IGNORED_PATH_PREFIXES = (
    ".git/",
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
}

# Files that were intentionally modified in Free Version to strip subscription/billing code.
# Changes in these files are 3-way merged when a base commit is available rather than blindly copied.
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


def run_git(repo: Path, args: list[str], check: bool = True) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", "-C", str(repo), *args],
        text=True,
        capture_output=True,
        check=check,
    )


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


def get_base_commit(main_dir: Path, free_dir: Path) -> str:
    marker = free_dir / MARKER_FILE
    if marker.exists():
        sha = marker.read_text(encoding="utf-8").strip()
        if sha:
            return sha
    res = run_git(main_dir, ["merge-base", "HEAD", "origin/main"], check=False)
    if res.returncode == 0 and res.stdout.strip():
        return res.stdout.strip()
    return run_git(main_dir, ["rev-parse", "HEAD"]).stdout.strip()


def get_changed_files_in_main(main_dir: Path, base_commit: str) -> tuple[set[str], set[str]]:
    """Return (updated_or_added_files, deleted_files) from base_commit to current local working tree."""
    updated: set[str] = set()
    deleted: set[str] = set()

    # Committed changes since base_commit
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

    # Uncommitted & untracked local changes in main_dir
    status_res = run_git(main_dir, ["status", "--porcelain", "-uall"], check=False)
    if status_res.returncode == 0:
        for line in status_res.stdout.splitlines():
            if len(line) < 4:
                continue
            code = line[:2]
            path_part = line[3:]
            if " -> " in path_part:
                old_p, new_p = path_part.split(" -> ", 1)
                deleted.add(old_p.strip())
                updated.add(new_p.strip())
            elif "D" in code:
                deleted.add(path_part.strip())
            else:
                updated.add(path_part.strip())

    # Never report auto-generated release artifacts unless explicitly requested
    updated = {p for p in updated if not is_ignored_relpath(p)}
    deleted = {p for p in deleted if not is_ignored_relpath(p)}
    return updated, deleted


def git_show_file(repo: Path, commit: str, relpath: str) -> bytes | None:
    res = subprocess.run(
        ["git", "-C", str(repo), "show", f"{commit}:{relpath}"],
        capture_output=True,
        check=False,
    )
    if res.returncode != 0:
        return None
    return res.stdout


def merge_three_way(free_file: Path, base_bytes: bytes, main_file: Path) -> tuple[bool, bytes]:
    """Run git merge-file on current free file, base main bytes, and current main file.
    Returns (had_conflict, merged_bytes).
    """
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


def scan_subscription_keywords(free_dir: Path) -> list[str]:
    hits: list[str] = []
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
            for idx, line in enumerate(content.splitlines(), start=1):
                if SUBSCRIPTION_REGEX.search(line):
                    rel = file_path.relative_to(free_dir)
                    hits.append(f"{rel}:{idx}: {line.strip()}")
    return hits


def extract_version_name(gradle_file: Path) -> str | None:
    if not gradle_file.exists():
        return None
    m = re.search(r'versionName\s*=\s*"([^"]+)"', gradle_file.read_text(encoding="utf-8"))
    return m.group(1) if m else None


def main() -> int:
    parser = argparse.ArgumentParser(description="Sync non-subscription updates from local main project.")
    parser.add_argument("--main-dir", type=Path, default=DEFAULT_MAIN_DIR, help="Path to local main project.")
    parser.add_argument(
        "--free-dir",
        type=Path,
        default=Path(__file__).resolve().parent.parent,
        help="Path to Free Version project root.",
    )
    parser.add_argument("--apply", action="store_true", help="Apply non-subscription updates to Free Version.")
    parser.add_argument(
        "--mark-synced",
        action="store_true",
        help=f"Update {MARKER_FILE} to main project's current HEAD commit.",
    )
    args = parser.parse_args()

    main_dir: Path = args.main_dir.resolve()
    free_dir: Path = args.free_dir.resolve()

    if not (main_dir / ".git").exists():
        print(f"ERROR: Main project git repo not found at: {main_dir}", file=sys.stderr)
        return 1

    main_head = run_git(main_dir, ["rev-parse", "HEAD"]).stdout.strip()
    base_commit = get_base_commit(main_dir, free_dir)
    updated_files, deleted_files = get_changed_files_in_main(main_dir, base_commit)

    print(f"Main project : {main_dir} (HEAD={main_head[:8]})")
    print(f"Base commit  : {base_commit[:8]}")
    print(f"Free project : {free_dir}")
    print(f"Mode         : {'APPLY' if args.apply else 'DRY-RUN'}")
    main_ver = extract_version_name(main_dir / "app" / "build.gradle.kts")
    free_ver = extract_version_name(free_dir / "app" / "build.gradle.kts")
    if main_ver:
        base_main_ver = main_ver[:-2] if main_ver.endswith(".1") and main_ver.count(".") >= 3 else main_ver
        expected_free_ver = f"{base_main_ver}.1"
        status_note = "OK" if free_ver == expected_free_ver else f"NEEDS UPDATE (currently {free_ver})"
        print(f"Version rule : main={main_ver} -> expected free versionName={expected_free_ver} [{status_note}]")
    print()

    if not updated_files and not deleted_files:
        print("No file changes detected in main project since base commit.")
    else:
        print(f"Changed files in main since {base_commit[:8]}: {len(updated_files)} updated/added, {len(deleted_files)} deleted")

    conflicts: list[str] = []
    skipped_subscription: list[str] = []
    skipped_owned: list[str] = []
    applied: list[str] = []

    for rel in sorted(deleted_files):
        if is_excluded_subscription_file(rel) or rel in FREE_VERSION_OWNED_FILES:
            continue
        target = free_dir / rel
        if target.exists():
            print(f"[DELETE] {rel}")
            if args.apply:
                target.unlink()
                applied.append(f"DELETE {rel}")

    for rel in sorted(updated_files):
        if is_excluded_subscription_file(rel):
            skipped_subscription.append(rel)
            print(f"[SKIP subscription-only] {rel}")
            continue
        if rel in FREE_VERSION_OWNED_FILES:
            skipped_owned.append(rel)
            print(f"[SKIP free-owned] {rel}")
            continue

        src = main_dir / rel
        dst = free_dir / rel
        if not src.exists() or src.is_dir():
            continue

        if rel in SENSITIVE_MODIFIED_FILES and dst.exists():
            base_bytes = git_show_file(main_dir, base_commit, rel)
            if base_bytes is not None:
                had_conflict, merged_bytes = merge_three_way(dst, base_bytes, src)
                if had_conflict:
                    conflicts.append(rel)
                    print(f"[CONFLICT 3-way merge needed] {rel}")
                else:
                    print(f"[MERGE clean] {rel}")
                if args.apply:
                    dst.parent.mkdir(parents=True, exist_ok=True)
                    dst.write_bytes(merged_bytes)
                    applied.append(f"{'CONFLICT' if had_conflict else 'MERGE'} {rel}")
            else:
                conflicts.append(rel)
                print(f"[REVIEW manual merge needed - no base] {rel}")
        else:
            if dst.exists() and dst.read_bytes() == src.read_bytes():
                continue
            print(f"[COPY] {rel}")
            if args.apply:
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(src, dst)
                applied.append(f"COPY {rel}")

    if args.mark_synced or (args.apply and not conflicts):
        if args.apply or args.mark_synced:
            (free_dir / MARKER_FILE).write_text(main_head + "\n", encoding="utf-8")
            print(f"\nUpdated {MARKER_FILE} -> {main_head}")

    hits = scan_subscription_keywords(free_dir)
    if hits:
        print("\nWARNING: Subscription/billing keywords detected in Free Version:")
        for hit in hits[:50]:
            print(f"  {hit}")
        if len(hits) > 50:
            print(f"  ... and {len(hits) - 50} more")
    else:
        print("\nSubscription keyword scan: CLEAN (0 matches)")

    if conflicts:
        print("\nManual resolution required for:")
        for c in conflicts:
            print(f"  - {c}")
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
