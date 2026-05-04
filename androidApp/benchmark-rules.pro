# Macrobenchmark / baseline-profile benchmark variant rules.
#
# We deliberately do NOT obfuscate this variant so that perfetto traces and
# `MacrobenchmarkRule` `TraceSectionMetric` lookups by class/method name
# resolve to readable symbols. Shrinking/minification stays on so we get
# realistic dex layout numbers comparable to the shipped release build.

-dontobfuscate

# Macrobenchmark sometimes inspects classes by name (TraceSectionMetric
# resolves Trace.beginSection labels). Keep the names of our shared startup
# hot-spots so traces remain readable when the benchmark variant is shrunk.
-keep class pl.cuyer.rusthub.presentation.di.RustHubApplication { *; }
-keep class pl.cuyer.rusthub.presentation.di.KoinInitializerKt { *; }
-keep class pl.cuyer.rusthub.android.MainActivity { *; }
-keep class pl.cuyer.rusthub.presentation.features.startup.StartupViewModel { *; }
