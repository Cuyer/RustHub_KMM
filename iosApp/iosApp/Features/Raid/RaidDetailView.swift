//
//  RaidDetailView.swift
//  iosApp
//
//  Block 06 — Raid detail. Shows raid info (date, countdown), a player list
//  with Steam presence timeline bars, presence-window selector (24/48/72h),
//  and edit / delete toolbar buttons.
//

import SwiftUI
import shared

struct RaidDetailView: View {

    @StateObject private var vm: ObservableRaidDetailViewModel
    @EnvironmentObject private var router: NavigationRouter

    @State private var showDeleteConfirm = false

    init(raid: Raid) {
        _vm = StateObject(wrappedValue: ObservableRaidDetailViewModel(raid: raid))
    }

    var body: some View {
        content
            .navigationTitle(vm.state.raid.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button { vm.edit() } label: {
                        Image(systemName: "pencil")
                    }
                    Button(role: .destructive) {
                        showDeleteConfirm = true
                    } label: {
                        Image(systemName: "trash")
                    }
                    .disabled(vm.state.isDeleting)
                }
            }
            .confirmationDialog(
                "Delete raid?",
                isPresented: $showDeleteConfirm,
                titleVisibility: .visible
            ) {
                Button("Delete", role: .destructive) { vm.delete() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This action cannot be undone.")
            }
            .refreshable { vm.refresh() }
            .onReceive(vm.uiEvents) { event in
                _ = handle(event, router: router)
            }
            .navigationDestination(for: AppRoute.self) { route in
                AppRouteView(route: route)
            }
            .onAppear { vm.refresh(initial: true) }
    }

    // MARK: - Content

    @ViewBuilder
    private var content: some View {
        if vm.state.isInitialLoading {
            ProgressView()
                .controlSize(.large)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    raidInfoCard
                    offlineBanner
                    playersHeader
                    playersList
                    if !vm.state.raid.steamIds.isEmpty {
                        presenceWindowSelector
                        presenceLegend
                        presenceDisclaimer
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
        }
    }

    // MARK: - Raid info card

    private var raidInfoCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label(vm.state.formattedRaidDateTime, systemImage: "calendar")
                .font(.title3.weight(.semibold))
            Text(vm.state.timeToRaidText)
                .font(.body)
                .foregroundStyle(.secondary)
            if let desc = vm.state.raid.description_,
               !desc.isEmpty {
                Divider()
                Text(desc)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(Color(.secondarySystemGroupedBackground))
        )
    }

    // MARK: - Offline banner

    @ViewBuilder
    private var offlineBanner: some View {
        if !vm.state.isConnected {
            HStack(spacing: 10) {
                Image(systemName: "wifi.slash")
                    .foregroundStyle(.orange)
                Text("You're offline. Showing cached raid details.")
                    .font(.subheadline)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.orange.opacity(0.12))
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
    }

    // MARK: - Players

    private var playersHeader: some View {
        Text("Players")
            .font(.headline)
    }

    @ViewBuilder
    private var playersList: some View {
        let steamIds = Array(vm.state.raid.steamIds)
        if steamIds.isEmpty {
            Text("No players added to this raid.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .padding(.vertical, 8)
        } else {
            VStack(spacing: 12) {
                ForEach(steamIds, id: \.self) { steamId in
                    PlayerCard(
                        steamId: steamId,
                        user: userFor(steamId),
                        presenceEntries: presenceFor(steamId),
                        fromEpoch: vm.state.presenceFromEpochSeconds,
                        toEpoch: vm.state.presenceToEpochSeconds
                    )
                }
            }
        }
    }

    // MARK: - Presence window selector

    private var presenceWindowSelector: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(vm.state.presenceWindowLabel)
                .font(.subheadline)
                .foregroundStyle(.secondary)
            HStack(spacing: 8) {
                ForEach([24, 48, 72], id: \.self) { hours in
                    let selected = Int(vm.state.presenceWindowHours) == hours
                    Button {
                        vm.selectPresenceWindow(Int32(hours))
                    } label: {
                        Text("\(hours)h")
                            .font(.subheadline.weight(.medium))
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                            .background(
                                Capsule()
                                    .fill(selected ? Color.accentColor : Color(.tertiarySystemFill))
                            )
                            .foregroundStyle(selected ? .white : .primary)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    // MARK: - Legend

    private var presenceLegend: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Presence legend")
                .font(.subheadline.weight(.medium))
            LazyVGrid(columns: [
                GridItem(.flexible()),
                GridItem(.flexible()),
            ], alignment: .leading, spacing: 8) {
                legendDot(color: PersonaStateColor.online, label: "Online")
                legendDot(color: PersonaStateColor.busy, label: "Busy")
                legendDot(color: PersonaStateColor.away, label: "Away")
                legendDot(color: PersonaStateColor.snooze, label: "Snooze")
                legendDot(color: PersonaStateColor.lookingToTrade, label: "Looking to trade")
                legendDot(color: PersonaStateColor.lookingToPlay, label: "Looking to play")
                legendDot(color: PersonaStateColor.offline, label: "Offline")
                legendDot(color: PersonaStateColor.unknown, label: "Unknown")
            }
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(Color(.secondarySystemGroupedBackground))
        )
    }

    private func legendDot(color: Color, label: String) -> some View {
        HStack(spacing: 6) {
            Circle().fill(color).frame(width: 10, height: 10)
            Text(label).font(.caption)
        }
    }

    // MARK: - Disclaimer

    private var presenceDisclaimer: some View {
        Text("Presence data is collected hourly and may not reflect real-time status. Data older than 72 hours is automatically purged.")
            .font(.caption2)
            .foregroundStyle(.tertiary)
            .padding(.bottom, 8)
    }

    // MARK: - Helpers

    private func userFor(_ steamId: String) -> SteamUser? {
        // `users` is Map<String, SteamUserLookup> now, not Map<String, SteamUser?>. The old
        // conditional cast failed for every entry and silently returned nil for every player.
        guard let lookup = (vm.state.users as? [String: SteamUserLookup])?[steamId] else {
            return nil
        }
        return lookup.user
    }

    private func presenceFor(_ steamId: String) -> [SteamPresenceEntry] {
        guard let map = vm.state.presence as? [String: [SteamPresenceEntry]] else {
            return []
        }
        return map[steamId] ?? []
    }
}

// MARK: - Player card

private struct PlayerCard: View {

    let steamId: String
    let user: SteamUser?
    let presenceEntries: [SteamPresenceEntry]
    let fromEpoch: Int64
    let toEpoch: Int64

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                avatar
                VStack(alignment: .leading, spacing: 2) {
                    Text(user?.personaName ?? steamId)
                        .font(.subheadline.weight(.medium))
                        .lineLimit(1)
                    Text(steamId)
                        .font(.caption2.monospaced())
                        .foregroundStyle(.tertiary)
                }
                Spacer()
                if let user = user {
                    personaStateBadge(state: Int(user.personaState))
                }
            }
            PresenceTimelineBar(
                entries: presenceEntries,
                fromEpoch: fromEpoch,
                toEpoch: toEpoch
            )
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(Color(.secondarySystemGroupedBackground))
        )
    }

    @ViewBuilder
    private var avatar: some View {
        if let urlString = user?.avatar,
           let url = URL(string: urlString) {
            AsyncImage(url: url) { image in
                image.resizable().aspectRatio(contentMode: .fill)
            } placeholder: {
                Circle().fill(Color.secondary.opacity(0.18))
            }
            .frame(width: 44, height: 44)
            .clipShape(Circle())
        } else {
            Image(systemName: "person.crop.circle.fill")
                .font(.system(size: 36))
                .foregroundStyle(.secondary)
                .frame(width: 44, height: 44)
        }
    }

    private func personaStateBadge(state: Int) -> some View {
        Text(PersonaStateColor.label(for: state))
            .font(.caption2.weight(.medium))
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(
                Capsule()
                    .fill(PersonaStateColor.color(for: state).opacity(0.2))
            )
            .foregroundStyle(PersonaStateColor.color(for: state))
    }
}

// MARK: - Presence timeline bar

struct PresenceTimelineBar: View {

    let entries: [SteamPresenceEntry]
    let fromEpoch: Int64
    let toEpoch: Int64

    var body: some View {
        if toEpoch <= fromEpoch {
            Text("No presence data")
                .font(.caption2)
                .foregroundStyle(.tertiary)
        } else {
            let slots = buildSlots()
            VStack(spacing: 2) {
                GeometryReader { geo in
                    HStack(spacing: 1) {
                        ForEach(slots.indices, id: \.self) { i in
                            let color = PersonaStateColor.color(for: slots[i])
                            RoundedRectangle(cornerRadius: 1)
                                .fill(color)
                        }
                    }
                }
                .frame(height: 12)
                .clipShape(RoundedRectangle(cornerRadius: 3))

                HStack {
                    Text(timeLabel(fromEpoch))
                    Spacer()
                    Text(timeLabel((fromEpoch + toEpoch) / 2))
                    Spacer()
                    Text(timeLabel(toEpoch))
                }
                .font(.caption2.monospaced())
                .foregroundStyle(.tertiary)
            }
        }
    }

    private func buildSlots() -> [Int] {
        let totalHours = Int((toEpoch - fromEpoch) / 3600)
        guard totalHours > 0 else { return [] }

        // Index entries by hour epoch
        var lookup: [Int64: Int] = [:]
        for entry in entries {
            lookup[entry.hourEpochSeconds] = Int(entry.personaState)
        }

        var slots = [Int]()
        for h in 0..<totalHours {
            let hourEpoch = fromEpoch + Int64(h) * 3600
            slots.append(lookup[hourEpoch] ?? -1)
        }
        return slots
    }

    private func timeLabel(_ epoch: Int64) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(epoch))
        let fmt = DateFormatter()
        fmt.dateFormat = "HH:mm"
        return fmt.string(from: date)
    }
}

// MARK: - Persona state colors

enum PersonaStateColor {
    static let online = Color(red: 0.298, green: 0.686, blue: 0.314)       // #4CAF50
    static let busy = Color(red: 0.957, green: 0.263, blue: 0.212)         // #F44336
    static let away = Color(red: 1.0, green: 0.757, blue: 0.027)           // #FFC107
    static let snooze = Color(red: 1.0, green: 0.718, blue: 0.302)         // #FFB74D
    static let lookingToTrade = Color(red: 0.392, green: 0.710, blue: 0.965) // #64B5F6
    static let lookingToPlay = Color(red: 0.584, green: 0.459, blue: 0.804)  // #9575CD
    static let offline = Color(red: 0.459, green: 0.459, blue: 0.459)      // #757575
    static let unknown = Color(.tertiarySystemFill)

    static func color(for state: Int) -> Color {
        switch state {
        case 0: return offline
        case 1: return online
        case 2: return busy
        case 3: return away
        case 4: return snooze
        case 5: return lookingToTrade
        case 6: return lookingToPlay
        default: return unknown
        }
    }

    static func label(for state: Int) -> String {
        switch state {
        case 0: return "Offline"
        case 1: return "Online"
        case 2: return "Busy"
        case 3: return "Away"
        case 4: return "Snooze"
        case 5: return "Trading"
        case 6: return "Playing"
        default: return "Unknown"
        }
    }
}
