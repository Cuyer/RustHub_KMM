//
//  ServerDetailsView.swift
//  iosApp
//
//  Block 03 — Server detail. Renders the sectioned `ServerDetailsState` from
//  the shared VM. Mirrors the Android Compose detail screen at a high level
//  (general info / settings / description / map info), with iOS-native
//  affordances (toggle / share / copy buttons).
//

import SwiftUI
import shared

struct ServerDetailsView: View {

    @StateObject private var vm: ObservableServerDetailsViewModel
    @EnvironmentObject private var router: NavigationRouter

    init(id: Int64, name: String) {
        _vm = StateObject(wrappedValue: ObservableServerDetailsViewModel(id: id, name: name))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if vm.state.isLoading && vm.state.details == nil {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                } else {
                    sections
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .navigationTitle(vm.state.serverName ?? "Server")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button {
                    vm.share()
                } label: {
                    Image(systemName: "square.and.arrow.up")
                }
                Button {
                    vm.toggleFavourite()
                } label: {
                    Image(
                        systemName: (vm.state.details?.isFavorite?.boolValue ?? false)
                            ? "star.fill"
                            : "star"
                    )
                }
            }
        }
        .onReceive(vm.uiEvents) { event in
            _ = handle(event, router: router)
        }
    }

    @ViewBuilder
    private var sections: some View {
        if let general = vm.state.sections.generalInfo {
            generalInfoSection(general)
        }

        subscribeButton

        if let settings = vm.state.sections.settings {
            simpleSection(title: settings.title, cells: Array(settings.cells))
        }

        if let map = vm.state.sections.mapInfo {
            mapInfoSection(map)
        }

        if let description = vm.state.sections.description_ {
            descriptionSection(description)
        }
    }

    private var subscribeButton: some View {
        let isSubscribed = vm.state.details?.isSubscribed?.boolValue ?? false
        return Button {
            vm.subscribe()
        } label: {
            HStack {
                Image(systemName: isSubscribed ? "bell.fill" : "bell")
                Text(isSubscribed ? "Unsubscribe from wipe alerts" : "Subscribe to wipe alerts")
                    .fontWeight(.semibold)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
        }
        .buttonStyle(.borderedProminent)
        .disabled(vm.state.details == nil)
    }

    // MARK: - Section builders

    private func generalInfoSection(_ section: ServerGeneralInfoSectionUi) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(section.title)
                .font(.title3.weight(.semibold))

            if let header = section.headerImage {
                AsyncImage(url: URL(string: header)) { image in
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fill)
                } placeholder: {
                    Rectangle().fill(Color.secondary.opacity(0.18))
                }
                .frame(height: 160)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            }

            cellGrid(Array(section.cells))

            if let ip = section.ipAddress {
                Button {
                    vm.saveToClipboard(ip)
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "doc.on.doc")
                        Text("client.connect \(ip)")
                            .font(.caption.monospaced())
                            .lineLimit(1)
                            .truncationMode(.middle)
                        Spacer()
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .fill(Color.secondary.opacity(0.12))
                    )
                }
                .buttonStyle(.plain)
            }

            if let website = section.website, let url = URL(string: website.website) {
                Link(destination: url) {
                    HStack {
                        Image(systemName: "link")
                        Text(website.label)
                        Spacer()
                    }
                }
            }
        }
    }

    private func simpleSection(title: String, cells: [ServerDetailCellUi]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title)
                .font(.title3.weight(.semibold))
            cellGrid(cells)
        }
    }

    private func mapInfoSection(_ section: ServerMapInfoSectionUi) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(section.title)
                .font(.title3.weight(.semibold))

            if let mapImage = section.mapImage {
                AsyncImage(url: URL(string: mapImage)) { image in
                    image
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                } placeholder: {
                    Rectangle().fill(Color.secondary.opacity(0.18))
                }
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .onTapGesture { vm.showMap() }
            }

            cellGrid(Array(section.cells))

            if let mapUrl = section.mapUrl, let url = URL(string: mapUrl.website) {
                Link(destination: url) {
                    HStack {
                        Image(systemName: "map")
                        Text(mapUrl.alias ?? mapUrl.label)
                        Spacer()
                    }
                }
            }
        }
    }

    private func descriptionSection(_ section: ServerDescriptionSectionUi) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(section.title)
                .font(.title3.weight(.semibold))
            // The shared model is HTML. For now we render the raw string;
            // a follow-up can swap in a proper attributed-string rendering.
            Text(section.html)
                .font(.body)
                .foregroundStyle(.secondary)
        }
    }

    private func cellGrid(_ cells: [ServerDetailCellUi]) -> some View {
        let columns = [GridItem(.flexible()), GridItem(.flexible())]
        return LazyVGrid(columns: columns, alignment: .leading, spacing: 12) {
            ForEach(Array(cells.enumerated()), id: \.offset) { _, cell in
                VStack(alignment: .leading, spacing: 2) {
                    Text(cell.label)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text(cell.value)
                        .font(.body)
                        .foregroundStyle(toneColor(for: cell.tone))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    private func toneColor(for tone: ServerDetailValueTone) -> Color {
        switch tone {
        case .success: return .green
        case .error:   return .red
        default:       return .primary
        }
    }
}
