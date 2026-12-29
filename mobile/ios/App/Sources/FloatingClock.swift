import AVFoundation
import AVKit
import SwiftUI
import UIKit

/// Yüzen saat (rakip analizi listesi #80; Android'de diğer uygulamaların üstünde pencere): resim içinde resim
/// penceresinde saat. Saat her saniye bir görüntü olarak çizilir ve AVSampleBufferDisplayLayer'a verilir; pencere
/// sistemin PiP penceresidir (sürüklenir, küçülür, kenara itilir). Arka plan ses modu (Info.plist) PiP'i de kapsar;
/// ses çalınmaz.
@MainActor
final class FloatingClock: NSObject, ObservableObject {
    static let shared = FloatingClock()

    let layer = AVSampleBufferDisplayLayer()
    @Published private(set) var active = false
    private var pip: AVPictureInPictureController?
    private var timer: Timer?
    private var observation: NSKeyValueObservation?

    static var supported: Bool { AVPictureInPictureController.isPictureInPictureSupported() }

    private static let size = CGSize(width: 480, height: 180)

    override init() {
        super.init()
        layer.videoGravity = .resizeAspect
        layer.backgroundColor = UIColor.black.cgColor
        render()
    }

    /// Önizleme görünür olunca hazırlanır; dokunuşla başlar
    func prepare() {
        guard Self.supported, pip == nil else { return }
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .default, options: [.mixWithOthers])
        let source = AVPictureInPictureController.ContentSource(sampleBufferDisplayLayer: layer, playbackDelegate: self)
        let c = AVPictureInPictureController(contentSource: source)
        c.delegate = self
        c.canStartPictureInPictureAutomaticallyFromInline = false
        pip = c
        startTicking()
    }

    func toggle() {
        guard let pip else { return }
        if pip.isPictureInPictureActive {
            pip.stopPictureInPicture()
        } else {
            try? AVAudioSession.sharedInstance().setActive(true)
            pip.startPictureInPicture()
        }
    }

    private func startTicking() {
        guard timer == nil else { return }
        render()
        timer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { _ in
            MainActor.assumeIsolated { FloatingClock.shared.render() }
        }
    }

    /// Görünüm (`float.style`, Android'deki FloatStyle): analog, dijital (varsayılan), çevirmeli
    static let styleKey = "float.style"
    static let styles = ["analog", "digital", "flip"]
    static var style: String {
        let s = UserDefaults.standard.string(forKey: styleKey) ?? "digital"
        return styles.contains(s) ? s : "digital"
    }

    /// Saati bir kare olarak çizer (koyu zemin, açık rakamlar; 24/12 ayara göre; 29 Aralık 2026'dan beri üç görünüm)
    func render() {
        let h12 = UserDefaults.standard.bool(forKey: "h12")
        let now = Date()
        let cal = Calendar.current
        let hour = cal.component(.hour, from: now), minute = cal.component(.minute, from: now), second = cal.component(.second, from: now)
        let style = Self.style
        let size = Self.size
        let image = UIGraphicsImageRenderer(size: size, format: { let r = UIGraphicsImageRendererFormat(); r.scale = 1; return r }()).image { ctx in
            UIColor(red: 0.06, green: 0.07, blue: 0.10, alpha: 1).setFill()
            ctx.fill(CGRect(origin: .zero, size: size))
            let g = ctx.cgContext
            switch style {
            case "analog":
                let c = CGPoint(x: size.width / 2, y: size.height / 2), r = size.height / 2 - 8
                UIColor(white: 0.16, alpha: 1).setFill()
                g.fillEllipse(in: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r))
                g.setLineCap(.round)
                func line(_ deg: Double, _ from: CGFloat, _ to: CGFloat, _ w: CGFloat, _ color: UIColor) {
                    let a = deg * .pi / 180
                    g.setStrokeColor(color.cgColor); g.setLineWidth(w)
                    g.move(to: CGPoint(x: c.x + from * CGFloat(sin(a)), y: c.y - from * CGFloat(cos(a))))
                    g.addLine(to: CGPoint(x: c.x + to * CGFloat(sin(a)), y: c.y - to * CGFloat(cos(a))))
                    g.strokePath()
                }
                for i in 0..<12 { line(Double(i) * 30, r * (i % 3 == 0 ? 0.72 : 0.8), r * 0.9, i % 3 == 0 ? 5 : 3, .white) }
                line((Double(hour % 12) + Double(minute) / 60) * 30, 0, r * 0.5, 9, .white)
                line((Double(minute) + Double(second) / 60) * 6, 0, r * 0.75, 6, .white)
                let orange = UIColor(red: 0.94, green: 0.55, blue: 0.23, alpha: 1)
                line(Double(second) * 6, 0, r * 0.82, 3, orange)
                orange.setFill(); g.fillEllipse(in: CGRect(x: c.x - 6, y: c.y - 6, width: 12, height: 12))
            case "flip":
                let hh = h12 ? (hour % 12 == 0 ? 12 : hour % 12) : hour
                let parts = [String(format: "%02d", hh), String(format: "%02d", minute)]
                let gap: CGFloat = 16, cw: CGFloat = 170, ch: CGFloat = 150
                let left = (size.width - 2 * cw - gap) / 2, top = (size.height - ch) / 2
                let font = UIFont.monospacedDigitSystemFont(ofSize: 112, weight: .bold)
                let attrs: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: UIColor.white]
                for (i, p) in parts.enumerated() {
                    let rect = CGRect(x: left + CGFloat(i) * (cw + gap), y: top, width: cw, height: ch)
                    UIColor(white: 0.17, alpha: 1).setFill()
                    UIBezierPath(roundedRect: rect, cornerRadius: 18).fill()
                    let s = (p as NSString).size(withAttributes: attrs)
                    (p as NSString).draw(at: CGPoint(x: rect.midX - s.width / 2, y: rect.midY - s.height / 2), withAttributes: attrs)
                    UIColor(white: 0, alpha: 0.45).setFill()
                    g.fill(CGRect(x: rect.minX, y: rect.midY - 1.5, width: cw, height: 3))
                }
            default:
                let f = DateFormatter()
                f.locale = Locale(identifier: "en_US_POSIX")
                f.dateFormat = h12 ? "h:mm:ss a" : "HH:mm:ss"
                let text = f.string(from: now)
                let font = UIFont.monospacedDigitSystemFont(ofSize: h12 ? 88 : 104, weight: .semibold)
                let attrs: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: UIColor.white]
                let s = (text as NSString).size(withAttributes: attrs)
                (text as NSString).draw(at: CGPoint(x: (size.width - s.width) / 2, y: (size.height - s.height) / 2), withAttributes: attrs)
            }
        }
        guard let cg = image.cgImage, let buffer = Self.sampleBuffer(cg) else { return }
        if layer.status == .failed { layer.flush() }
        layer.enqueue(buffer)
    }

    private static func sampleBuffer(_ image: CGImage) -> CMSampleBuffer? {
        let w = image.width, h = image.height
        var pb: CVPixelBuffer?
        let attrs: [String: Any] = [kCVPixelBufferIOSurfacePropertiesKey as String: [String: Any](),
                                    kCVPixelBufferCGImageCompatibilityKey as String: true,
                                    kCVPixelBufferCGBitmapContextCompatibilityKey as String: true]
        guard CVPixelBufferCreate(kCFAllocatorDefault, w, h, kCVPixelFormatType_32BGRA, attrs as CFDictionary, &pb) == kCVReturnSuccess, let pb else { return nil }
        CVPixelBufferLockBaseAddress(pb, [])
        if let ctx = CGContext(data: CVPixelBufferGetBaseAddress(pb), width: w, height: h, bitsPerComponent: 8,
                               bytesPerRow: CVPixelBufferGetBytesPerRow(pb), space: CGColorSpaceCreateDeviceRGB(),
                               bitmapInfo: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue) {
            ctx.draw(image, in: CGRect(x: 0, y: 0, width: w, height: h))
        }
        CVPixelBufferUnlockBaseAddress(pb, [])
        var format: CMVideoFormatDescription?
        guard CMVideoFormatDescriptionCreateForImageBuffer(allocator: kCFAllocatorDefault, imageBuffer: pb, formatDescriptionOut: &format) == noErr,
              let format else { return nil }
        var timing = CMSampleTimingInfo(duration: .invalid, presentationTimeStamp: CMClockGetTime(CMClockGetHostTimeClock()), decodeTimeStamp: .invalid)
        var sample: CMSampleBuffer?
        guard CMSampleBufferCreateReadyWithImageBuffer(allocator: kCFAllocatorDefault, imageBuffer: pb, formatDescription: format,
                                                       sampleTiming: &timing, sampleBufferOut: &sample) == noErr, let sample else { return nil }
        if let atts = CMSampleBufferGetSampleAttachmentsArray(sample, createIfNecessary: true), CFArrayGetCount(atts) > 0 {
            let dict = unsafeBitCast(CFArrayGetValueAtIndex(atts, 0), to: CFMutableDictionary.self)
            CFDictionarySetValue(dict, Unmanaged.passUnretained(kCMSampleAttachmentKey_DisplayImmediately).toOpaque(),
                                 Unmanaged.passUnretained(kCFBooleanTrue).toOpaque())
        }
        return sample
    }
}

extension FloatingClock: AVPictureInPictureControllerDelegate {
    nonisolated func pictureInPictureControllerDidStartPictureInPicture(_ c: AVPictureInPictureController) {
        Task { @MainActor in FloatingClock.shared.active = true }
    }

    nonisolated func pictureInPictureControllerDidStopPictureInPicture(_ c: AVPictureInPictureController) {
        Task { @MainActor in FloatingClock.shared.active = false }
    }
}

extension FloatingClock: AVPictureInPictureSampleBufferPlaybackDelegate {
    nonisolated func pictureInPictureController(_ c: AVPictureInPictureController, setPlaying playing: Bool) {}

    /// Canlı akış: süresiz
    nonisolated func pictureInPictureControllerTimeRangeForPlayback(_ c: AVPictureInPictureController) -> CMTimeRange {
        CMTimeRange(start: .negativeInfinity, duration: .positiveInfinity)
    }

    nonisolated func pictureInPictureControllerIsPlaybackPaused(_ c: AVPictureInPictureController) -> Bool { false }

    nonisolated func pictureInPictureController(_ c: AVPictureInPictureController, didTransitionToRenderSize newRenderSize: CMVideoDimensions) {}

    nonisolated func pictureInPictureController(_ c: AVPictureInPictureController, skipByInterval skipInterval: CMTime,
                                                completion completionHandler: @escaping () -> Void) {
        completionHandler()
    }
}

/// Önizleme (PiP katmanı görünümde olmalı) ve aç/kapat düğmesi; Saat görünümü sayfasında
struct FloatingClockSection: View {
    @ObservedObject private var clock = FloatingClock.shared
    @AppStorage(FloatingClock.styleKey) private var style = "digital"

    var body: some View {
        Section {
            if FloatingClock.supported {
                Picker(L("float.title"), selection: $style) {
                    ForEach(FloatingClock.styles, id: \.self) { Text(L("clock.type.\($0)")).tag($0) }
                }
                .pickerStyle(.segmented)
                .labelsHidden()
                .onChange(of: style) { _, _ in clock.render() }
                LayerHost(layer: clock.layer)
                    .aspectRatio(480.0 / 180.0, contentMode: .fit)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .accessibilityHidden(true)
                Button(L(clock.active ? "float.stop" : "float.start")) { clock.toggle() }
            } else {
                Text(L("float.unsupported")).foregroundStyle(Theme.muted)
            }
        } header: {
            Text(L("float.title"))
        }
        .onAppear { clock.prepare() }
    }
}

/// AVSampleBufferDisplayLayer'ı taşıyan görünüm
private struct LayerHost: UIViewRepresentable {
    let layer: CALayer

    final class HostView: UIView {
        var hosted: CALayer?
        override func layoutSubviews() {
            super.layoutSubviews()
            hosted?.frame = bounds
        }
    }

    func makeUIView(context: Context) -> HostView {
        let v = HostView()
        v.hosted = layer
        layer.removeFromSuperlayer()
        v.layer.addSublayer(layer)
        return v
    }

    func updateUIView(_ v: HostView, context: Context) { v.setNeedsLayout() }
}
