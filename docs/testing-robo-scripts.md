# Robo scripts — element descriptors

This is a short reference for anyone authoring [Firebase Test Lab Robo
scripts] for RustHub. The same test tags the macrobenchmarks consume are
the canonical anchor surface for Robo too — keep both in sync rather than
inventing new identifiers.

[Firebase Test Lab Robo scripts]: https://firebase.google.com/docs/test-lab/android/robo-scripts-reference#element-descriptors

## How the tags reach Robo

`RustHubBackground.kt` applies
`Modifier.semantics { testTagsAsResourceId = true }` on the topmost
container. With that property set, every Compose `Modifier.testTag(...)`
elsewhere in the tree exposes its value at the Android view-id surface —
which is exactly what Robo's element descriptor `resource_id` field
matches against.

So a Robo script that taps "Start without an account" on the onboarding screen is:

```json
{
  "actions": [
    {
      "eventType": "VIEW_CLICKED",
      "elementDescriptors": [
        { "resourceId": "onboarding_continue_guest" }
      ]
    }
  ]
}
```

You can also add a parent descriptor to disambiguate when the same tag is
used in multiple places (e.g. a list item):

```json
"elementDescriptors": [
  { "resourceId": "server_list_item" },
  { "resourceId": "server_list" }
]
```

Robo evaluates descriptors leaf-to-root, so the list-item under the
server-list scopes the match to the right screen.

## Where the tags are defined

| Source of truth                                                                                                    | Mirror                                                                                       |
|---------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------|
| `androidApp/src/main/java/pl/cuyer/rusthub/android/testing/TestTags.kt`                                            | App-side definitions consumed by `Modifier.testTag(...)` calls in feature screens.            |
| `baselineprofile/src/main/kotlin/pl/cuyer/rusthub/baselineprofile/Journeys.kt` (`Tag` object)                       | Macrobenchmark-side mirror used by UIAutomator. Must stay in sync — different module, no deps. |

When you add a new tag for Robo, add it to **both** files. There is no
runtime check that the two agree.

## Tags reserved for automation

Anything in `TestTags` is fair game. The full list at the time of writing:

* Onboarding: `onboarding_root`, `onboarding_continue_guest`,
  `onboarding_have_account`, which opens the sheet with
  `onboarding_email_field` and `onboarding_continue_email`
* Bottom nav: `nav_servers`, `nav_items`, `nav_monuments`, `nav_raids`,
  `nav_settings`
* Server: `server_list`, `server_list_item`, `server_details_root`,
  `server_filter_fab`, `server_filter_apply`
* Item: `item_list`, `item_list_item`, `item_details_root`
* Monument: `monument_list`, `monument_list_item`,
  `monument_details_root`, `monument_tab_map`
* Raid: `raid_list`, `raid_fab`
* Settings / Subscription / About: `settings_root`, `settings_theme`,
  `settings_upgrade`, `subscription_plan_list`, `about_root`

## What Robo scripts should NOT do

* **Do not click links inside the app.** The privacy-policy and terms
  buttons open external URLs — Robo will follow them and time out the
  crawl.
* **Do not interact with bottom-sheet contents directly.** The filter
  bottom sheet's chip identities depend on backend filter values, which
  are non-deterministic. Tap `server_filter_fab` then `pressBack` —
  consistent with what the macrobenchmarks do.
* **Do not attempt the email auth path.** Email confirmation is an OTP
  flow that requires a real inbox. Use `onboarding_continue_guest`
  instead.

## UMP form during a Robo run

Robo runs from Firebase Test Lab can land in any geo, so the UMP form may
appear on first launch. The macrobenchmark bypass (writing
`Settings.System.rusthub_skip_consent = "1"`) doesn't apply here because
Robo doesn't run a setup script. Either:

1. Add a Robo-script action that clicks the consent form's primary CTA
   (text varies by locale — match by descriptor with
   `contentDescription`, not text).
2. Or pre-configure the app to short-circuit consent in a Robo-only
   manifest meta-data flag (out of scope for now).
