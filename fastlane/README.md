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

----


## iOS

### ios build

```sh
[bundle exec] fastlane ios build
```

Build a signed .ipa for App Store distribution

### ios beta

```sh
[bundle exec] fastlane ios beta
```

Upload the latest build to TestFlight — the iOS sibling of the internal track

### ios publish_listing

```sh
[bundle exec] fastlane ios publish_listing
```

Upload the App Store listing — copy and screenshots, no binary

### ios validate_listing

```sh
[bundle exec] fastlane ios validate_listing
```

Validate the App Store listing locally — no App Store Connect call

----

This README.md is auto-generated and will be re-generated every time [_fastlane_](https://fastlane.tools) is run.

More information about _fastlane_ can be found on [fastlane.tools](https://fastlane.tools).

The documentation of _fastlane_ can be found on [docs.fastlane.tools](https://docs.fastlane.tools).
