# Android ANR and version 351 crash investigation

The two supplied ANRs stop inside Firebase Sessions startup and the Google Mobile Ads display listener. Neither trace establishes a fix in RustHub's own code. The IllegalArgumentException from versionCode 351 cannot be retraced with the available mappings. No speculative SDK or Compose fixes were applied.

## Firebase Sessions startup ANR

The first attachment shows the main thread waiting in ART native-library loading, reached from `FirebaseSessionsComponent.loadDataStoreSharedCounter`, `createDataStore`, and `FirebaseInitProvider.onCreate`. This happens during content-provider initialization, before RustHub's `Application.onCreate`. Other Firebase threads are blocked around DataStore/shared-counter initialization.

This signature is consistent with Firebase's [Sessions startup ANR report 7728](https://github.com/firebase/firebase-android-sdk/issues/7728), which is closed as not planned, and [report 7518](https://github.com/firebase/firebase-android-sdk/issues/7518). This is an attribution to the affected startup path, not proof of a particular deadlock. The [upstream Sessions source](https://github.com/firebase/firebase-android-sdk/blob/master/firebase-sessions/src/main/kotlin/com/google/firebase/sessions/FirebaseSessionsComponent.kt) eagerly loads the shared-counter library. Merely disabling Crashlytics or Performance collection does not remove that construction path.

Version 351 and the current checkout both pin Firebase BoM 34.19.0. A dependency bump is not an established resolution from the supplied evidence. Deferring Firebase auto-initialization would change App Check, analytics, crash reporting, and worker startup and requires a separate measured change. Useful additional evidence is the ANR reason, affected device/OS distribution, frequency by release, and a startup Perfetto trace.

## Ads display callback ANR

The second attachment's main thread is runnable in `ads_mobile_sdk.b72.onDisplayChanged`, dispatched by `DisplayManagerGlobal.DisplayListenerDelegate`. There is no RustHub frame on that stack. A single sampled runnable stack cannot establish whether the callback itself stalled long enough to cause the ANR or was sampled after another delay.

Version 351 pins next-generation Ads SDK 1.4.0; the current checkout already uses 1.5.0. Google's [release notes](https://developers.google.com/admob/android/next-gen/rel-notes) do not identify an `onDisplayChanged` ANR fix for that update. Existing SDK initialization runs off the main thread and banner views have disposal handling. Moving initialization again would not move this DisplayManager callback.

Compare this ANR's rate on the current release and correlate with rotation, multi-window, and display changes. A reproducible display transition and Perfetto trace would distinguish callback work from system scheduling. Do not treat an obfuscated SDK frame as a RustHub method or claim the existing update fixes it.

## IllegalArgumentException in versionCode 351

The user identified release 351. Git commit `10f9fe8a` records that versionCode and version name 1.8.30. The current checkout is versionCode 356. The supplied stack includes `mvc.s`, `h50.invoke`, `tu8.invoke`, `js.doFrame`, and `gs.doFrame`, but omits the exception message.

The available release mapping in `androidApp/production/release/` and generated production mappings do not match those class/method combinations. For example, a current map resolves `mvc` to an OMID publisher class and `js` to a Unity lambda without `doFrame`. Applying that map would produce a misleading diagnosis. Mapping files depend on the exact build, not just similar source code or the version name.

The next step is to retrieve the original mapping from the archived 351 release or its AAB, along with the exception message, and retrace the stack. The `Choreographer` frames alone do not establish an animation, layout-constraint, or list-key failure. Existing production artifacts were only read; they were not regenerated or modified.
