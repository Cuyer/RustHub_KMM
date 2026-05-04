//
//  ItemListView.swift
//  iosApp
//
//  Block 04 — Item. Searchable, category-filtered list backed by
//  `IosPagingPresenter<ItemSummary>`.
//

import SwiftUI
import shared

struct ItemListView: View {

    @StateObject private var vm = ObservableItemViewModel()
    @EnvironmentObject private var router: NavigationRouter

    @State private var localSearch: String = ""
    @State private var showCategoryPicker = false

    var body: some View {
        ScrollViewReader { proxy in
            content
                .navigationTitle("Items")
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            showCategoryPicker = true
                        } label: {
                            Label(
                                "Category",
                                systemImage: vm.state.selectedCategory != nil
                                    ? "square.grid.2x2.fill"
                                    : "square.grid.2x2"
                            )
                        }
                    }
                }
                .searchable(text: $localSearch, prompt: "Search items")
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
                    "Filter by category",
                    isPresented: $showCategoryPicker,
                    titleVisibility: .visible
                ) {
                    Button("All", role: vm.state.selectedCategory == nil ? .cancel : .none) {
                        vm.selectCategory(nil)
                    }
                    ForEach(ItemListView.allCategories, id: \.self) { category in
                        Button(prettyName(category)) {
                            vm.selectCategory(category)
                        }
                    }
                }
                .onReceive(vm.uiEvents) { event in
                    switch handle(event, router: router) {
                    case .handled: break
                    case .scrollToIndex:
                        if let firstId = vm.items.first?.id {
                            withAnimation { proxy.scrollTo(firstId, anchor: .top) }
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
                Image(systemName: "shippingbox")
                    .font(.system(size: 56))
                    .foregroundStyle(.secondary)
                Text("No items found")
                    .font(.headline)
                if vm.state.selectedCategory != nil {
                    Button("Clear category") { vm.selectCategory(nil) }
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
            ForEach(vm.items, id: \.id) { item in
                ItemRow(item: item)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        vm.tapItem(id: item.id, name: item.name ?? "")
                    }
                    .id(item.id)
            }
        }
        .listStyle(.plain)
    }

    private var isLoading: Bool {
        guard let states = vm.loadStates else { return true }
        return states.refresh is LoadStateLoading
    }

    /// All categories laid out in display order. Excludes `UNCATEGORIZED`.
    static let allCategories: [ItemCategory] = [
        .weapons, .ammo, .clothes, .fun, .items, .food, .components,
        .medical, .electrical, .tools, .construction, .resources, .world,
        .misc, .traps,
    ]

    private func prettyName(_ category: ItemCategory) -> String {
        let raw = category.name
        guard let first = raw.first else { return raw }
        return String(first) + raw.dropFirst().lowercased()
    }
}

// MARK: - Row

private struct ItemRow: View {

    let item: ItemSummary

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            AsyncImage(url: item.image.flatMap(URL.init(string:))) { phase in
                switch phase {
                case .success(let image):
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                default:
                    Image(systemName: "shippingbox")
                        .font(.title2)
                        .foregroundStyle(.secondary)
                }
            }
            .frame(width: 44, height: 44)

            VStack(alignment: .leading, spacing: 2) {
                Text(item.name ?? item.shortName ?? "Unknown")
                    .font(.headline)
                    .lineLimit(1)
                if !item.categories.isEmpty {
                    Text(item.categories.map { $0.name.capitalized }.joined(separator: " · "))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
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
