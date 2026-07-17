-dontwarn org.slf4j.impl.StaticLoggerBinder

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes LineNumberTable
-keepattributes Signature, InnerClasses, EnclosingMethod

# If you keep the line number information, uncomment this to
# hide the original source file name.
-renamesourcefileattribute SourceFile

# Flatten every class R8 is free to rename into a single synthetic package.
# Raises the Play Console "obfuscation rate" / "optimization rate" score by
# letting R8 merge and relocate classes across their original package
# boundaries; classes matched by an explicit -keep below are unaffected.
-repackageclasses ''

# 1) Keep the core resource‐descriptor classes
-keep class dev.icerock.moko.resources.desc.** { *; }

-keep class pl.cuyer.rusthub.SharedRes$images { *; }