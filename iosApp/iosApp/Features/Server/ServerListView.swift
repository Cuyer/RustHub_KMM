//
//  ServerListView.swift
//  iosApp
//
//  Block 03 — Server. Replaces the placeholder list in `Navigation.swift`.
//
//  Layout
//   - `.searchable(text:)` bound to `vm.state.query`, debounced through the
//     shared `OnSearch` action (the VM saves the query into search history).
//   - A toolbar button opens a filter sheet that mirrors the Android filter
//     side-sheet. The sheet body is a placeholder for now — wiring every
//     dropdown / checkbox / range option from `FilterUi` is its own pass and
//     will be picked up in a follow-up; the sheet structure is in place so
//     the wiring can be filled in without touching the list view itself.
//   - The list itself is rendered from `vm.items` — the snapshot of the
//     paging presenter built in block 03's `IosPagingPresenter`.
//   - Tapping a row pushes `.serverDetails(id:name:)` onto the Servers tab's
//     stack via `NavigationRouter`.
//   - A long-press copies the server's IP via `OnLongServerClick`.
//   - `OnScrollToIndex` events from the VM scroll the proxy back to the top
//     after filter / search changes.
//

import SwiftUI
import shared

struct ServerListView: View {

    @StateObject private var vm = ObservableServerViewModel()
    @EnvironmentObject private var router: NavigationRouter

    @State private var showFilters = false
    @State private var localSearch: String = ""

    var body: some View {
        ScrollViewReader { proxy in
            content
                .navigationTitle("Servers")
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            showFilters = true
                        } label: {
                            Label(
                                "Filters",
                                systemImage: vm.state.activeFiltersCount > 0
                                    ? "line.3.horizontal.decrease.circle.fill"
                                    : "line.3.horizontal.decrease.circle"
                            )
                        }
                    }
                }
                .searchable(text: $localSearch, prompt: "Search servers")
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
                .sheet(isPresented: $showFilters) {
                    ServerFilterSheet(vm: vm)
                }
                .onReceive(vm.uiEvents) { event in
                    switch handle(event, router: router) {
                    case .handled:
                        break
                    case .scrollToIndex(let i):
                        if let firstId = vm.items.first?.id {
                            withAnimation { proxy.scrollTo(firstId, anchor: .top) }
                        } else {
                            // Fall back: nothing to scroll to.
                            _ = i
                        }
                    }
                }
                .onAppear {
                    if localSearch != vm.state.query {
                        localSearch = vm.state.query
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
            emptyState
        } else {
            list
        }
    }

    private var emptyState: some View {
        VStack(spacing: 12) {
            Image(systemName: "server.rack")
                .font(.system(size: 56))
                .foregroundStyle(.secondary)
            Text("No servers match your filters")
                .font(.headline)
            Button("Clear filters") { vm.clearFilters() }
                .buttonStyle(.bordered)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var list: some View {
        List {
            ForEach(vm.items, id: \.id) { item in
                ServerRow(item: item)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        guard let id = item.id else { return }
                        vm.tapServer(id: Int64(truncating: id), name: item.name)
                    }
                    .contextMenu {
                        if let ip = item.serverIp {
                            Button("Copy IP") {
                                vm.longPressServer(ipAddress: ip)
                            }
                        }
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
}

// MARK: - Row

private struct ServerRow: View {

    let item: ServerListItemUi

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            statusIndicator
            VStack(alignment: .leading, spacing: 4) {
                Text(item.name)
                    .font(.headline)
                    .lineLimit(2)
                if !item.labels.isEmpty {
                    HStack(spacing: 6) {
                        ForEach(item.labels, id: \.self) { label in
                            Text(label)
                                .font(.caption2)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(Color.secondary.opacity(0.18))
                                .clipShape(Capsule())
                        }
                    }
                }
                if !item.details.isEmpty {
                    Text(item.details.map { "\($0.title): \($0.value)" }.joined(separator: " · "))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }
            }
            Spacer()
        }
        .padding(.vertical, 6)
    }

    private var statusIndicator: some View {
        Circle()
            .fill(item.isOnline ? Color.green : Color.red)
            .frame(width: 10, height: 10)
            .padding(.top, 6)
    }
}

// MARK: - Filter sheet (skeleton — to be expanded in a follow-up)

private struct ServerFilterSheet: View {

    @ObservedObject var vm: ObservableServerViewModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section("Quick filter") {
                    Picker("Show", selection: filterBinding) {
                        Text("All").tag(ServerFilter.all)
                        Text("Favourites").tag(ServerFilter.favourites)
                        Text("Subscribed").tag(ServerFilter.subscribed)
                    }
                    .pickerStyle(.segmented)
                }
                Section {
                    Button("Clear all filters", role: .destructive) {
                        vm.clearFilters()
                        dismiss()
                    }
                }
                if vm.state.isLoadingFilters {
                    Section { ProgressView() }
                }
            }
            .navigationTitle("Filters")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }

    private var filterBinding: Binding<ServerFilter> {
        Binding(
            get: { vm.state.selectedFilter },
            set: { vm.onAction(ServerActionOnFilterChange(filter: $0)) }
        )
    }
}

