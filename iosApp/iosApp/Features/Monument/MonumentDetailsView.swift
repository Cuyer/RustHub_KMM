//
//  MonumentDetailsView.swift
//  iosApp
//
//  Block 05 — Monument detail. Renders the monument header (icon + name) and
//  switches between sub-pages from `state.pages` via a segmented `Picker`.
//
//  Sub-pages mirror the Android Compose pages:
//    Attributes / Spawns / CCTV / Usable entities / Mining / Puzzles / Map.
//  Each page is a separate `View` further down in this file. Where the
//  Android pager pushes a horizontal swiper, on iOS we keep them inline below
//  the picker — closer to standard iOS behaviour.
//

import MapKit
import SwiftUI
import shared

struct MonumentDetailsView: View {

    @StateObject private var vm: ObservableMonumentDetailsViewModel
    @EnvironmentObject private var router: NavigationRouter

    @State private var selectedPageIndex: Int = 0

    init(slug: String) {
        _vm = StateObject(wrappedValue: ObservableMonumentDetailsViewModel(slug: slug))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if vm.state.isLoading && vm.state.monument == nil {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                } else {
                    header
                    if !vm.state.pages.isEmpty {
                        pageSwitcher
                        pageContent
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .navigationTitle(vm.state.monument?.name ?? vm.state.slug ?? "Monument")
        .navigationBarTitleDisplayMode(.inline)
    }

    // MARK: - Header

    private var header: some View {
        HStack(alignment: .center, spacing: 16) {
            AsyncImage(url: vm.state.monument?.iconUrl.flatMap(URL.init(string:))) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                default:
                    Image(systemName: "building.columns")
                        .font(.system(size: 44))
                        .foregroundStyle(.secondary)
                }
            }
            .frame(width: 96, height: 96)

            VStack(alignment: .leading, spacing: 6) {
                Text(vm.state.monument?.name ?? vm.state.slug ?? "")
                    .font(.title2.weight(.semibold))
                if let type = vm.state.monument?.attributes?.type {
                    Text(type.name.replacingOccurrences(of: "_", with: " ").capitalized)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
            Spacer()
        }
    }

    // MARK: - Pages

    private var pageSwitcher: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(Array(vm.state.pages.enumerated()), id: \.offset) { index, page in
                    Button {
                        selectedPageIndex = index
                    } label: {
                        Text(pageTitle(page))
                            .font(.subheadline.weight(.medium))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(
                                selectedPageIndex == index
                                    ? Color.accentColor
                                    : Color.secondary.opacity(0.18)
                            )
                            .foregroundStyle(selectedPageIndex == index ? .white : .primary)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    @ViewBuilder
    private var pageContent: some View {
        let pages = Array(vm.state.pages)
        if pages.indices.contains(selectedPageIndex) {
            MonumentPageRouter(page: pages[selectedPageIndex])
        }
    }

    private func pageTitle(_ page: MonumentDetailsPageUi) -> String {
        switch page {
        case is MonumentDetailsPageUi.Attributes:     return "Attributes"
        case is MonumentDetailsPageUi.Spawns:         return "Spawns"
        case is MonumentDetailsPageUi.Renting:        return "Renting"
        case is MonumentDetailsPageUi.Npcs:           return "NPCs"
        case is MonumentDetailsPageUi.VendingMachines: return "Vending"
        case is MonumentDetailsPageUi.CctvCameras:    return "CCTV"
        case is MonumentDetailsPageUi.UsableEntities: return "Entities"
        case is MonumentDetailsPageUi.MiningSection:  return "Mining"
        case is MonumentDetailsPageUi.PuzzlesSection: return "Puzzles"
        case is MonumentDetailsPageUi.Map:            return "Map"
        default:                                       return "Info"
        }
    }
}

// MARK: - Per-page renderer

private struct MonumentPageRouter: View {

    let page: MonumentDetailsPageUi

    var body: some View {
        switch page {
        case let p as MonumentDetailsPageUi.Attributes:
            MonumentAttributesPageView(details: Array(p.details))
        case let p as MonumentDetailsPageUi.Spawns:
            MonumentSpawnsPageView(spawns: p.spawns)
        case let p as MonumentDetailsPageUi.CctvCameras:
            MonumentCctvPageView(cameras: Array(p.cameras))
        case let p as MonumentDetailsPageUi.UsableEntities:
            MonumentUsableEntitiesPageView(entities: Array(p.entities))
        case let p as MonumentDetailsPageUi.Npcs:
            MonumentNpcsPageView(npcs: Array(p.npcs))
        case let p as MonumentDetailsPageUi.VendingMachines:
            MonumentVendingMachinesPageView(shops: Array(p.shops))
        case let p as MonumentDetailsPageUi.Renting:
            MonumentRentingPageView(types: Array(p.types))
        case let p as MonumentDetailsPageUi.MiningSection:
            MonumentMiningPageView(mining: p.mining)
        case let p as MonumentDetailsPageUi.PuzzlesSection:
            MonumentPuzzlesPageView(puzzles: Array(p.puzzles))
        case let p as MonumentDetailsPageUi.Map:
            MonumentMapPageView(mapUrls: Array(p.mapUrls))
        default:
            Text("Unsupported page")
                .foregroundStyle(.secondary)
        }
    }
}

// MARK: - Pages

private struct MonumentAttributesPageView: View {
    let details: [DetailUi]

    var body: some View {
        if details.isEmpty {
            Text("No attributes").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(Array(details.enumerated()), id: \.offset) { _, detail in
                    HStack(alignment: .top) {
                        Text(detail.title)
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text(detail.value)
                            .multilineTextAlignment(.trailing)
                    }
                    .font(.subheadline)
                }
            }
        }
    }
}

private struct MonumentSpawnsPageView: View {
    let spawns: MonumentSpawnsUi

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            section("Containers", groups: Array(spawns.container))
            section("Collectables", groups: Array(spawns.collectable))
            section("Scientists", groups: Array(spawns.scientist))
            section("Vehicles", groups: Array(spawns.vehicle))
            section("Other", groups: Array(spawns.other))
            if spawns.hasRandomized {
                Text("Some spawns are randomized.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    @ViewBuilder
    private func section(_ title: String, groups: [SpawnGroupUi]) -> some View {
        if !groups.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                Text(title).font(.headline)
                ForEach(groups, id: \.key) { group in
                    SpawnGroupRow(group: group)
                }
            }
        }
    }
}

private struct SpawnGroupRow: View {
    let group: SpawnGroupUi

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(group.key)
                    .font(.subheadline.weight(.medium))
                if let amt = group.amount?.intValue {
                    Spacer()
                    Text("×\(amt)").font(.caption).foregroundStyle(.secondary)
                }
            }
            ForEach(Array(group.options), id: \.key) { option in
                HStack(spacing: 8) {
                    Text(option.name ?? option.key)
                        .font(.caption)
                    if let chance = option.chance?.doubleValue {
                        Spacer()
                        Text(String(format: "%.0f%%", chance * 100))
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
        .padding(.leading, 8)
    }
}

private struct MonumentCctvPageView: View {
    let cameras: [CctvCamera]

    var body: some View {
        if cameras.isEmpty {
            Text("No CCTV cameras").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 6) {
                ForEach(Array(cameras.enumerated()), id: \.offset) { _, cam in
                    HStack {
                        Image(systemName: "video")
                            .foregroundStyle(.secondary)
                        Text(cam.identifier ?? "Camera")
                            .font(.subheadline.monospaced())
                        Spacer()
                    }
                }
            }
        }
    }
}

private struct MonumentUsableEntitiesPageView: View {
    let entities: [UsableEntity]

    var body: some View {
        if entities.isEmpty {
            Text("No usable entities").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(Array(entities.enumerated()), id: \.offset) { _, entity in
                    HStack {
                        Image(systemName: "wrench")
                            .foregroundStyle(.secondary)
                        Text(entity.name ?? "Entity")
                            .font(.subheadline)
                        Spacer()
                        if let count = entity.amount?.intValue {
                            Text("×\(count)").font(.caption).foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
    }
}

private struct MonumentNpcsPageView: View {
    let npcs: [MonumentNpc]

    var body: some View {
        if npcs.isEmpty {
            Text("No NPCs").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(npcs.enumerated()), id: \.offset) { _, npc in
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            if let icon = npc.image, let url = URL(string: icon) {
                                AsyncImage(url: url) { image in
                                    image.resizable().aspectRatio(contentMode: .fit)
                                } placeholder: {
                                    Rectangle().fill(Color.secondary.opacity(0.18))
                                }
                                .frame(width: 32, height: 32)
                            }
                            Text(npc.name ?? "NPC")
                                .font(.subheadline.weight(.medium))
                            Spacer()
                        }
                        ForEach(
                            Array((npc.missions ?? []).enumerated()),
                            id: \.offset
                        ) { _, mission in
                            HStack(spacing: 6) {
                                if let icon = mission.image, let url = URL(string: icon) {
                                    AsyncImage(url: url) { image in
                                        image.resizable().aspectRatio(contentMode: .fit)
                                    } placeholder: {
                                        Rectangle().fill(Color.secondary.opacity(0.18))
                                    }
                                    .frame(width: 20, height: 20)
                                }
                                Text(mission.name ?? "Mission")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            .padding(.leading, 8)
                        }
                        if let photo = npc.photo, let url = URL(string: photo) {
                            AsyncImage(url: url) { image in
                                image.resizable().aspectRatio(contentMode: .fit)
                            } placeholder: {
                                Rectangle()
                                    .fill(Color.secondary.opacity(0.18))
                                    .frame(height: 140)
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                    }
                }
            }
        }
    }
}

private struct MonumentVendingMachinesPageView: View {
    let shops: [VendingShop]

    var body: some View {
        if shops.isEmpty {
            Text("No vending machines").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 16) {
                ForEach(Array(shops.enumerated()), id: \.offset) { _, shop in
                    VStack(alignment: .leading, spacing: 8) {
                        Text(shop.name ?? "Shop").font(.headline)
                        if let photo = shop.photo, let url = URL(string: photo) {
                            AsyncImage(url: url) { image in
                                image.resizable().aspectRatio(contentMode: .fit)
                            } placeholder: {
                                Rectangle()
                                    .fill(Color.secondary.opacity(0.18))
                                    .frame(height: 140)
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                        ForEach(
                            Array((shop.items ?? []).enumerated()),
                            id: \.offset
                        ) { _, offer in
                            HStack(spacing: 8) {
                                vendingItem(offer.forSale, showName: true)
                                Spacer()
                                vendingItem(offer.cost, showName: false)
                                if let restock = offer.restock {
                                    Text(restock)
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func vendingItem(_ item: VendingItem?, showName: Bool) -> some View {
        if let item {
            HStack(spacing: 4) {
                if let icon = item.image, let url = URL(string: icon) {
                    AsyncImage(url: url) { image in
                        image.resizable().aspectRatio(contentMode: .fit)
                    } placeholder: {
                        Rectangle().fill(Color.secondary.opacity(0.18))
                    }
                    .frame(width: 24, height: 24)
                }
                if showName {
                    Text(item.name ?? "Item").font(.subheadline)
                }
                if let amount = item.amount?.intValue, amount > 1 || !showName {
                    Text("×\(amount)")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
        }
    }
}

private struct MonumentRentingPageView: View {
    let types: [RentingType]

    var body: some View {
        if types.isEmpty {
            Text("No rentables").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(types.enumerated()), id: \.offset) { _, type in
                    DisclosureGroup {
                        VStack(alignment: .leading, spacing: 8) {
                            if let photo = type.image, let url = URL(string: photo) {
                                AsyncImage(url: url) { image in
                                    image.resizable().aspectRatio(contentMode: .fit)
                                } placeholder: {
                                    Rectangle()
                                        .fill(Color.secondary.opacity(0.18))
                                        .frame(height: 140)
                                }
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            }
                            if let slots = type.storageSlots?.intValue {
                                HStack {
                                    Text("Storage slots").foregroundStyle(.secondary)
                                    Spacer()
                                    Text("\(slots)")
                                }
                                .font(.subheadline)
                            }
                            ForEach(
                                Array((type.entities ?? []).enumerated()),
                                id: \.offset
                            ) { _, entity in
                                HStack(spacing: 8) {
                                    if let icon = entity.image, let url = URL(string: icon) {
                                        AsyncImage(url: url) { image in
                                            image.resizable().aspectRatio(contentMode: .fit)
                                        } placeholder: {
                                            Rectangle().fill(Color.secondary.opacity(0.18))
                                        }
                                        .frame(width: 24, height: 24)
                                    }
                                    Text(entity.name ?? "Entity").font(.subheadline)
                                    Spacer()
                                    if let amount = entity.amount?.intValue {
                                        Text("×\(amount)")
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                }
                            }
                        }
                        .padding(.top, 4)
                    } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text(type.name ?? "Rentable")
                                    .font(.subheadline.weight(.medium))
                                Spacer()
                                if let units = type.unitsAvailable?.intValue {
                                    Text("×\(units)")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            HStack(spacing: 12) {
                                rentingCost(label: "Buy", cost: type.purchaseCost)
                                rentingCost(label: "Rent/day", cost: type.rentCostPerDay)
                            }
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func rentingCost(label: String, cost: RentingCost?) -> some View {
        if let cost {
            HStack(spacing: 4) {
                Text(label).foregroundStyle(.secondary)
                if let icon = cost.image, let url = URL(string: icon) {
                    AsyncImage(url: url) { image in
                        image.resizable().aspectRatio(contentMode: .fit)
                    } placeholder: {
                        Rectangle().fill(Color.secondary.opacity(0.18))
                    }
                    .frame(width: 16, height: 16)
                }
                Text("×\(cost.amount?.intValue ?? 0)")
            }
            .font(.caption)
        }
    }
}

private struct MonumentMiningPageView: View {
    let mining: Mining

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let resources = mining.productionItems, !resources.isEmpty {
                Text("Resources").font(.headline)
                ForEach(Array(resources.enumerated()), id: \.offset) { _, resource in
                    HStack {
                        Text(resource.name ?? "Resource")
                        Spacer()
                        if let amount = resource.amount?.intValue {
                            Text("×\(amount)").font(.caption).foregroundStyle(.secondary)
                        }
                    }
                    .font(.subheadline)
                }
            } else {
                Text("No mining data").foregroundStyle(.secondary).font(.subheadline)
            }
        }
    }
}

private struct MonumentPuzzlesPageView: View {
    let puzzles: [MonumentPuzzleUi]

    var body: some View {
        if puzzles.isEmpty {
            Text("No puzzles").foregroundStyle(.secondary).font(.subheadline)
        } else {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(puzzles.enumerated()), id: \.offset) { idx, puzzle in
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Puzzle \(idx + 1)").font(.headline)
                        if !puzzle.needToBring.isEmpty {
                            puzzleSection(
                                title: "Bring",
                                requirements: Array(puzzle.needToBring)
                            )
                        }
                        if !puzzle.needToActivate.isEmpty {
                            puzzleSection(
                                title: "Activate",
                                requirements: Array(puzzle.needToActivate)
                            )
                        }
                    }
                }
            }
        }
    }

    private func puzzleSection(title: String, requirements: [PuzzleRequirement]) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.subheadline.weight(.medium))
            ForEach(Array(requirements.enumerated()), id: \.offset) { _, req in
                HStack {
                    Text(req.name ?? "—")
                    Spacer()
                    if let amount = req.amount?.intValue {
                        Text("×\(amount)").font(.caption).foregroundStyle(.secondary)
                    }
                }
                .font(.subheadline)
            }
        }
        .padding(.leading, 8)
    }
}

private struct MonumentMapPageView: View {
    let mapUrls: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ForEach(Array(mapUrls.enumerated()), id: \.offset) { _, urlString in
                if let url = URL(string: urlString) {
                    AsyncImage(url: url) { image in
                        image
                            .resizable()
                            .aspectRatio(contentMode: .fit)
                    } placeholder: {
                        Rectangle().fill(Color.secondary.opacity(0.18))
                    }
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
            }
            Text("MapKit overlay isn't wired yet — these are static map images from the shared model.")
                .font(.caption)
                .foregroundStyle(.tertiary)
        }
    }
}
