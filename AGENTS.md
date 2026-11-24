# Agent Instructions

When you make functional changes to the application (i.e. modifying Kotlin, XML, or other source code files), always remember to increment the `versionCode` in `app/build.gradle.kts` by 1. This allows the user to publish testing tracks seamlessly.

IMPORTANT: Do NOT update the visible version of the app (`versionName`, e.g. "1.0.0") until the user explicitly states that it has been published. Keep `versionName` as instructed by the user, and only increment `versionCode`.

IMPORTANT: Always commit and push all changes to GitHub (`origin/main`) automatically after every change.

IMPORTANT: Every time you update code on `main` (and the update includes any changes unrelated to premium payments/billing/subscriptions), ALWAYS activate and follow the `free-version-sync` skill (`.agents/skills/free-version-sync/SKILL.md`) right after pushing `main` to build/verify and push the unlocked, payment-free version (`versionCode = "1000" + <main versionCode>`, `versionName = "<main versionName>.1"`, with APK and AAB generated) to `origin/free-version`. If an update to `main` is strictly about premium payments/subscriptions, skip creating a new Free Version.

