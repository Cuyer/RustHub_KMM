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
                        Text(cam.identifier ?? cam.name ?? "Camera")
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
                        Text(entity.name ?? entity.type ?? "Entity")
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

private struct MonumentMiningPageView: View {
    let mining: Mining

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let resources = mining.resources, !resources.isEmpty {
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
