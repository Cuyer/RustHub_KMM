//
//  AboutView.swift
//  iosApp
//
//  Block 08 — About. Static info screen: app logo, version, website link,
//  bug report / feature suggestion email links, open-source licenses,
//  and Facepunch disclaimer.
//

import SwiftUI
import shared

struct AboutView: View {

    private let version: String = {
        let v = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "?"
        let b = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "?"
        return "\(v) (\(b))"
    }()

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                logo
                appInfo
                Divider().padding(.horizontal, 32)
                links
                Divider().padding(.horizontal, 32)
                disclaimer
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 32)
            .frame(maxWidth: .infinity)
        }
        .navigationTitle("About")
        .navigationBarTitleDisplayMode(.inline)
    }

    // MARK: - Sections

    private var logo: some View {
        Image(systemName: "shield.lefthalf.filled")
            .font(.system(size: 72))
            .foregroundStyle(.tint)
    }

    private var appInfo: some View {
        VStack(spacing: 6) {
            Text("RustHub")
                .font(.title2.weight(.bold))
            Text("Version \(version)")
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
    }

    private var links: some View {
        VStack(spacing: 0) {
            linkRow(
                icon: "globe",
                title: "Website",
                action: { openURL("https://rusthub.me") }
            )
            Divider().padding(.leading, 44)
            linkRow(
                icon: "ladybug",
                title: "Report a bug",
                action: { openEmail(subject: "RustHub - bug report") }
            )
            Divider().padding(.leading, 44)
            linkRow(
                icon: "lightbulb",
                title: "Suggest a feature",
                action: { openEmail(subject: "RustHub - feature suggestion") }
            )
            Divider().padding(.leading, 44)
            linkRow(
                icon: "doc.text",
                title: "Open source licenses",
                action: { openURL("https://rusthub.me/licenses") }
            )
        }
    }

    private var disclaimer: some View {
        Text("RustHub is not affiliated with, endorsed, or sponsored by Facepunch Studios. All trademarks and registered trademarks are the property of their respective owners.")
            .font(.caption2)
            .foregroundStyle(.tertiary)
            .multilineTextAlignment(.center)
            .padding(.horizontal, 16)
    }

    // MARK: - Helpers

    private func linkRow(
        icon: String,
        title: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .frame(width: 24)
                    .foregroundStyle(.tint)
                Text(title)
                    .foregroundStyle(.primary)
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundStyle(.tertiary)
            }
            .padding(.vertical, 14)
            .padding(.horizontal, 4)
        }
        .buttonStyle(.plain)
    }

    private func openURL(_ string: String) {
        guard let url = URL(string: string) else { return }
        UIApplication.shared.open(url)
    }

    private func openEmail(subject: String) {
        let encoded = subject.addingPercentEncoding(
            withAllowedCharacters: .urlQueryAllowed
        ) ?? subject
        let mailto = "mailto:rusthubapp@gmail.com?subject=\(encoded)"
        if let url = URL(string: mailto) {
            UIApplication.shared.open(url)
        }
    }
}
