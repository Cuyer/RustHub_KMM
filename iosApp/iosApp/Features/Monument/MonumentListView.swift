//
//  MonumentListView.swift
//  iosApp
//
//  Block 05 — Monument. Searchable list backed by
//  `IosPagingPresenter<Monument>`. Tapping a row pushes
//  `.monumentDetails(slug:)` onto the Monuments tab's stack.
//

import SwiftUI
import shared

struct MonumentListView: View {

    @StateObject private var vm = ObservableMonumentViewModel()
    @EnvironmentObject private var router: NavigationRouter

    @State private var localSearch: String = ""
    @State private var showTypePicker = false

    var body: some View {
        ScrollViewReader { proxy in
            content
                .navigationTitle("Monuments")
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            showTypePicker = true
                        } label: {
                            Label(
                                "Type",
                                systemImage: vm.state.selectedType != nil
                                    ? "tag.fill"
                                    : "tag"
                            )
                        }
                    }
                }
                .searchable(text: $localSearch, prompt: "Search monuments")
                .onSubmit(of: .search) {
                    vm.search(localSearch)
                }
                .onChange(of: localSearch) { newValue in
                    if newValue.isEmpty {
                        vm.clearSearch()
                    }
                }
                .refreshable {
                    vm.refresh()
                }
                .confirmationDialog(
                    "Filter by type",
                    isPresented: $showTypePicker,
                    titleVisibility: .visible
                ) {
                    Button("All", role: vm.state.selectedType == nil ? .cancel : .none) {
                        vm.selectType(nil)
                    }
                    ForEach(MonumentListView.allTypes, id: \.self) { type in
                        Button(prettyName(type)) {
                            vm.selectType(type)
                        }
                    }
                }
                .onReceive(vm.uiEvents) { event in
                    switch handle(event, router: router) {
                    case .handled: break
                    case .scrollToIndex:
                        if let firstSlug = vm.items.first?.slug {
                            withAnimation { proxy.scrollTo(firstSlug, anchor: .top) }
                        }
                    }
                }
                .navigationDestination(for: AppRoute.self) { route in
                    AppRouteView(route: route)
                }
        }
    }

    @ViewBuilder
    private var content: some View {
        if vm.items.isEmpty && isLoading {
            ProgressView()
                .controlSize(.large)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if vm.items.isEmpty {
            VStack(spacing: 12) {
                Image(systemName: "building.columns")
                    .font(.system(size: 56))
                    .foregroundStyle(.secondary)
                Text("No monuments found")
                    .font(.headline)
                if vm.state.selectedType != nil {
                    Button("Clear type") { vm.selectType(nil) }
                        .buttonStyle(.bordered)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            list
        }
    }

    private var list: some View {
        List {
            ForEach(vm.items, id: \.slug) { monument in
                MonumentRow(monument: monument)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        if let slug = monument.slug {
                            vm.tapMonument(slug: slug)
                        }
                    }
                    .id(monument.slug)
            }
        }
        .listStyle(.plain)
    }

    private var isLoading: Bool {
        guard let states = vm.loadStates else { return true }
        return states.refresh is LoadStateLoading
    }

    static let allTypes: [MonumentType] = [
        .small, .safeZones, .oceanside, .medium,
        .roadside, .offshore, .deepSea, .large,
    ]

    private func prettyName(_ type: MonumentType) -> String {
        switch type {
        case .small:     return "Small"
        case .medium:    return "Medium"
        case .large:     return "Large"
        case .safeZones: return "Safe zones"
        case .oceanside: return "Oceanside"
        case .roadside:  return "Roadside"
        case .offshore:  return "Offshore"
        case .deepSea:   return "Deep sea"
        default:         return type.name.capitalized
        }
    }
}

// MARK: - Row

private struct MonumentRow: View {

    let monument: Monument

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            AsyncImage(url: monument.iconUrl.flatMap(URL.init(string:))) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                default:
                    Image(systemName: "building.columns")
                        .font(.title2)
                        .foregroundStyle(.secondary)
                }
            }
            .frame(width: 44, height: 44)

            VStack(alignment: .leading, spacing: 2) {
                Text(monument.name ?? monument.slug ?? "Unknown")
                    .font(.headline)
                    .lineLimit(1)
                if let type = monument.attributes?.type {
                    Text(type.name.replacingOccurrences(of: "_", with: " ").capitalized)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            Spacer()
            Image(systemName: "chevron.right")
                .font(.caption)
                .foregroundStyle(.tertiary)
        }
        .padding(.vertical, 4)
    }
}
