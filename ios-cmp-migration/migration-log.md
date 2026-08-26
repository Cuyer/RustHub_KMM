# Migration log

## 2026-08-26 — Bootstrap

Established ground truth by direct inspection of both repos. Three surprises:

1. The SwiftUI iOS app already exists at 5,902 LOC — CLAUDE.md describing it as
   stubs is stale by roughly 15 commits.
2. The actual iOS blocker is stubbed `iosMain` actuals (auth/billing/ads/push),
   not missing screens.
3. Compose Multiplatform is not in the build at all; adding it is a from-scratch
   step, not a version bump.

Verified CMP feasibility against official docs: Nav3 multiplatform is real,
RevenueCat ships a first-party KMP SDK, ads must stay per-platform, and the
material3 version gap (Jetpack alpha26 vs CMP's alpha08) is the one genuine
risk to "same result as Android".

Decided (D1) to sequence platform services + backend ahead of the UI port, so
value lands early and the SwiftUI app stays as a working fallback while the CMP
approach is proven by spike (D5).
