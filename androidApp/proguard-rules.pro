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

-dontwarn com.facebook.infer.annotation.Nullsafe
-dontwarn com.facebook.infer.annotation.Nullsafe$Mode

-keep class com.facebook.ads.** { *; }

# ---------------------------------------------------------------------------
# Google Mobile Ads (Next-Gen + legacy compat shim used by mediation adapters)
# ---------------------------------------------------------------------------
# The Next-Gen SDK (com.google.android.libraries.ads.mobile.sdk) ships its own
# copy of the legacy `com.google.android.gms.ads.mediation.*` API for backward
# compatibility with third-party adapters. Mediation mappers (e.g. Yandex,
# Meta, InMobi, Vungle) extend abstract classes from that compat layer and are
# instantiated reflectively by the SDK. R8 must not rewrite these or any of
# their methods, otherwise it can produce self-referential overrides that
# blow the stack on the first ad load (StackOverflowError on
# YandexNativeAdMapper.setMediaView observed in the field).
-keep class com.google.android.libraries.ads.mobile.sdk.** { *; }
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.gms.ads.mediation.** { *; }
-keep public class * extends com.google.android.gms.ads.mediation.Adapter { *; }
-keep public class * extends com.google.android.gms.ads.mediation.UnifiedNativeAdMapper { *; }
-keep public class * extends com.google.android.gms.ads.mediation.NativeAdMapper { *; }
-keep public class * extends com.google.android.gms.ads.mediation.MediationAdapter { *; }
-keep public class * extends com.google.android.gms.ads.mediation.rtb.RtbAdapter { *; }
-keepclassmembers class * extends com.google.android.gms.ads.mediation.UnifiedNativeAdMapper {
    public *** setMediaView(...);
    public *** getMediaView(...);
}
-keepclassmembers class * extends com.google.android.gms.ads.mediation.NativeAdMapper {
    public *** setMediaView(...);
    public *** getMediaView(...);
}
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.libraries.ads.mobile.sdk.**

# ---------------------------------------------------------------------------
# Yandex Mobile Ads SDK + AdMob adapter
# ---------------------------------------------------------------------------
# Keep the entire public surface and internal mediation entry points. The
# Yandex AdMob adapter (com.yandex.ads.adapter:admob-mobileads) wires through
# YandexNativeAdMapper / YandexNativeAdMappersFactory which the AdMob SDK
# instantiates by reflection. The internal monetization.ads.* package
# contains the Kotlin coroutine/handler glue called from the mediation
# callback path.
-keep class com.yandex.mobile.ads.** { *; }
-keep class com.yandex.ads.** { *; }
-keep class com.yandex.android.** { *; }
-keep class com.monetization.ads.** { *; }
-keepclassmembers class com.yandex.mobile.ads.nativeads.** { *; }
-dontwarn com.yandex.**
-dontwarn com.monetization.**

# ---------------------------------------------------------------------------
# Other AdMob mediation adapters in use (InMobi / Meta / Vungle / myTarget)
# ---------------------------------------------------------------------------
-keep class com.google.ads.mediation.** { *; }
-keep class com.inmobi.** { *; }
-keep class com.vungle.** { *; }
-keep class com.my.target.** { *; }
-dontwarn com.google.ads.mediation.**
-dontwarn com.inmobi.**
-dontwarn com.vungle.**
-dontwarn com.my.target.**

# VK ID SDK
-keep class com.vk.id.** { *; }
-dontwarn com.vk.**
-dontwarn com.my.tracker.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
