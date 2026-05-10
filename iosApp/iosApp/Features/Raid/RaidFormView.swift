//
//  RaidFormView.swift
//  iosApp
//
//  Block 06 — Raid form. Create or edit a raid. Steam-user search opens in
//  a modal sheet (`SteamUserSearchSheet`).
//

import SwiftUI
import shared

struct RaidFormView: View {

    @StateObject private var vm: ObservableRaidFormViewModel
    @EnvironmentObject private var router: NavigationRouter

    init(raid: Raid? = nil) {
        _vm = StateObject(wrappedValue: ObservableRaidFormViewModel(raid: raid))
    }

    var body: some View {
        Form {
            Section("Details") {
                TextField("Raid name", text: nameBinding)
                if vm.state.nameError {
                    Text("Name is required")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
                TextField("Date & time (YYYY-MM-DD HH:MM)", text: dateTimeBinding)
                    .autocorrectionDisabled()
                    .keyboardType(.numbersAndPunctuation)
                TextField("Description (optional)", text: descriptionBinding, axis: .vertical)
                    .lineLimit(2...6)
            }

            playersSection

            Section("Notifications") {
                Toggle("Raid start reminder", isOn: reminderBinding)
                Toggle("Notify when offline → online", isOn: offlineToOnlineBinding)
                Toggle("Notify when online → offline", isOn: onlineToOfflineBinding)
            }

            Section {
                Button {
                    vm.save()
                } label: {
                    HStack {
                        if vm.state.isSaving { ProgressView() }
                        else { Text("Save raid").fontWeight(.semibold) }
                    }
                    .frame(maxWidth: .infinity)
                }
                .disabled(vm.state.isSaving)
            }
        }
        .navigationTitle(vm.state.id == nil ? "New raid" : "Edit raid")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: searchDialogBinding) {
            SteamUserSearchSheet(vm: vm)
        }
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
        .onAppear { vm.resume() }
    }

    @ViewBuilder
    private var playersSection: some View {
        Section {
            if vm.state.steamIds.isEmpty {
                Text("No Steam players added yet.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            } else {
                ForEach((vm.state.steamIds as? [String]) ?? [], id: \.self) { id in
                    HStack(spacing: 10) {
                        let user = (vm.state.knownUsers as? [String: SteamUser])?[id]
                        if let avatar = user?.avatar, let avatarURL = URL(string: avatar) {
                            AsyncImage(url: avatarURL) { image in
                                image.resizable().aspectRatio(contentMode: .fit)
                            } placeholder: {
                                Circle().fill(Color.secondary.opacity(0.18))
                            }
                            .frame(width: 32, height: 32)
                            .clipShape(Circle())
                        } else {
                            Image(systemName: "person.crop.circle")
                                .font(.title2)
                                .foregroundStyle(.secondary)
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            Text(user?.personaName ?? id)
                                .font(.subheadline)
                            Text(id)
                                .font(.caption2.monospaced())
                                .foregroundStyle(.tertiary)
                        }
                        Spacer()
                        Button(role: .destructive) {
                            vm.removeSteamId(id)
                        } label: {
                            Image(systemName: "minus.circle.fill")
                                .foregroundStyle(.red)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }

            Button {
                vm.openSearchDialog()
            } label: {
                Label("Add players", systemImage: "person.badge.plus")
            }
        } header: {
            Text("Players")
        } footer: {
            if vm.state.isPrefetchingUsers {
                HStack(spacing: 6) {
                    ProgressView().scaleEffect(0.7)
                    Text("Loading player profiles…").font(.caption)
                }
            }
        }
    }

    // MARK: - Bindings

    private var nameBinding: Binding<String> {
        Binding(get: { vm.state.name }, set: vm.setName)
    }
    private var dateTimeBinding: Binding<String> {
        Binding(get: { vm.state.dateTime }, set: vm.setDateTime)
    }
    private var descriptionBinding: Binding<String> {
        Binding(get: { vm.state.description_ }, set: vm.setDescription)
    }
    private var reminderBinding: Binding<Bool> {
        Binding(get: { vm.state.raidStartReminderEnabled }, set: vm.setRaidStartReminder)
    }
    private var offlineToOnlineBinding: Binding<Bool> {
        Binding(get: { vm.state.presenceOfflineToOnlineEnabled }, set: vm.setOfflineToOnline)
    }
    private var onlineToOfflineBinding: Binding<Bool> {
        Binding(get: { vm.state.presenceOnlineToOfflineEnabled }, set: vm.setOnlineToOffline)
    }
    private var searchDialogBinding: Binding<Bool> {
        Binding(
            get: { vm.state.searchDialogVisible },
            set: { newValue in if !newValue { vm.dismissSearch() } }
        )
    }
}
