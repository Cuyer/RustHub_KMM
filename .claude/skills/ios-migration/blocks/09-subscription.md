# Block 09 — Subscription

## Goal

Replace `SubscriptionView` placeholder with a real screen backed by
`SubscriptionViewModel`. Shows available plans, current entitlement, purchase
button, restore-purchases, and links to manage subscription.

## Inputs

- `shared/.../presentation/features/subscription/SubscriptionViewModel.kt`
- `presentation/model/SubscriptionPlan.kt`
- `domain/usecase/{ConfirmPurchase,GetActiveSubscription,RefreshUser}UseCase.kt`
- `data/billing/BillingRepositoryImpl` (commonMain interface; iOS impl is in
  `shared/src/iosMain/kotlin/pl/cuyer/rusthub/data/billing/`)
- `androidApp/.../feature/subscription/SubscriptionScreen.kt`
- `Destination.kt` → `Subscription` (no parameters in
  `Destination.kt`; the iOS Koin factory binds `(plan: SubscriptionPlan?, _:
  String)`).

## Preconditions

- Block 00 done.
- Block 02 (Auth) done — purchase requires an authenticated user.
- iOS Koin already registers `SubscriptionViewModel` ✅ with parameters
  `(plan, sourceLabel)`.
- **Important:** iOS `BillingRepositoryImpl` is currently a stub (real
  StoreKit flow is not implemented). The screen still builds and renders
  state; purchases will surface a "not available" snackbar until the StoreKit
  bridge is built. Track that as a follow-up; do not block this UI work on it.

## Steps

1. **Create folder** `iosApp/iosApp/Features/Subscription/`.
2. **Stamp** from `scaffolds/09-subscription/`:
   - `ObservableSubscriptionViewModel.swift.template` (constructor takes
     `plan: SubscriptionPlan?, source: String`)
   - `SubscriptionView.swift.template`
3. **Replace** the `SubscriptionView` placeholder in `Navigation.swift`.
4. **Wire `.navigationDestination`** in Settings tab for
   `.subscription(plan:)`.

## Scaffolds

- `iosApp/iosApp/Features/Subscription/ObservableSubscriptionViewModel.swift`
- `iosApp/iosApp/Features/Subscription/SubscriptionView.swift`

## Verification

- The plan list renders for `monthly`, `yearly`, `lifetime`.
- Tapping a plan calls `vm.intent(.OnSelectPlan(plan))`.
- Tapping "Purchase" calls `vm.intent(.OnPurchase)`. While iOS billing is
  stubbed, expect the snackbar "Purchases not yet available on iOS" — that's
  surfaced from `BillingRepositoryImpl` and is the correct current behaviour.
- "Restore" calls `vm.intent(.OnRestore)` and refreshes the user via
  `RefreshUserUseCase`.
- A logged-out user is bounced to credentials via
  `Navigate(Credentials(...))` (the VM does this).

## Rollback

Delete `Features/Subscription/`; restore the `SubscriptionView` placeholder.
