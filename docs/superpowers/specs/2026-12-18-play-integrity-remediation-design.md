# Play Integrity self-fix on sign-in (short design)

## Intent

Sign-in and registration need a Firebase App Check token. On Android that token comes
from Play Integrity. When Play Integrity fails for a reason the device can repair (Play
Store or Play services missing or out of date, no Google account, a Play network error),
the user today gets a snackbar and a Retry button that cannot help. Play Integrity 1.5.0+
offers its own fix-it dialog for these errors. Show it, and sign the user in once it
succeeds.

## Goals

- A remediable Play Integrity error on an attested sign-in route opens Play's
  `GET_INTEGRITY` dialog at once, without an extra tap.
- When the dialog reports success, the same sign-in is retried automatically, once.
- Cancel, no dialog, or a second failure falls back to the snackbar and Retry the app
  shows today, with today's copy.

## Non-goals

- Verdict-based dialogs (`GET_LICENSED`, `CLOSE_UNKNOWN_ACCESS_RISK`,
  `CLOSE_ALL_ACCESS_RISK`, verdict `GET_INTEGRITY`). Google says the server decides those
  from the decrypted verdict. Firebase App Check hides the verdict and only answers
  "App attestation failed", so `APP_INSTALL_UNVERIFIED` keeps its current copy.
- iOS. App Attest has no remediation; the iOS actual always says "unavailable".
- Background requests. Only the two sign-in screens offer the dialog.

## Anti-goals

- A loop of dialogs: Play says "fixed", the retry fails again, the dialog opens again.
- A dialog on top of a backgrounded app, or attached to a foreign Activity.

## Constraints

- `firebase-appcheck-playintegrity` 20.1.1 uses the classic `IntegrityManager`, so the
  error is an `IntegrityServiceException`; `play-integrity` 1.6.0 has `isRemediable()`,
  `IntegrityDialogRequest`, `IntegrityResponse.ExceptionDetails` and `showDialog`.
- `submit()` and `startSocialLogin()` ignore a call while their job is active, so the
  retry must start after the failed attempt's job has completed.
- No new user-facing strings.

## Approaches

1. **Dialog at once, auto-retry once on success** (picked by the user). Fewest taps;
   Play's own dialog explains the problem.
2. Snackbar with a "Fix" action that opens the dialog. One more tap and a new string in
   eight locales.
3. Own classic integrity request to unlock verdict dialogs. Needs a backend that decodes
   verdicts; out of reach while the backend verifies Firebase App Check tokens only.

## Design

- `AppCheckTokenResult.Failure` gains `remediableCause: Throwable?`. Android's `classify`
  sets it to the `IntegrityServiceException` when `isRemediable()` is true.
- `ConnectivityException` takes an optional `cause`. `AppCheckUnavailableException`
  gains `cause` and `isRemediable`; `AppCheckPlugin` builds it from the failure through
  one internal function.
- New `expect class IntegrityRemediator` in `util` with
  `suspend fun remediate(error: AppCheckUnavailableException): IntegrityRemediationResult`
  (`FIXED`, `CANCELLED`, `UNAVAILABLE`). Android: `ActivityProvider.resumedActivity()`,
  `IntegrityManager.showDialog(GET_INTEGRITY, ExceptionDetails)`, an
  `[app_check_diag] remediation` breadcrumb. iOS: `UNAVAILABLE`.
- `DeviceIntegrityFix` in `presentation/features/auth`: one per view model. Says whether
  Play fixed the failure. Any failure consumes the "just retried after a fix" mark, so
  the retry's own failure never opens a second dialog.
- `CredentialsViewModel` and `OnboardingViewModel`: for an `AppCheckUnavailableException`
  that is remediable, a coroutine waits for the failed attempt's job, asks
  `DeviceIntegrityFix`, and either calls the existing `retry` lambda or shows the
  existing snackbar.
- Koin: `IntegrityRemediator` single on both platforms; both view models get it.

## Left to the builder

- Exact names of helpers and log lines.
- Tests: `DeviceIntegrityFix` rules and the failure-to-exception mapping in commonTest.
