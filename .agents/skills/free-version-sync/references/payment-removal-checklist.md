# Free Version Payment Removal Checklist

The `free-version` branch must be 100% unlocked with **zero** payment, subscription, billing, free-trial, RevenueCat, or billing-failsafe code.

## 1. Files That Must Never Exist on `free-version`
- `app/src/main/java/com/example/billing/**` (`BillingManager.kt`, `SubscriptionFailsafeManager.kt`, `TimeChangeReceiver.kt`)
- `app/src/main/java/com/example/security/AppIntegrityChecker.kt`
- `app/src/main/java/com/example/security/FailsafeStateSigner.kt`
- `app/src/main/java/com/example/ui/components/PremiumLockedContainer.kt`
- `app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt`

## 2. Build, Manifest & Config Rules
- **`gradle/libs.versions.toml` & `app/build.gradle.kts`:**
  - Do not include `revenuecat-purchases` (`com.revenuecat.purchases:purchases`).
  - Keep `.github/workflows/build-android.yml` intact so GitHub Actions builds and commits signed `release-aabs/app-release.aab` and `release-apks/app-release.apk`.
  - Set `versionCode = 1000<mainVersionCode>` (e.g. `1000288`) and `versionName = "<mainVersionName>.1"` (e.g. `"1.0.0.1"`).
- **`app/src/main/AndroidManifest.xml`:**
  - Remove `<uses-permission android:name="com.android.vending.BILLING" />`.
  - Remove `TimeChangeReceiver` `<receiver>` registration.
- **`app/proguard-rules.pro`, `backup_rules.xml`, `data_extraction_rules.xml`:**
  - Remove RevenueCat / billing ProGuard rules and `subscription_failsafe_prefs.xml` / `com_revenuecat_purchases_preferences.xml` backup rules (keep `secure_qrz_credentials.xml` excluded).

## 3. App & UI Rules (Everything Always Unlocked)
- **`RadioLogApp.kt`:** Initialize `SecureCredentialsStore.init(this)` only; no RevenueCat `Purchases.configure`.
- **`AppSettings.kt` / `AppDatabase.kt` / `AppSettingsDao.kt` / `QsoRepository.kt`:** No `isPremium` field or premium status DAO methods; unlimited log profiles and QRZ API keys allowed for all profiles.
- **`MainActivity.kt`:**
  - Themes, primary colors, and animations read directly from `settings` without any premium check.
  - Keep non-payment system checks (e.g., `NetworkMonitor` once-per-disconnect offline notice, `AutomaticDateTimeDialog` online check via `Settings.Global.AUTO_TIME`, `AppUpdateChecker`, `PolicyUpdateChecker`).
  - Do not reference `SubscriptionFailsafeManager`, `BillingManager`, or `Purchases`.
- **`OnboardingScreen.kt`:** Complete onboarding directly after accepting Privacy Policy & Terms (no paywall step).
- **`QsoListScreen.kt`, `DxClusterScreen.kt`, `QsoEditScreen.kt`, `SettingsScreen.kt`:**
  - DX Cluster tab, Display & Style settings, QRZ.com integration, Log Profiles, and ADIF/CSV Import & Export are directly accessible without lock icons, upgrade dialogs, or "Premium Subscription" menu items.

## 4. Cleanliness Audit Regex
Zero lines in `app/src/`, `gradle/`, `app/build.gradle.kts`, `app/proguard-rules.pro`, or `app/src/main/AndroidManifest.xml` may match:
```text
billing|premium|subscription|revenuecat|purchases|failsafe|paywall|AppIntegrityChecker|FailsafeStateSigner
```
(Case-insensitive.)
