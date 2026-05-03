//
//  SnackbarHost.swift
//  iosApp
//
//  Block 00 — Foundation. Surface for shared `SnackbarController` events.
//
//  The shared singleton exposes a `SharedFlow<SnackbarEvent>` (replay = 0,
//  buffer = 1, drop-oldest). The host subscribes once at app start and
//  animates a transient banner pinned to the bottom of the screen. The
//  optional `action` button on the banner re-invokes the Kotlin `() -> Unit`
//  attached to the event.
//
//  Wire it via the `.snackbarHost()` extension on the root TabView in
//  `ContentView.swift`.
//

import Combine
import SwiftUI
import shared

// MARK: - Internal model

/// Swift-side representation of a shared `SnackbarEvent`. We keep the Kotlin
/// `action` closure around verbatim so tapping the action invokes the same
/// behaviour as on Android.
private struct VisibleSnack: Identifiable, Equatable {
    let id = UUID()
    let message: String
    let actionName: String?
    let action: (() -> Void)?
    let durationSeconds: TimeInterval
    let isLongText: Bool

    static func == (lhs: VisibleSnack, rhs: VisibleSnack) -> Bool {
        return lhs.id == rhs.id
    }
}

// MARK: - Host view-model

@MainActor
private final class SnackbarHostModel: ObservableObject {

    @Published var current: VisibleSnack?

    private var subscription: Closeable?
    private var dismissTask: Task<Void, Never>?

    func start() {
        guard subscription == nil else { return }
        subscription = FlowsKt.subscribe(
            flow: SnackbarController.shared.events
        ) { [weak self] value in
            guard let self = self else { return }
            guard let event = value as? SnackbarEvent else { return }
            Task { @MainActor [weak self] in
                self?.show(event)
            }
        }
    }

    func stop() {
        subscription?.close()
        subscription = nil
        dismissTask?.cancel()
        dismissTask = nil
    }

    func dismiss() {
        dismissTask?.cancel()
        dismissTask = nil
        withAnimation(.easeInOut(duration: 0.2)) {
            current = nil
        }
    }

    private func show(_ event: SnackbarEvent) {
        let snack = VisibleSnack(
            message: event.message,
            actionName: event.action?.name,
            action: event.action.map { kotlinAction in
                return { kotlinAction.action() }
            },
            durationSeconds: Self.seconds(for: event.duration),
            isLongText: event.type == .longText
        )

        withAnimation(.easeInOut(duration: 0.2)) {
            current = snack
        }

        dismissTask?.cancel()
        if snack.durationSeconds > 0 {
            let target = snack.id
            dismissTask = Task { [weak self] in
                try? await Task.sleep(nanoseconds: UInt64(snack.durationSeconds * 1_000_000_000))
                guard !Task.isCancelled else { return }
                await MainActor.run {
                    guard let self = self else { return }
                    if self.current?.id == target {
                        self.dismiss()
                    }
                }
            }
        }
    }

    /// `Duration.SHORT/LONG/INDEFINITE` → seconds. INDEFINITE returns `0`,
    /// meaning the host will not auto-dismiss; the user must tap the action
    /// or another snack must take its place.
    private static func seconds(for duration: Duration) -> TimeInterval {
        switch duration {
        case .short:      return 2.5
        case .long:       return 4.5
        case .indefinite: return 0
        default:          return 2.5
        }
    }
}

// MARK: - Banner view

private struct SnackbarBanner: View {

    let snack: VisibleSnack
    let onActionTap: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            Text(snack.message)
                .font(.subheadline)
                .foregroundStyle(.white)
                .lineLimit(snack.isLongText ? 6 : 2)
                .frame(maxWidth: .infinity, alignment: .leading)

            if let actionName = snack.actionName, snack.action != nil {
                Button(actionName) {
                    onActionTap()
                }
                .font(.subheadline.bold())
                .foregroundStyle(.yellow)
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(Color.black.opacity(0.85))
        )
        .padding(.horizontal, 16)
        .padding(.bottom, 16)
        .onTapGesture {
            onDismiss()
        }
        .transition(.move(edge: .bottom).combined(with: .opacity))
    }
}

// MARK: - Public host

struct SnackbarHost: View {

    @StateObject private var model = SnackbarHostModel()

    var body: some View {
        VStack {
            Spacer()
            if let snack = model.current {
                SnackbarBanner(
                    snack: snack,
                    onActionTap: {
                        snack.action?()
                        model.dismiss()
                    },
                    onDismiss: {
                        model.dismiss()
                    }
                )
                .id(snack.id)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
        .allowsHitTesting(model.current != nil)
        .onAppear { model.start() }
        .onDisappear { model.stop() }
    }
}

// MARK: - View extension

extension View {

    /// Overlay the shared snackbar host on top of `self`. Apply once on the
    /// root view (e.g. the `TabView` in `ContentView`).
    func snackbarHost() -> some View {
        self.overlay(alignment: .bottom) {
            SnackbarHost()
                .ignoresSafeArea(.keyboard)
        }
    }
}
