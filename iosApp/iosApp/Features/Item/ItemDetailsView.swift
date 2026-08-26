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

    // kotlinx ImmutableList<T> bridges to Swift as [KotlinBase], losing the
    // element type, so every element needs an explicit cast back.
    private func recyclerYields(_ yields: [Any]) -> [String] {
        yields.compactMap { element -> String? in
            guard let yield = element as? RecyclerOutput,
                  let amount = yield.amount,
                  let name = yield.name else { return nil }
            return name + " ×" + String(describing: amount)
        }
    }

    // Hoisted out of the ViewBuilder: `outputAmount` bridges as KotlinInt?, and
    // chaining .map through string interpolation makes the Swift type checker
    // give up on the whole body ("failed to produce diagnostic for expression").
    private func craftingOutputName(_ p: ItemDetailsPageUi.Crafting) -> String {
        p.crafting.craftingRecipe?.outputName ?? "—"
    }

    private func craftingOutputAmount(_ p: ItemDetailsPageUi.Crafting) -> String {
        guard let amount = p.crafting.craftingRecipe?.outputAmount else { return "—" }
        return String(describing: amount)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            content
        }
    }

    // One @ViewBuilder per case. Previously all eight cases lived in a single
    // builder, and the Swift type checker gave up on the whole body
    // ("failed to produce diagnostic for expression"). Splitting keeps each
    // expression small enough to solve.
    @ViewBuilder
    private var content: some View {
        switch page {
        case let p as ItemDetailsPageUi.Looting:
            bullets(p.looting.compactMap { $0.from })
        case let p as ItemDetailsPageUi.WhereToFind:
            bullets(p.places.compactMap { $0.place })
        case let p as ItemDetailsPageUi.Contents:
            bullets(p.contents.compactMap { $0.spawn })
        case let p as ItemDetailsPageUi.Crafting:
            craftingView(p)
        case let p as ItemDetailsPageUi.Attributes:
            attributesView(p)
        case let p as ItemDetailsPageUi.TableRecipe:
            tableRecipeView(p)
        case let p as ItemDetailsPageUi.Recycling:
            recyclingView(p)
        case let p as ItemDetailsPageUi.Raiding:
            raidingView(p)
        default:
            Text("Unsupported page type")
                .foregroundStyle(.secondary)
        }
    }

    @ViewBuilder
    private func craftingView(_ p: ItemDetailsPageUi.Crafting) -> some View {
        Text("Output: " + craftingOutputName(p))
            .font(.subheadline)
        Text("Amount: " + craftingOutputAmount(p))
            .font(.subheadline)
    }

    // `details` lives on Attributes, not TableRecipe — the previous version of
    // this file had them crossed, which the type checker could only report as
    // "failed to produce diagnostic".
    @ViewBuilder
    private func attributesView(_ p: ItemDetailsPageUi.Attributes) -> some View {
        ForEach(Array(p.details.enumerated()), id: \.offset) { _, element in
            if let detail = element as? DetailUi {
                HStack {
                    Text(detail.title).foregroundStyle(.secondary)
                    Spacer()
                    Text(detail.value).fontWeight(.medium)
                }
            }
        }
    }

    @ViewBuilder
    private func tableRecipeView(_ p: ItemDetailsPageUi.TableRecipe) -> some View {
        let recipe = p.tableRecipe
        Text("Table: " + (recipe.tableName ?? "—"))
            .font(.subheadline)
        Text("Output: " + (recipe.outputName ?? "—"))
            .font(.subheadline)
        bullets(tableIngredients(recipe.ingredients))
    }

    // `ingredients` is a plain Kotlin List, so the element type survives interop.
    private func tableIngredients(_ ingredients: [TableRecipeIngredient]?) -> [String] {
        (ingredients ?? []).compactMap { ingredient -> String? in
            guard let name = ingredient.name else { return nil }
            guard let amount = ingredient.amount else { return name }
            return name + " ×" + String(describing: amount)
        }
    }

    @ViewBuilder
    private func recyclingView(_ p: ItemDetailsPageUi.Recycling) -> some View {
        if p.recyclers.isEmpty {
            Text("No recycling data").foregroundStyle(.secondary)
        } else {
            ForEach(Array(p.recyclers.enumerated()), id: \.offset) { _, element in
                if let recycler = element as? RecyclerUi {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(recycler.title)
                            .font(.subheadline.weight(.semibold))
                        bullets(recyclerYields(recycler.guaranteedOutput))
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func raidingView(_ p: ItemDetailsPageUi.Raiding) -> some View {
        Text("HP: " + String(describing: p.hp) + " / " + String(describing: p.maxHealth))
            .font(.subheadline)
        Text("Targets: " + String(describing: p.targetQuantity))
            .font(.subheadline)
        if !p.hasRaidCosts {
            Text("No raid cost data for this filter.")
                .font(.caption)
                .foregroundStyle(.secondary)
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
