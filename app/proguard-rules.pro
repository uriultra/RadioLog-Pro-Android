# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep line numbers for debugging crash stack traces
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep class com.example.data.AppDatabase_Impl { *; }
-keep class com.example.data.*_Impl { *; }
-dontwarn androidx.room.**

# Google Play Services / Play Core
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.play.**

# Google Play Billing Library & RevenueCat
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.android.billingclient.api.**
-keep class com.revenuecat.purchases.** { *; }
-dontwarn com.revenuecat.purchases.**

# OkHttp optional platform providers
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# Coroutines
-dontwarn kotlinx.coroutines.**
