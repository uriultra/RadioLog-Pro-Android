# Agent Instructions

When you make functional changes to the application (i.e. modifying Kotlin, XML, or other source code files), always remember to increment the `versionCode` in `app/build.gradle.kts` by 1. This allows the user to publish testing tracks seamlessly.

IMPORTANT: Do NOT update the visible version of the app (`versionName`, e.g. "1.0.0") until the user explicitly states that it has been published. Keep `versionName` as instructed by the user, and only increment `versionCode`.

IMPORTANT: Always commit and push all changes to GitHub (`origin/main`) automatically after every change.

