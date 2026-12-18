# Play Integrity Self-Fix Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When sign-in fails on a remediable Play Integrity error, open Play's `GET_INTEGRITY`
dialog at once and retry the sign-in once if Play reports the fix succeeded.

**Architecture:** The Android App Check provider keeps the remediable
`IntegrityServiceException` on the failure; the plugin carries it on
`AppCheckUnavailableException`. A new `expect class IntegrityRemediator` shows the dialog
(Android) or reports "unavailable" (iOS). A small per-view-model `DeviceIntegrityFix`
decides whether to offer the dialog, and the two sign-in view models retry or fall back to
today's snackbar.

**Tech Stack:** Kotlin Multiplatform, Play Integrity 1.6.0 (classic API), Firebase App
Check 20.1.1, Koin 4.2.2, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-12-18-play-integrity-remediation-design.md`

## Global Constraints

- Dialog type is `IntegrityDialogTypeCode.GET_INTEGRITY` with
  `IntegrityDialogRequest.IntegrityResponse.ExceptionDetails(exception)`, classic
  `IntegrityManager.showDialog`.
- Only `IntegrityDialogResponseCode.DIALOG_SUCCESSFUL` counts as fixed; at most one
  automatic retry per dialog.
- No new user-facing strings; fallback is the existing snackbar with `retry_action`.
- iOS behavior unchanged: `IntegrityRemediator.remediate` returns `UNAVAILABLE`.
- CLAUDE.md: no builds or tests unless the user asks; commit only when the user asks.
  The run and commit steps below are what to run once the user asks.
- Lines ≤ 100 chars, 4-space indent.

## Review Focus

- The retry after a fix fails again with a remediable error: no second dialog, snackbar
  shown (test in Task 2).
- The failure lands while the app is in the background or covered by a foreign Activity:
  `resumedActivity()` is null, result `UNAVAILABLE`, snackbar shown.
- `showDialog` throws or its task fails (exception already used, Play crash): result
  `UNAVAILABLE`, snackbar shown, never a crash.
- A non-remediable App Check failure (`APP_INSTALL_UNVERIFIED`, `PREPARING`): no dialog,
  same snackbar as today (test in Task 2).
- The screen is left while the dialog is up: the view model scope is cancelled and no
  retry runs.

---

### Task 1: Carry the remediable cause to the exception

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/exception/ConnectivityException.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/exception/AppCheckException.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/domain/model/AppCheckTokenResult.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/data/network/AppCheckPlugin.kt`
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/util/AppCheckTokenProvider.android.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/data/network/AppCheckPluginTest.kt`

**Interfaces:**
- Produces: `open class ConnectivityException(message: String, cause: Throwable? = null)`.
- Produces: `AppCheckTokenResult.Failure(..., remediableCause: Throwable? = null)`.
- Produces: `AppCheckUnavailableException(reason, message, detail = "",
  cause: Throwable? = null, isRemediable: Boolean = false)`.
- Produces: `internal fun appCheckUnavailable(failure: AppCheckTokenResult.Failure):
  AppCheckUnavailableException` in `AppCheckPlugin.kt`; the `onRequest` throw uses it.

- [ ] **Step 1: Write the failing tests** in `AppCheckPluginTest`:
  `remediableFailureKeepsItsCauseOnTheException` (failure with
  `remediableCause = IllegalStateException("play")` gives `isRemediable == true` and
  `cause === thatThrowable`, reason and detail unchanged) and
  `failureWithoutRemediableCauseIsNotRemediable` (`isRemediable == false`, `cause == null`).
- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests "*AppCheckPluginTest*"`;
  expected: compile failure, `appCheckUnavailable` unresolved.
- [ ] **Step 3: Implement** the constructor changes above and `appCheckUnavailable`. Message
  text stays `"App Check token unavailable (${reason.code}): ${detail}"`.
- [ ] **Step 4: Android `classify`:** the `IntegrityServiceException` branch returns
  `fromIntegrityErrorCode(current.errorCode).copy(remediableCause =
  current.takeIf { it.isRemediable })`; `detail` gets suffix `:remediable` when it is.
- [ ] **Step 5: Run** the test command again; expected: PASS.
- [ ] **Step 6: Commit** `Feat: carry remediable Play Integrity errors to the sign-in failure`.

### Task 2: IntegrityRemediator and DeviceIntegrityFix

**Files:**
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/util/IntegrityRemediator.kt`
- Create: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/util/IntegrityRemediator.android.kt`
- Create: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/IntegrityRemediator.ios.kt`
- Create: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/auth/DeviceIntegrityFix.kt`
- Modify: `shared/src/androidMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.android.kt`
- Modify: `shared/src/iosMain/kotlin/pl/cuyer/rusthub/presentation/di/KoinInitializer.ios.kt`
- Test: `shared/src/commonTest/kotlin/pl/cuyer/rusthub/presentation/features/auth/DeviceIntegrityFixTest.kt`

**Interfaces:**
- Consumes: `AppCheckUnavailableException.isRemediable`, `.cause` (Task 1).
- Produces: `enum class IntegrityRemediationResult { FIXED, CANCELLED, UNAVAILABLE }`.
- Produces: `expect class IntegrityRemediator { suspend fun remediate(error:
  AppCheckUnavailableException): IntegrityRemediationResult }`; Android actual constructor
  `(context: Context, activityProvider: ActivityProvider)`, iOS actual no-arg.
- Produces: `class DeviceIntegrityFix(private val remediate: suspend
  (AppCheckUnavailableException) -> IntegrityRemediationResult)` with
  `suspend fun fix(error: AppCheckUnavailableException): Boolean`.

- [ ] **Step 1: Write the failing tests** in `DeviceIntegrityFixTest` (fake `remediate`
  lambda counting calls):
  - `remediableFailureFixedByPlayAsksForRetry`: FIXED → `true`, 1 call.
  - `nonRemediableFailureNeverOpensTheDialog`: `isRemediable = false` → `false`, 0 calls.
  - `cancelledOrUnavailableDialogFallsBackToTheError`: CANCELLED → `false`; UNAVAILABLE → `false`.
  - `failureOfTheRetryAfterAFixDoesNotOpenASecondDialog`: FIXED then same error → second
    `fix` returns `false`, still 1 call; a third `fix` calls `remediate` again (2 calls).
- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests "*DeviceIntegrityFixTest*"`;
  expected: compile failure.
- [ ] **Step 3: Implement `DeviceIntegrityFix.fix`:** read and clear the "retrying after a
  fix" mark first, so any failure consumes it; return `false` when not remediable or the
  mark was set; otherwise set the mark to `remediate(error) == FIXED` and return it.
- [ ] **Step 4: Implement the common `expect` and the iOS actual** (`UNAVAILABLE`).
- [ ] **Step 5: Implement the Android actual:** find `IntegrityServiceException` in
  `error.cause` chain (depth cap 8, self-cause guard) → else `UNAVAILABLE`;
  `activityProvider.resumedActivity()` → else `UNAVAILABLE`; lazily
  `IntegrityManagerFactory.create(context)`; build the request per Global Constraints;
  `showDialog(request).await()` maps `DIALOG_SUCCESSFUL` → FIXED, `DIALOG_CANCELLED` →
  CANCELLED, else UNAVAILABLE; rethrow `CancellationException`, any other exception →
  UNAVAILABLE. Log `[app_check_diag] remediation outcome=<fixed|cancelled|unavailable>
  detail=<why>` via `Napier.w` and `CrashReporter.log`.
- [ ] **Step 6: Koin:** Android `single { IntegrityRemediator(androidContext(),
  get<ActivityProvider>()) }`; iOS `single { IntegrityRemediator() }`.
- [ ] **Step 7: Run** the test command; expected: PASS.
- [ ] **Step 8: Commit** `Feat: show Play's fix-it dialog for remediable integrity errors`.

### Task 3: Wire the sign-in view models

**Files:**
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/auth/credentials/CredentialsViewModel.kt`
- Modify: `shared/src/commonMain/kotlin/pl/cuyer/rusthub/presentation/features/onboarding/OnboardingViewModel.kt`
- Modify: both `KoinInitializer.{android,ios}.kt` view model factories

**Interfaces:**
- Consumes: `IntegrityRemediator`, `DeviceIntegrityFix` (Task 2).

- [ ] **Step 1:** Add constructor param `integrityRemediator: IntegrityRemediator` to both
  view models and `integrityRemediator = get()` to their four Koin factories. Each view
  model holds `private val deviceIntegrityFix =
  DeviceIntegrityFix(integrityRemediator::remediate)`.
- [ ] **Step 2: `CredentialsViewModel.showAuthError`:** for an `AppCheckUnavailableException`
  with `isRemediable`, launch on `coroutineScope`: join `submitJob` and `socialAuthJob`
  (the retry entry points ignore calls while their job is active), then
  `deviceIntegrityFix.fix(error)`; `true` → `retry()`, `false` → today's snackbar.
  Non-remediable path unchanged.
- [ ] **Step 3: `OnboardingViewModel.showAuthError`** (already `suspend`): same, joining the
  calling coroutine's job (`currentCoroutineContext().job`) instead of named jobs.
- [ ] **Step 4: Static check:** every `showAuthError` call site still compiles unchanged;
  `rg "OnboardingViewModel\(|CredentialsViewModel\(" shared/src` shows the new argument in
  all four factories.
- [ ] **Step 5: Run** `./gradlew :shared:compileKotlinIosSimulatorArm64
  :shared:testAndroidHostTest`; expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `Feat: retry sign-in after Play fixes the device`.
