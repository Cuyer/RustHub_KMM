//
//  SharedRes+Swift.swift
//  iosApp
//
//  Block 00 — Foundation. Swift-side convenience extensions for Moko
//  Resources types so SwiftUI screens can read shared strings and images
//  without going through `StringDescKt.desc(...)` / `toUIImage()` boilerplate.
//
//  Usage (from any SwiftUI view):
//      Text(SharedRes().strings.server_list_title.localized())
//      Image(uiImage: SharedRes().images.flags_de.uiImage())
//
//  Notes
//  - Moko 0.26.x exposes `StringResource.desc()` and `StringDesc.localized()`
//    on iOS. We wrap them as a single instance method so call sites match
//    the conventions documented in `shared/conventions.md`.
//  - For formatted strings, prefer the shared `StringProvider` Koin singleton
//    (`KoinDI.shared.koin.get(...)`) — it already handles vararg arguments
//    and is what every shared VM uses.
//

import Foundation
import UIKit
import shared

// MARK: - Strings

extension StringResource {

    /// Localized rendering of this string for the current iOS locale.
    /// Equivalent to Compose's `stringResource(SharedRes.strings.foo)`.
    func localized() -> String {
        return ResourceStringDesc(stringRes: self).localized()
    }

    /// Localized rendering with positional `args`. Mirrors Moko's
    /// `StringResource.format(*args).localized()`.
    func localized(_ args: Any...) -> String {
        let typed: [Any] = args.map { $0 as? AnyObject ?? NSNull() }
        return ResourceFormattedStringDesc(stringRes: self, args: typed).localized()
    }
}

// MARK: - Images

extension shared.ImageResource {

    /// Resolve this Moko image to a `UIImage`. Returns an empty `UIImage` if
    /// the resource cannot be loaded — call sites should treat the result as
    /// always non-nil so SwiftUI `Image(uiImage:)` initialisers stay simple.
    func uiImage() -> UIImage {
        return self.toUIImage() ?? UIImage()
    }
}

// MARK: - SwiftUI sugar

import SwiftUI

extension Text {

    /// Convenience initialiser: `Text(SharedRes().strings.foo)` reads the
    /// localized value directly without sprinkling `.localized()` everywhere.
    init(_ resource: StringResource) {
        self.init(resource.localized())
    }
}

extension Image {

    /// Convenience initialiser: `Image(resource: SharedRes().images.flags_de)`
    /// resolves the Moko image to a `UIImage` and forwards it to
    /// `Image(uiImage:)`.
    init(resource: shared.ImageResource) {
        self.init(uiImage: resource.uiImage())
    }
}
