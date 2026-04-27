-dontwarn org.slf4j.impl.StaticLoggerBinder

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes LineNumberTable
-keepattributes Signature, InnerClasses, EnclosingMethod

# If you keep the line number information, uncomment this to
# hide the original source file name.
-renamesourcefileattribute SourceFile

# 1) Keep the core resource‐descriptor classes
-keep class dev.icerock.moko.resources.desc.** { *; }

-keep class pl.cuyer.rusthub.SharedRes$images { *; }

-keep class com.google.android.gms.oss.licenses.** { *; }

# Temporary mitigation for Crashlytics StackOverflowError in
# com.yandex.mobile.ads.nativeads.YandexNativeAdMapper.setMediaView.
-keep class com.yandex.mobile.ads.nativeads.** { *; }
-keep class com.yandex.mobile.ads.mediation.** { *; }
-keep class com.admob.mobileads.** { *; }

# AdMob mediation adapters (consumer rules usually cover these, but keep
# the SDK entry points to be safe under aggressive shrinking).
-keep class com.facebook.ads.** { *; }
-keep class com.google.ads.mediation.facebook.** { *; }
-keep class com.inmobi.** { *; }
-keep class com.google.ads.mediation.inmobi.** { *; }
-keep class com.vungle.** { *; }
-keep class com.google.ads.mediation.vungle.** { *; }
-dontwarn com.facebook.ads.**
-dontwarn com.inmobi.**
-dontwarn com.vungle.**
