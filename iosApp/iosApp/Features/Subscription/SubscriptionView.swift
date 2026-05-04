//
//  SubscriptionView.swift
//  iosApp
//
//  Block 09 — Subscription. Renders the three available plans (Monthly /
//  Yearly / Lifetime). Tapping a plan card calls
//  `vm.subscribe(plan)`. While iOS billing is stubbed, the call surfaces
//  a "not available" snackbar via the shared `BillingRepositoryImpl`; the
//  UI is correct as soon as StoreKit is wired up.
//

import Combine
import Foundation
import SwiftUI
import shared

struct SubscriptionView: View {

    @StateObject private var vm: ObservableSubscriptionViewModel
    @EnvironmentObject private var router: NavigationRouter

    init(plan: SubscriptionPlan? = nil) {
        _vm = StateObject(wrappedValue: ObservableSubscriptionViewModel(plan: plan))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                hero
                plansSection
                if vm.state.hasProductsError {
                    errorBanner
                }
                disclaimer
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .navigationTitle("RustHub Pro")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    // MARK: - Sections

    private var hero: some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(systemName: "crown.fill")
                .font(.system(size: 44))
                .foregroundStyle(.yellow)
            Text("Unlock RustHub Pro")
                .font(.title2.weight(.bold))
            Text("Remove ads, unlock raid scheduling slots, sync favourites across devices, and support development.")
                .font(.callout)
                .foregroundStyle(.secondary)
        }
    }

    @ViewBuilder
    private var plansSection: some View {
        if vm.state.isLoading {
            ProgressView().frame(maxWidth: .infinity).padding(.top, 20)
        } else {
            VStack(spacing: 12) {
                ForEach(SubscriptionView.allPlans, id: \.self) { plan in
                    PlanCard(
                        plan: plan,
                        product: productFor(plan),
                        isCurrent: vm.state.currentPlan == plan,
                        isProcessing: vm.state.isProcessing && vm.state.currentPlan == plan
                    ) {
                        vm.subscribe(plan)
                    }
                }
            }
        }
    }

    private var errorBanner: some View {
        HStack(spacing: 12) {
            Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(.orange)
            Text("Couldn't load subscription plans. Pull to retry.")
                .font(.subheadline)
            Spacer()
        }
        .padding(12)
        .background(Color.orange.opacity(0.12))
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
    }

    private var disclaimer: some View {
        Text("Subscriptions auto-renew unless cancelled at least 24 hours before the end of the period. Manage in Settings → Apple ID → Subscriptions.")
            .font(.caption2)
            .foregroundStyle(.tertiary)
            .padding(.top, 16)
    }

    // MARK: - Helpers

    private static let allPlans: [SubscriptionPlan] = [.monthly, .yearly, .lifetime]

    private func productFor(_ plan: SubscriptionPlan) -> BillingProduct? {
        let entries = vm.state.products as? [SubscriptionPlan: BillingProduct]
        return entries?[plan]
    }
}

// MARK: - Plan card

private struct PlanCard: View {
    let plan: SubscriptionPlan
    let product: BillingProduct?
    let isCurrent: Bool
    let isProcessing: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(alignment: .top, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(planTitle).font(.headline)
                    Text(planSubtitle).font(.subheadline).foregroundStyle(.secondary)
                    if let formatted = product?.formattedPrice {
                        Text(formatted).font(.title3.weight(.semibold))
                    }
                }
                Spacer()
                if isCurrent {
                    Label("Active", systemImage: "checkmark.seal.fill")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.green)
                } else if isProcessing {
                    ProgressView()
                } else {
                    Image(systemName: "chevron.right").foregroundStyle(.tertiary)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(borderColor, lineWidth: isCurrent ? 2 : 1)
            )
        }
        .buttonStyle(.plain)
        .disabled(isCurrent || isProcessing || product == nil)
    }

    private var planTitle: String {
        switch plan {
        case .monthly:  return "Monthly"
        case .yearly:   return "Yearly"
        case .lifetime: return "Lifetime"
        default:        return plan.name.capitalized
        }
    }

    private var planSubtitle: String {
        switch plan {
        case .monthly:  return "Billed every month, cancel anytime"
        case .yearly:   return "Billed yearly · best value"
        case .lifetime: return "Pay once, forever"
        default:        return ""
        }
    }

    private var borderColor: Color {
        isCurrent ? .green : .secondary.opacity(0.4)
    }
}
