# Proguard rules applied only to the `benchmark` build type. They sit on top
# of the production rules and exist solely so generated profile rules are
# readable and the benchmark harness can read R8-optimized stack frames.

# Keep R8 from obfuscating class names. Without this, generated baseline
# profile rules reference single-letter classes that are useless for review
# and rebase. Performance impact on the shipped APK is zero — release builds
# do NOT include this file.
-dontobfuscate

# Keep line numbers and the source file attribute so any stack traces captured
# during benchmark runs map back cleanly.
-keepattributes SourceFile,LineNumberTable
