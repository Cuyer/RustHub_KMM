fastlane documentation
----

# Installation

Make sure you have the latest version of the Xcode command line tools installed:

```sh
xcode-select --install
```

For _fastlane_ installation instructions, see [Installing _fastlane_](https://docs.fastlane.tools/#installing-fastlane)

# Available Actions

## Android

### android bump_version

```sh
[bundle exec] fastlane android bump_version
```

Bump versionName and versionCode

### android publish

```sh
[bundle exec] fastlane android publish
```

Upload the Android App Bundle to Google Play

### android promote

```sh
[bundle exec] fastlane android promote
```

Promote the uploaded version from a test track to production without uploading another binary (version_code defaults to the current project version); changelogs:true replaces the release notes with fastlane/metadata/android/<locale>/changelogs (run store/publish_play.py first)

### android publish_listing

```sh
[bundle exec] fastlane android publish_listing
```

Upload the store listing — copy, feature graphic and screenshots, no binary

### android validate_listing

```sh
[bundle exec] fastlane android validate_listing
```

Dry-run the listing upload — Play validates the edit but nothing commits

### android beta

```sh
[bundle exec] fastlane android beta
```

Bump, build, sign and upload the production bundle to a Play TEST track (internal unless track:alpha|beta); commits the bump, push:true pushes it

### android play_access

```sh
[bundle exec] fastlane android play_access
```

What the Play service account can see for this package (every track and its releases); opens and discards an edit

----


## iOS

### ios beta

```sh
[bundle exec] fastlane ios beta
```

Start the Xcode Cloud 'App Store' workflow on the pushed branch (branch:<name>, default the current one) and wait for it — the TestFlight lane; wait:false returns after the start

### ios cloud_status

```sh
[bundle exec] fastlane ios cloud_status
```

The Xcode Cloud workflow's last runs; starts nothing

### ios cloud_actions

```sh
[bundle exec] fastlane ios cloud_actions
```

Show action progress and errors for one Xcode Cloud run (run:<id>); starts nothing

### ios bump_version

```sh
[bundle exec] fastlane ios bump_version
```

Set CFBundleShortVersionString in iosApp/Info.plist (version:1.2.3); build:<number> also sets CFBundleVersion

### ios release

```sh
[bundle exec] fastlane ios release
```

One command: bump, commit, push, build in Xcode Cloud, wait for processing and submit to App Review with automatic release; version/build/notes are optional, bump:false retries the prepared release

### ios beta_local

```sh
[bundle exec] fastlane ios beta_local
```

Archive locally and upload to TestFlight — needs the signing identity, and RUSTHUB_RC_APPLE_KEY in the environment for a build meant for App Review (without it RevenueCat is inert); this Mac's release macOS no longer trips ITMS-90111

### ios release_local

```sh
[bundle exec] fastlane ios release_local
```

Local fallback for cloud network failures: archive, upload, wait for processing and submit to App Review with automatic release (uses the version/build already in Info.plist)

### ios store_status

```sh
[bundle exec] fastlane ios store_status
```

The App Store versions with their state, release type and locales, and the latest builds with their processing state; changes nothing

### ios submit_review

```sh
[bundle exec] fastlane ios submit_review
```

Submit an uploaded build for App Review (version:1.2.3 build:59 notes:<dir of <locale>.txt>) and release it once approved, or hold it with release:manual. Creates the App Store version if needed and waits for the build to finish processing

### ios publish_listing

```sh
[bundle exec] fastlane ios publish_listing
```

Upload the App Store listing — copy and screenshots, no binary; version:1.2.3 targets (and creates) that App Store version, screenshots:false keeps the current frames

### ios validate_listing

```sh
[bundle exec] fastlane ios validate_listing
```

Validate the App Store listing locally — no App Store Connect call

----

This README.md is auto-generated and will be re-generated every time [_fastlane_](https://fastlane.tools) is run.

More information about _fastlane_ can be found on [fastlane.tools](https://fastlane.tools).

The documentation of _fastlane_ can be found on [docs.fastlane.tools](https://docs.fastlane.tools).
