// Zero-dependency OCR for the screenshot validator: macOS Vision's
// VNRecognizeTextRequest, accurate mode, language correction OFF (the frames
// carry wire-caps like "BACKUP 2", "0412Z" and "CAPE CANAVERAL" that a language
// model "corrects"). Emits one JSON object per line:
//   {"text": "...", "confidence": 0.93, "box": [x, y, w, h]}   (normalized, origin bottom-left)
//
// Build once:  swiftc -O tools/ocr.swift -o tools/ocr
// Run:         tools/ocr frame.png [frame2.png ...]   → one JSON array per file, on stdout,
//              as {"file": "...", "lines": [...]} per line.
import Foundation
import Vision
import AppKit

func recognize(_ path: String) -> [[String: Any]] {
    guard let img = NSImage(contentsOfFile: path),
          let cg = img.cgImage(forProposedRect: nil, context: nil, hints: nil) else {
        return [["error": "cannot read \(path)"]]
    }
    let req = VNRecognizeTextRequest()
    req.recognitionLevel = .accurate
    req.usesLanguageCorrection = false
    // Languages come from the caller (RUSTHUB_OCR_LANGS, comma separated).
    // Hardcoding en-US meant a Polish caption or a Russian app screen read as
    // nothing at all, and the validator reported the caption "not legible"
    // when it was merely not English.
    if let env = ProcessInfo.processInfo.environment["RUSTHUB_OCR_LANGS"],
       !env.isEmpty {
        req.recognitionLanguages = env.split(separator: ",").map(String.init)
    } else {
        req.recognitionLanguages = ["en-US"]
    }
    let handler = VNImageRequestHandler(cgImage: cg, options: [:])
    do { try handler.perform([req]) } catch { return [["error": "\(error)"]] }
    var out: [[String: Any]] = []
    for obs in req.results ?? [] {
        guard let top = obs.topCandidates(1).first else { continue }
        let b = obs.boundingBox
        out.append(["text": top.string, "confidence": Double(top.confidence),
                    "box": [b.origin.x, b.origin.y, b.size.width, b.size.height]])
    }
    return out
}

var args = Array(CommandLine.arguments.dropFirst())
if args.first == "--languages" {
    let supported = (try? VNRecognizeTextRequest.supportedRecognitionLanguages(
        for: .accurate, revision: VNRecognizeTextRequestRevision3)) ?? []
    print(supported.joined(separator: " "))
    exit(0)
}
if args.isEmpty {
    FileHandle.standardError.write("usage: ocr <png> [png...]\n".data(using: .utf8)!)
    exit(2)
}
for path in args {
    let lines = recognize(path)
    let obj: [String: Any] = ["file": path, "lines": lines]
    let data = try! JSONSerialization.data(withJSONObject: obj, options: [])
    FileHandle.standardOutput.write(data)
    FileHandle.standardOutput.write("\n".data(using: .utf8)!)
}
