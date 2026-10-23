# Agent Instructions

When you make functional changes to the application (i.e. modifying Kotlin, XML, or other source code files), always remember to increment the `versionCode` in `app/build.gradle.kts` by 1. This allows the user to publish testing tracks seamlessly.

IMPORTANT: You must also bump the third digit of the `versionName` by 1 every time (e.g. from "1.0.0" to "1.0.1").
