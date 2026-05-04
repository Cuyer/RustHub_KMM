//
//  SteamUserSearchSheet.swift
//  iosApp
//
//  Block 06 — Modal Steam-user picker presented from `RaidFormView`. Backed
//  by the form VM (the search state lives there) so we don't need a separate
//  Observable wrapper.
//

import SwiftUI
import shared

struct SteamUserSearchSheet: View {

    @ObservedObject var vm: ObservableRaidFormViewModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                searchField
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                results
            }
            .navigationTitle("Add players")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        vm.addFoundUsers()
                        dismiss()
                    }
                    .disabled(vm.state.selectedFoundIds.isEmpty)
                }
            }
        }
    }

    private var searchField: some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
            TextField("Vanity URL or Steam64 ID", text: queryBinding)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .onSubmit { vm.searchUsers() }
            if vm.state.searchLoading {
                ProgressView().scaleEffect(0.8)
            } else {
                Button("Search") { vm.searchUsers() }
                    .disabled(vm.state.searchQuery.isEmpty)
            }
        }
        .padding(.vertical, 8)
        .padding(.horizontal, 12)
        .background(Color.secondary.opacity(0.12))
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
    }

    @ViewBuilder
    private var results: some View {
        if vm.state.searchNotFound {
            VStack(spacing: 8) {
                Image(systemName: "person.crop.circle.badge.questionmark")
                    .font(.system(size: 44))
                    .foregroundStyle(.secondary)
                Text("No players found.")
                    .foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(.top, 40)
        } else {
            List {
                ForEach(Array(vm.state.foundUsers), id: \.steamId) { user in
                    SteamUserRow(
                        user: user,
                        isSelected: vm.state.selectedFoundIds.contains(user.steamId)
                    )
                    .contentShape(Rectangle())
                    .onTapGesture {
                        vm.toggleFoundUser(user.steamId)
                    }
                }
            }
            .listStyle(.plain)
        }
    }

    private var queryBinding: Binding<String> {
        Binding(get: { vm.state.searchQuery }, set: vm.setSearchQuery)
    }
}

private struct SteamUserRow: View {
    let user: SteamUser
    let isSelected: Bool

    var body: some View {
        HStack(spacing: 12) {
            AsyncImage(url: user.avatar.flatMap(URL.init(string:))) { image in
                image.resizable().aspectRatio(contentMode: .fit)
            } placeholder: {
                Circle().fill(Color.secondary.opacity(0.18))
            }
            .frame(width: 36, height: 36)
            .clipShape(Circle())

            VStack(alignment: .leading, spacing: 2) {
                Text(user.personaName ?? "Unknown")
                    .font(.subheadline.weight(.medium))
                Text(user.steamId)
                    .font(.caption2.monospaced())
                    .foregroundStyle(.secondary)
            }
            Spacer()
            if isSelected {
                Image(systemName: "checkmark.circle.fill")
                    .foregroundStyle(.tint)
            } else {
                Image(systemName: "circle")
                    .foregroundStyle(.tertiary)
            }
        }
    }
}
