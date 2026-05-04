//
//  PrivacyPolicyView.swift
//  iosApp
//
//  Block 07 — Settings (legal). Renders the live privacy policy from
//  `Urls.PRIVACY_POLICY_URL` (shared object) inside a `WKWebView`.
//

import SwiftUI
import WebKit
import shared

struct PrivacyPolicyView: View {

    var body: some View {
        WebContentView(urlString: Urls.shared.PRIVACY_POLICY_URL)
            .navigationTitle("Privacy policy")
            .navigationBarTitleDisplayMode(.inline)
    }
}

struct TermsView: View {

    var body: some View {
        WebContentView(urlString: Urls.shared.TERMS_URL)
            .navigationTitle("Terms")
            .navigationBarTitleDisplayMode(.inline)
    }
}

/// Shared WKWebView wrapper used by both the privacy and terms screens.
struct WebContentView: UIViewRepresentable {

    let urlString: String

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        let webView = WKWebView(frame: .zero, configuration: config)
        webView.allowsBackForwardNavigationGestures = true
        webView.scrollView.alwaysBounceVertical = true
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        guard let url = URL(string: urlString) else { return }
        if webView.url == nil {
            webView.load(URLRequest(url: url))
        }
    }
}
