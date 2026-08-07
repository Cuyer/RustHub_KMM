//
//  ItemDetailsView.swift
//  iosApp
//
//  Block 04 — Item detail. Renders the item header (image, name,
//  description), categories, and the page tabs from `state.pages` —
//  Looting / WhereToFind / Contents / Crafting / TableRecipe / Recycling /
//  Raiding. The Android screen uses a horizontal pager; on iOS we use a
//  segmented `Picker` to switch between page kinds and render each kind
//  inline below.
//

import SwiftUI
import shared

struct ItemDetailsView: View {

    @StateObject private var vm: ObservableItemDetailsViewModel
    @EnvironmentObject private var router: NavigationRouter

    @State private var selectedPageIndex: Int = 0

    init(id: Int64, name: String?) {
        _vm = StateObject(wrappedValue: ObservableItemDetailsViewModel(id: id, name: name))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if vm.state.isLoading && vm.state.item == nil {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                } else {
                    header
                    categoriesSection
                    if !vm.state.pages.isEmpty {
                        pageSwitcher
                        pageContent
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .navigationTitle(vm.state.name ?? vm.state.item?.name ?? "Item")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    // MARK: - Header

    private var header: some View {
        HStack(alignment: .top, spacing: 16) {
            AsyncImage(url: vm.state.item?.image.flatMap(URL.init(string:))) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                default:
                    Image(systemName: "shippingbox")
                        .font(.system(size: 44))
                        .foregroundStyle(.secondary)
                }
            }
            .frame(width: 96, height: 96)

            VStack(alignment: .leading, spacing: 6) {
                Text(vm.state.item?.name ?? vm.state.name ?? "")
                    .font(.title2.weight(.semibold))
                if let shortName = vm.state.item?.shortName {
                    Text(shortName)
                        .font(.caption.monospaced())
                        .foregroundStyle(.secondary)
                }
                if let description = vm.state.item?.description_, !description.isEmpty {
                    Text(description)
                        .font(.callout)
                        .foregroundStyle(.secondary)
                }
                if let stack = vm.state.item?.stackSize?.intValue, stack > 0 {
                    Text("Stack: \(stack)")
                        .font(.caption)
                }
            }
            Spacer()
        }
    }

    // MARK: - Categories

    @ViewBuilder
    private var categoriesSection: some View {
        if let cats = vm.state.item?.categories, !cats.isEmpty {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(cats, id: \.self) { cat in
                        Text(cat.name.capitalized)
                            .font(.caption2.weight(.medium))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(Color.secondary.opacity(0.18))
                            .clipShape(Capsule())
                    }
                }
            }
        }
    }

    // MARK: - Pages

    private var pageSwitcher: some View {
        Picker("Section", selection: $selectedPageIndex) {
            ForEach(Array(vm.state.pages.enumerated()), id: \.offset) { index, page in
                Text(pageTitle(page)).tag(index)
            }
        }
        .pickerStyle(.segmented)
    }

    @ViewBuilder
    private var pageContent: some View {
        let pages = Array(vm.state.pages)
        if pages.indices.contains(selectedPageIndex) {
            ItemPageView(page: pages[selectedPageIndex])
        }
    }

    private func pageTitle(_ page: ItemDetailsPageUi) -> String {
        switch page {
        case is ItemDetailsPageUi.Looting:     return "Looting"
        case is ItemDetailsPageUi.WhereToFind: return "Where"
        case is ItemDetailsPageUi.Contents:    return "Contents"
        case is ItemDetailsPageUi.Crafting:    return "Craft"
        case is ItemDetailsPageUi.TableRecipe: return "Recipe"
        case is ItemDetailsPageUi.Recycling:   return "Recycle"
        case is ItemDetailsPageUi.Raiding:     return "Raid"
        default:                                return "Info"
        }
    }
}

// MARK: - Page renderer

private struct ItemPageView: View {

    let page: ItemDetailsPageUi

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            switch page {
            case let p as ItemDetailsPageUi.Looting:
                bullets(p.looting.compactMap { $0.from })
            case let p as ItemDetailsPageUi.WhereToFind:
                bullets(p.places.compactMap { $0.place })
            case let p as ItemDetailsPageUi.Contents:
                bullets(p.contents.compactMap { $0.spawn })
            case let p as ItemDetailsPageUi.Crafting:
                Text("Output: \(p.crafting.craftingRecipe?.outputName ?? "—")")
                    .font(.subheadline)
                Text("Amount: \(p.crafting.craftingRecipe?.outputAmount.map { String(describing: $0) } ?? "—")")
                    .font(.subheadline)
            case let p as ItemDetailsPageUi.TableRecipe:
                ForEach(Array(p.details.enumerated()), id: \.offset) { _, detail in
                    HStack {
                        Text(detail.title).foregroundStyle(.secondary)
                        Spacer()
                        Text(detail.value).fontWeight(.medium)
                    }
                }
            case let p as ItemDetailsPageUi.Recycling:
                if p.recyclers.isEmpty {
                    Text("No recycling data").foregroundStyle(.secondary)
                } else {
                    ForEach(Array(p.recyclers.enumerated()), id: \.offset) { _, recycler in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(recycler.title)
                                .font(.subheadline.weight(.semibold))
                            let yields = recycler.guaranteedOutput
                            if yields.isEmpty {
                                Text("No output")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            } else {
                                bullets(yields.compactMap { yield in
                                    guard let amt = yield.amount, let name = yield.name else { return nil }
                                    return "\(name) ×\(amt)"
                                })
                            }
                        }
                    }
                }
            case let p as ItemDetailsPageUi.Raiding:
                Text("HP: \(p.hp) / \(p.maxHealth)")
                    .font(.subheadline)
                Text("Targets: \(p.targetQuantity)")
                    .font(.subheadline)
                if !p.hasRaidCosts {
                    Text("No raid cost data for this filter.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            default:
                Text("Unsupported page type")
                    .foregroundStyle(.secondary)
            }
        }
    }

    @ViewBuilder
    private func bullets(_ values: [String]) -> some View {
        if values.isEmpty {
            Text("Nothing to show")
                .font(.caption)
                .foregroundStyle(.secondary)
        } else {
            VStack(alignment: .leading, spacing: 4) {
                ForEach(Array(values.enumerated()), id: \.offset) { _, value in
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Image(systemName: "circle.fill")
                            .font(.system(size: 4))
                            .foregroundStyle(.tertiary)
                        Text(value)
                            .font(.subheadline)
                    }
                }
            }
        }
    }
}
