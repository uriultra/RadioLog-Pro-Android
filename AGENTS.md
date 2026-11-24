# Agent Instructions

This repository/project is **RadioLog Pro Android (Free Version)**, maintained on the `free-version` branch (`origin/free-version`).
It must NEVER contain any subscription, billing, RevenueCat, paywall, free-trial, or failsafe code—every feature is completely free and unlocked.

## Version & Git Rules

When you make functional changes to the application (i.e. modifying Kotlin, XML, or other source code files), always remember to increment the `versionCode` in `app/build.gradle.kts` by 1 (within the Free Version's `1000000+` block, e.g. `1000273`, `1000274`, ...). Keeping Free Version `versionCode` in this separate `1000xxx` range prevents collisions with the `main` app (`272+`) when uploading to a separate closed testing track under the same `applicationId` (`com.aistudio.qrolog.xbk1mz`) in Google Play Console.

IMPORTANT: Always set the Free Version's visible `versionName` to the `main` project's `versionName` (`X.X.X`) with `.1` appended at the end (`X.X.X.1`) — for example, when `main` is `"1.0.0"`, the Free Version must be `"1.0.0.1"`; when `main` becomes `"1.0.1"`, the Free Version must become `"1.0.1.1"`. Check `/Users/uriboiman/Documents/RadioLog Pro Android/app/build.gradle.kts` every time you update the code so `versionName` always matches `<main versionName>.1`, and always increment `versionCode` by 1 within the `1000000+` range.

IMPORTANT: Always commit and push all changes to GitHub (`origin/free-version`) automatically after every change. Never push Free Version changes to `origin/main`.

## Syncing Updates from the Main Project

Whenever the user asks to check the latest code of the app and update this project:
1. Inspect `/Users/uriboiman/Documents/RadioLog Pro Android` (both committed changes on `main` and any local uncommitted edits saved there).
2. Run `python3 scripts/sync_from_main.py` (first dry-run, then `--apply` or manually port changes) to bring all latest non-subscription updates into `/Users/uriboiman/Documents/RadioLog Pro Android (Free Version)` while excluding/stripping all subscription, billing, RevenueCat, and paywall code.
3. Verify zero subscription references remain:
   `grep -rn -i -E "billing|premium|subscription|revenuecat|purchases|failsafe|paywall|AppIntegrityChecker|FailsafeStateSigner" app/src/ gradle/ app/build.gradle.kts app/proguard-rules.pro`
4. Increment `versionCode` in `app/build.gradle.kts` by 1 and ensure `versionName` is set to `<main versionName>.1` (`X.X.X.1`, matching `/Users/uriboiman/Documents/RadioLog Pro Android/app/build.gradle.kts` with `.1` appended).
5. Verify unit tests pass (`JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew testDebugUnitTest`).
6. Update `.last_synced_main_commit` if main's HEAD advanced cleanly, then commit and push to `origin/free-version`.
