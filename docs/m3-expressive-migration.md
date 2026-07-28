# Material 3 Expressive — Migration Plan

Status date: 2026-07-28. Compose material3 `1.5.0-alpha24` (full expressive API surface).
The theme is already expressive at the root (`MaterialExpressiveTheme` +
`MotionScheme.expressive()` + Kanit `AppTypography` + `spacing` tokens + `AppCardDefaults`).
The gap is **consumption**: screens hand-tune what the theme already provides.

---

## House rules (the target idiom)

**Typography**
- Never stack `fontWeight = FontWeight.SemiBold` (or `.copy(fontWeight = …)`) on a
  typography style — switch to the matching `*Emphasized` style instead.
  (`Type.kt` now maps all 15 emphasized slots to Kanit; before this fix they silently
  rendered in the default platform font, which is why manual bolding crept in.)
- Never set `fontSize = N.sp` on top of a style. The jumbo empty-state kaomoji is
  `displayLargeEmphasized`, not `headlineLarge + 96.sp`.
- Hierarchy: page/section headers `titleLargeEmphasized` · card/list-row titles
  `titleMediumEmphasized` · values `bodyLarge` / `bodyMediumEmphasized` · supporting
  text `bodyMedium`/`bodySmall` in `onSurfaceVariant`.
- Exception: `FontWeight` inside `SpanStyle` for server-supplied rich text (`<b>` tags
  in `ServerDetailsScreen.parseHtmlToAnnotatedString`) is legitimate.

**Color**
- Only `MaterialTheme.colorScheme` roles in screens. No `Color(0x…)`, `Color.White`,
  alpha-composited ad-hoc tones. Brand/status colors that genuinely have no scheme role
  (VK blue, online-green/offline-red, subscription gold) get **named semantic extension
  colors next to the theme**, defined once (see Phase 1).

**Shape & spacing**
- `MaterialTheme.shapes.*` only (already clean: zero `RoundedCornerShape` literals in
  screens). Cards: `ElevatedCard` + `appElevatedCardElevation()` / `appElevatedCardColors()`
  + `shapes.extraSmall`.
- `spacing` tokens instead of raw dp for paddings/gaps (incl. `spacing.none` for `0.dp`).
  Intrinsic asset sizes (48dp item icon, 24dp flag) may stay literal.

**Motion**
- All animation specs come from `MaterialTheme.motionScheme`:
  spatial (`defaultSpatialSpec`/`fastSpatialSpec`) for size/position/rotation,
  effects (`defaultEffectsSpec`/`fastEffectsSpec`) for fade/color/counters.
  No `tween(…)`/`spring(Spring.…)` literals in screens. Reference usage:
  `ItemDetailsScreen` (content crossfade, expandable cards, chevron rotation, steppers).
  Decorative infinite loops (`shimmer`, `PulsatingCircle`) may stay hand-authored.

**Components**
- Indeterminate loading: `LoadingIndicator` (or `CircularWavyProgressIndicator` for
  overlay states, as Settings does). `CircularProgressIndicator` is banned.
- Icon buttons that are actual actions: `FilledTonalIconButton`/`IconButton` with
  `shapes = IconButtonDefaults.shapes()` for press-morph (see `QuantityStepper`).
- Tabs: `PrimaryScrollableTabRow` (already the pattern in Item/Monument details).
- Async images: `designsystem/AppAsyncImage` (shimmer loading + `ic_fallback` error).
- Item/monument detail card headers: `DetailsCardHeader` (ItemDetailsScreen).

**Previews** (house convention — apply to every screen/component)
- Plain `@Preview` + `private fun <Name>Preview()` wrapped in `RustHubTheme { … }`,
  fake data built inline with `persistentListOf(…)`; screens taking `State<T>` use
  `remember { mutableStateOf(T(…)) }`. All domain models are fully defaultable;
  presentation `*Ui` models sometimes require all fields (e.g. `RaidCostEntryUi`).
  Use `imageUrl = ""` so Coil resolves to the fallback in preview.

---

## Phase 0 — Foundation + item/monument details (DONE in this pass)

- `theme/Type.kt`: all 15 `*Emphasized` styles now carry Kanit (root-cause fix; repairs
  every existing `titleLargeEmphasized` call site app-wide).
- New `designsystem/AppAsyncImage.kt` (dedups 6 copies of shimmer+fallback image).
- `ItemDetailsScreen`: motion-scheme crossfade/expand/chevron, `DetailsCardHeader`
  (5 header copies deduped), `QuantityStepper` (`FilledTonalIconButton` +
  `IconButtonDefaults.shapes()`), emphasized typography everywhere, kaomoji fix,
  6 previews (screen, crafting, table recipe, recycling, attributes, raiding).
- Monument pages Attributes / Spawns / Puzzles / Mining / UsableEntities +
  `MonumentDetailsScreen`: shared `SpawnOptionRow`, `AppAsyncImage`, row typography
  fixed (`titleLargeEmphasized` was misused on rows), previews for all six.
- Loot list items (`LootingListItem`, `LootContentListItem`, `WhereToFindListItem`),
  `ItemTooltipImage`, `DetailsRow`: row typography, `onSurfaceVariant` supporting text,
  spacing tokens, previews.
- Invited quick wins: Server/Item/Monument list screens + ServerDetails —
  `LoadingIndicator`, kaomoji fix, `spacing.none`; ServerDetails/Settings top-bar titles
  → `titleLargeEmphasized`; `MonumentRentingPage` emphasized titles.

## Phase 1 — Shared design system (highest leverage, do next)

1. `designsystem/AppButtons.kt` — the single biggest win, fixes every button app-wide:
   `shapes = ButtonDefaults.shapes()` press-morph on all three wrappers; loading slot
   `CircularProgressIndicator` → `LoadingIndicator`; `Crossfade(tween(120))` →
   `motionScheme.fastEffectsSpec()`; tokenize raw dp.
2. `designsystem/Transitions.kt` — make `defaultFadeTransition()` `@Composable` and
   built from `motionScheme.defaultEffectsSpec()`; call sites: ConfirmEmail,
   Credentials, UpgradeAccount, Onboarding, Subscription, FilterBottomSheet.
3. `NavigationRoot.kt` — replace the 4 copy-pasted
   `spring(StiffnessLow, DampingRatioLowBouncy)` nav transition specs with
   `motionScheme.defaultSpatialSpec()`; decide explicitly on
   `NavigationSuiteScaffold` layout type (M3E `ShortNavigationBar`) vs default.
4. `designsystem/SignProviderButton.kt` — wire the already-imported (dead import)
   `CircularWavyProgressIndicator` or `LoadingIndicator` for loading; add shapes.
5. Semantic extension colors (new `theme/ExtendedColors.kt` or similar):
   `statusOnline`/`statusOffline` (PulsatingCircle, ServerDetails 0xFF008939/0xFFEA1B0C),
   persona presence colors (PresenceTimelineBar 7 hexes — make it the single source;
   delete the dead copy in RaidSchedulerScreen:669 and the drifted copy in
   SteamUserSearchDialog:271), `subscriptionGold` (0xFFFDDA0D ×2 in Subscription),
   link color (ServerDetails 0xFF1779CE → `colorScheme.primary` like MonumentMapPage),
   `AppLabel` accent 0xFFAB2915, VK brand blue (AuthProviderButton).
6. Shared badge/pill composable — dedup raid `ProBadge`, ads "Ad"/"Remove ads" pills,
   Subscription free-trial ribbon (also kills its corner-shape literal).
7. Fix the three empty preview stubs (`PulsatingCircle`, `ServerDetail`,
   `SwitchWithText`) and the `SwitchWithText` missing-layout-container bug.
8. Cleanups flagged by audit: deprecated-but-used `bottomSheetNestedScroll` (+ its
   `SheetStateReflection`) — verify the M3E sheets no longer need it, then delete;
   dead `util/composeUtil/OnLifecycleEvent.kt`; dead `model/Label.kt`; dead
   `DeleteAccountScreen` imports (`animateBounds`, `LookaheadScope`).

## Phase 2 — Top-bar + emphasized sweep (DONE in this pass)

Replaced `TopAppBar` title `Text(fontWeight = FontWeight.SemiBold)` with
`style = MaterialTheme.typography.titleLargeEmphasized` in: Credentials, ConfirmEmail,
ResetPassword, UpgradeAccount, RaidDetail, RaidForm, RaidScheduler, ChangePassword,
DeleteAccount, PrivacyPolicy, About. Dropped the redundant `fontWeight` stacked on
`titleLargeEmphasized` in LanguageBottomSheet:59, ThemeBottomSheet:58,
ServerDetailsScreen:596 (card header). Added `IconButtonDefaults.shapes()` to top-bar
`IconButton`s. Optionally upgrade content-heavy screens (Settings, About,
Subscription) to `MediumFlexibleTopAppBar`/`LargeFlexibleTopAppBar` + scroll behavior —
do this as its own visual PR.

## Phase 3 — Per-feature backlog (from audit, ranked)

1. **RaidSchedulerScreen** (worst file): 10 hand-tuned spring/tween call sites →
   motion scheme; kaomoji `96.sp` → `displayLargeEmphasized`; `RectangleShape` shimmer →
   `shapes.extraSmall`; delete dead `personaStateColor`; remove vestigial file-level
   `@OptIn(ExperimentalMaterial3ExpressiveApi)` or start using it; `spacing.medium + 1.dp`
   arithmetic.
2. **SubscriptionScreen**: gold hex ×2 → extension color; free-trial ribbon partial
   `RoundedCornerShape` literal → shared badge; `labelSmall.copy(FontWeight.Thin)` →
   token; `CardDefaults.elevatedCardColors` → `appElevatedCardColors()`; kaomoji;
   delete dead `SubscriptionShimmer*` trio; hand-tuned springs → motion scheme.
3. **SteamUserSearchDialog**: `CircularProgressIndicator` → `LoadingIndicator`;
   raw `Button`/`TextButton` → `AppButton`/`AppTextButton`; persona colors → shared;
   `tonalElevation = 6.dp` literal.
4. **RaidFormScreen**: raw `OutlinedTextField` (date/time) → `AppTextField`; duplicated
   `.height(48.dp)` + `elevatedButtonColors` boilerplate; `ProBadge` → shared badge.
5. **RaidDetailScreen**: offline banner `secondary`/`onSecondary` full-bleed →
   `secondaryContainer`/`onSecondaryContainer` (match Pro-banner idiom); title overrides.
6. **OnboardingScreen**: 4× `tween(90–160ms)` `AnimatedVisibility` specs → motion
   scheme; pager dots `CircleShape` + raw 8/6dp → tokens; `OrDivider` dedup with
   UpgradeAccountScreen.
7. **Ads**: `BannerAdCard` — import `spacing`, replace raw 4/6/12dp; badge → shared
   pill. `RemoveAdsOfferDialog` — route buttons through `AppButton`/`AppTextButton`.
8. **Settings leftovers**: delete dead `SettingsShimmer`/`SettingsColumnShimmer`;
   consider `ButtonGroup` + `ToggleButton` for the theme tri-state in ThemeBottomSheet;
   `LanguageBottomSheet` list → `ListItem`-based single-select.
9. **Monument leftovers**: `MonumentMapPage` section headers `titleLarge` →
   `titleLargeEmphasized`; `MonumentCctvPage` copy `IconButton` shapes.
10. **ServerScreen/ItemScreen/MonumentScreen cluster**: the FAB/offline-banner
    spring+`tween(150)` and `AnimatedContent tween(300)` blocks are copy-pasted ×3 —
    extract one shared motion-scheme-based helper.
11. **Auth screens**: `CredentialsScreen` explicit `elevatedButtonColors` inconsistency;
    raw 20–64dp sizes in ConfirmEmail.

## Phase 4 — Previews for all screens

Missing entirely (add using the house convention):
- Auth: CredentialsScreen, ConfirmEmailScreen, ResetPasswordScreen, UpgradeAccountScreen
- Raid: RaidSchedulerScreen, RaidFormScreen, RaidDetailScreen, SteamUserSearchDialog,
  PresenceTimelineBar
- Settings: ChangePasswordScreen, DeleteAccountScreen, PrivacyPolicyScreen
- About: AboutScreen
- Monument: MonumentScreen (mirror `ItemScreen`'s approach of previewing the content
  layer, since `LazyPagingItems` can't be faked directly), MonumentCctvPage,
  MonumentNpcsPage, MonumentRentingPage, MonumentVendingMachinesPage, MonumentMapPage
- Ads: RemoveAdsOfferDialog
- Design system: files listed "no preview" in the audit (AppExposedDropdownMenu,
  AppSecureTextField, AppSwitch, AuthProviderButton(+Shimmer), ItemDetailsShimmer,
  ItemListItemShimmer, MapDialog, NotificationInfoDialog, PlanSelectorShimmer,
  ServerWebsite) + fix the three empty stubs.
- Upgrades where cheap: `@PreviewLightDark` on design-system components;
  `ServerListItemPreview` currently forces night mode only.

Constructor reference for fake data: presentation state files
(`ItemDetailsState.kt`, `MonumentDetailsState.kt`) and domain model files
(`RustItemDetails.kt`, `Monument.kt`) — all domain models default every field.

## Phase 5 — Optional expressive upgrades (product decisions, separate PRs)

Wavy determinate progress for downloads/sync; `FlexibleBottomAppBar`/
`FloatingActionButtonMenu` if multi-action FABs appear; `MaterialShapes` decorative
shapes for empty states; `ButtonGroup` for the list-screen filter rows (FilterChips are
still valid M3); `SplitButtonLayout` where a primary action gains a menu.

---

## Verification greps (run before merging any migration PR)

```bash
grep -rn "fontWeight = FontWeight" androidApp/src/main/java --include='*.kt' | grep -v SpanStyle
grep -rn "fontSize = " androidApp/src/main/java --include='*.kt'
grep -rnE "Color\(0x" androidApp/src/main/java --include='*.kt' | grep -v theme/
grep -rn "CircularProgressIndicator" androidApp/src/main/java --include='*.kt'
grep -rnE "tween\(|spring\(" androidApp/src/main/java --include='*.kt' | grep -v -i "shimmer\|Pulsating"
grep -rn "RoundedCornerShape(" androidApp/src/main/java --include='*.kt'
```

Each should trend to zero (whitelisted exceptions: rich-text spans, decorative
infinite animations, Glance widgets — `widget/` has no M3 theming and is exempt).
