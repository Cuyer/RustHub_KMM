//
//  RaidSchedulerView.swift
//  iosApp
//
//  Block 06 — Raid scheduler. List of upcoming raids with add / delete /
//  edit affordances. Tapping a raid pushes the detail screen.
//

import SwiftUI
import shared

struct RaidSchedulerView: View {

    @StateObject private var vm = ObservableRaidSchedulerViewModel()
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        content
            .navigationTitle("Raids")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        vm.addRaid()
                    } label: {
                        Image(systemName: "plus")
                    }
                }
            }
            .refreshable {
                vm.refresh()
            }
            .onReceive(vm.uiEvents) { event in
                _ = handle(event, router: router)
            }
            .navigationDestination(for: AppRoute.self) { route in
                AppRouteView(route: route)
            }
            .onAppear { vm.resume() }
    }

    @ViewBuilder
    private var content: some View {
        if vm.state.isInitialLoading {
            ProgressView()
                .controlSize(.large)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if vm.state.raids.isEmpty {
            emptyState
        } else {
            list
        }
    }

    private var emptyState: some View {
        VStack(spacing: 12) {
            Image(systemName: "calendar")
                .font(.system(size: 56))
                .foregroundStyle(.secondary)
            Text("No raids scheduled")
                .font(.headline)
            Text("Tap + to plan your first raid.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var list: some View {
        List {
            ForEach(Array(vm.state.raids), id: \.id) { raid in
                RaidRow(raid: raid)
                    .contentShape(Rectangle())
                    .onTapGesture { vm.tap(raid) }
                    .swipeActions(edge: .trailing, allowsFullSwipe: true) {
                        Button(role: .destructive) {
                            vm.swipe(id: raid.id)
                        } label: {
                            Label("Delete", systemImage: "trash")
                        }
                    }
            }
        }
        .listStyle(.plain)
    }
}

private struct RaidRow: View {
    let raid: Raid

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text(raid.name)
                    .font(.headline)
                    .lineLimit(1)
                Text(raid.dateTime.description())
                    .font(.subheadline.monospaced())
                    .foregroundStyle(.secondary)
                if let description = raid.description_, !description.isEmpty {
                    Text(description)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 4) {
                Image(systemName: "person.3")
                    .foregroundStyle(.secondary)
                Text("\(raid.steamIds.count)")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            Image(systemName: "chevron.right")
                .font(.caption)
                .foregroundStyle(.tertiary)
        }
        .padding(.vertical, 4)
    }
}
