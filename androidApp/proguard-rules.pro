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

-assumevalues public class androidx.compose.runtime.ComposeRuntimeFlags {
    static boolean isLinkBufferComposerEnabled return true;
}