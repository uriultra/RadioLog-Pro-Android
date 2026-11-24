---
name: free-version-sync
description: >-
  Automatically creates, updates, builds, and pushes the unlocked Free Version of
  RadioLog Pro Android to the `free-version` GitHub branch whenever code updates
  in `main` include changes unrelated to premium payments/billing. Removes all
  payment/subscription code, sets `versionCode` to `"1000" + <main versionCode>`
  (e.g. `1000288`) and `versionName` to `<main versionName>.1` (e.g. `1.0.0.1`),
  and ensures signed APK and AAB artifacts are generated.
---

# Free Version Sync & Release Skill

Use this skill **every time** you update code on `main` (after committing and pushing `main`), **unless** the changes on `main` were strictly about premium payments, subscriptions, billing, RevenueCat, or paywalls.

## When to Run vs. Skip

1. **Skip creating a new Free Version** if every change made to `main` since `.last_synced_main_commit` on `origin/free-version` is **payment-only** (e.g., edits exclusively to `BillingManager.kt`, `SubscriptionFailsafeManager.kt`, RevenueCat logic, paywall UI, subscription expiration/failsafe messages, or `versionCode`-only bumps caused by payment-only fixes). Leave `origin/free-version` untouched.
2. **Create & push a new Free Version** whenever **any** part of the update is unrelated to payments (e.g., logging, UI/UX, ADIF/CSV, QRZ, DX Cluster, network/date-time checks, database, non-billing security, or visible `versionName` updates), or when explicitly asked to rebuild the Free Version from scratch.

---

## Versioning Rules (Mandatory)

Read `versionCode` and `versionName` from `main`'s `app/build.gradle.kts`:

- **`versionCode`:** Prepend `"1000"` to `main`'s `versionCode` -> `1000<mainVersionCode>`
  - Example: `main` `versionCode = 288` -> Free Version `versionCode = 1000288`.
- **`versionName`:** Append `".1"` to `main`'s `versionName` -> `<mainVersionName>.1`
  - Example: `main` `versionName = "1.0.0"` -> Free Version `versionName = "1.0.0.1"`.
  - Example: `main` `versionName = "1.0.1"` -> Free Version `versionName = "1.0.1.1"`.

---

## Step-by-Step Procedure

### 1. Inspect & Stage Free Version Worktree
Run the helper script in dry-run mode first from the `main` repository root to inspect changed files and check whether non-payment changes exist:

```bash
python3 .agents/skills/free-version-sync/scripts/sync_free_version.py --dry-run
```

- If the script reports `RESULT: PAYMENT_ONLY_OR_NO_CHANGES` (and the user did not request a rebuild), **stop** — do not publish a new Free Version.
- Otherwise, prepare an isolated git worktree with all non-payment changes merged (or built fresh from `main` via `--from-scratch`), payment files removed, and `versionCode` / `versionName` stamped:

```bash
# Incremental sync onto origin/free-version:
python3 .agents/skills/free-version-sync/scripts/sync_free_version.py --prepare /tmp/radiolog-free-worktree

# Or full rebuild from scratch directly from main HEAD:
python3 .agents/skills/free-version-sync/scripts/sync_free_version.py --from-scratch /tmp/radiolog-free-worktree
```

### 2. Resolve Any Merge Conflicts & Strip Payment Code
1. If `--prepare` reports 3-way merge conflicts or payment keyword matches, edit the affected files inside `/tmp/radiolog-free-worktree` following [payment-removal-checklist.md](./references/payment-removal-checklist.md):
   - Every feature (DX Cluster, Display & Style themes/colors/animations, QRZ.com integration, unlimited Log Profiles, ADIF/CSV Import & Export) must be **unconditionally unlocked** (`true` / no lock icons / no paywalls).
   - Remove **all** references to `BillingManager`, `SubscriptionFailsafeManager`, RevenueCat (`com.revenuecat.purchases`), Google Play Billing (`com.android.vending.BILLING`), `PremiumUpgradeDialog`, `PremiumLockedContainer`, `AppIntegrityChecker`, and `FailsafeStateSigner`.
2. Re-run the audit check until **0 matches** remain:

```bash
python3 .agents/skills/free-version-sync/scripts/sync_free_version.py --verify-clean /tmp/radiolog-free-worktree
```

### 3. Verify Unit Tests & Release Compilation
Run tests and R8 release minification inside the Free Version worktree:

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew -p /tmp/radiolog-free-worktree testDebugUnitTest compileReleaseKotlin minifyReleaseWithR8
```

### 4. Build/Generate APK & AAB and Push to `origin/free-version`
1. **If local release signing keys are configured** (`KEYSTORE_PATH` / `RELEASE_KEYSTORE_PATH` or `my-upload-key.jks` exists), generate both artifacts locally before committing:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew -p /tmp/radiolog-free-worktree bundleRelease assembleRelease
   mkdir -p /tmp/radiolog-free-worktree/release-aabs /tmp/radiolog-free-worktree/release-apks
   cp /tmp/radiolog-free-worktree/app/build/outputs/bundle/release/app-release.aab /tmp/radiolog-free-worktree/release-aabs/app-release.aab
   cp /tmp/radiolog-free-worktree/app/build/outputs/apk/release/app-release.apk /tmp/radiolog-free-worktree/release-apks/app-release.apk
   ```
2. **Commit and push to `origin/free-version`** (IMPORTANT: commit message must **NOT** start with `"Auto-generate "` so `.github/workflows/build-android.yml` triggers when signing via GitHub Secrets):
   ```bash
   python3 .agents/skills/free-version-sync/scripts/sync_free_version.py \
     --publish /tmp/radiolog-free-worktree \
     --wait-for-artifacts
   ```
   - `--publish` commits the verified Free Version changes, pushes `HEAD:refs/heads/free-version` to `origin`, and when `--wait-for-artifacts` is passed (and local keystore wasn't used), waits for GitHub Actions (`Build Android Artifacts`) to build and commit both `release-aabs/app-release.aab` and `release-apks/app-release.apk` onto `origin/free-version`, then cleans up the temporary worktree.
