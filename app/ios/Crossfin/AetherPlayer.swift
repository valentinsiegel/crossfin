import AetherEngine
import AVFoundation
import Combine
import CrossfinKotlin
import UIKit

/// The video players of the app, on AetherEngine. The only file that uses the engine: the Kotlin code drives a
/// player through its `NativePlayer` (NativePlayer.kt), which this file translates to the engine's calls.
@MainActor
final class AetherPlayers: NSObject, @MainActor AppNativePlayers {
    private let silent: Bool

    /// - Parameter silent: the players output no sound.
    init(silent: Bool) {
        self.silent = silent
    }

    /// What the engine plays, from its docs/formats.md, with the server's names. HDR10 and HLG play on every
    /// screen: the system fits them to it. Dolby Vision: where the device says it shows it.
    var formats: AppNativeFormats {
        AppNativeFormats(
            containers: ["mkv", "webm", "mp4", "m4v", "mov", "ts", "avi"],
            // AVPlayer plays the server's playlist itself when its parts are MP4; it reads no HEVC in MPEG-TS.
            playlistContainer: "mp4",
            videoCodecs: ["h264", "hevc", "av1", "vp9", "vp8", "mpeg2video", "mpeg4", "vc1"],
            audioCodecs: [
                "aac", "ac3", "eac3", "flac", "alac", "dts", "dca", "truehd", "mlp", "mp3", "mp2", "opus", "vorbis",
                "pcm_s16le", "pcm_s24le",
            ],
            subtitleFiles: ["srt", "subrip", "vtt", "webvtt"],
            subtitleStreams: ["srt", "subrip", "vtt", "webvtt", "mov_text", "pgs", "pgssub", "dvdsub", "dvbsub"],
            hdr10: true,
            hlg: true,
            dolbyVision: AetherEngine.displayCapabilities.supportsDolbyVision
        )
    }

    func create() -> AppNativePlayer {
        AetherPlayer(silent: silent)
    }
}

@MainActor
private final class AetherPlayer: NSObject, @MainActor AppNativePlayer {
    var listener: AppNativePlayerListener?
    var fit = CorePictureFit.fit {
        didSet {
            engine.videoGravity = fit == .autocrop ? .resizeAspectFill : fit == .stretch ? .resize : .resizeAspect
        }
    }

    private let engine: AetherEngine
    private let surface = Surface()
    private var subscriptions = Set<AnyCancellable>()
    private var loading: Task<Void, Never>?
    private var reading: Task<Void, Never>?
    /// The subtitle file given to the engine, which reads it from the disk.
    private var file: URL?
    /// The subtitles that are images, which `tick` shows at their time.
    private var images: [SubtitleCue] = []
    private var link: CADisplayLink?
    /// The servers whose address the engine leaves out of its log.
    private static var hosts = Set<String>()

    var view: UIView { surface }
    var position: Double { engine.currentTime }
    var cueTime: Double { engine.sourceTime }

    init(silent: Bool) {
        // Nothing in the engine's init throws (its docs/api.md).
        engine = try! AetherEngine()
        if silent { engine.volume = 0 }
        // The app stops the player when it leaves the screen.
        engine.backgroundPlaybackEnabled = false
        // The view shows the engine's own layer, with no AVPlayerViewController to start the audio session.
        engine.nativeAudioSessionActivationEnabled = true
        // The app moves the subtitles of a separate file only, which the engine reads whole.
        engine.maximumSubtitleOffsetSeconds = 0
        super.init()
        engine.bind(view: surface.video)

        engine.$playbackPhase.combineLatest(engine.$hasFirstFrameReadyForDisplay, engine.$isBuffering)
            .compactMap { phase, shown, waiting -> AppNativeState? in
                switch phase {
                case .playing, .paused: shown ? .ready : .loading
                case .loading, .seeking, .rebuffering: .loading
                // The engine says so as soon as the server stops answering, while it still plays what it has read.
                case .stalled: waiting ? .stalled : shown ? .ready : .loading
                case .ended: .ended
                case .idle, .error: nil
                }
            }
            .removeDuplicates()
            .sink { [weak self] in self?.listener?.onState(state: $0) }
            .store(in: &subscriptions)
        // The state is what was asked, not what happens: paused by the user or by the system. The engine also
        // passes through "paused" while it opens a stream, which is not told.
        engine.$state.combineLatest(engine.$playbackPhase)
            .compactMap { state, phase -> Bool? in
                switch (state, phase) {
                case (_, .loading): nil
                case (.playing, _): true
                case (.paused, _): false
                default: nil
                }
            }
            .removeDuplicates()
            .sink { [weak self] in self?.listener?.onPlaying(playing: $0) }
            .store(in: &subscriptions)
        // An error is told once the engine has finished with it: the listener stops the engine.
        engine.$state
            .compactMap { [weak self] state -> AppNativeError? in
                // The engine sets errorInfo before the state.
                if case .error = state, let self { Self.error(engine.errorInfo) } else { nil }
            }
            // The file has sound and the engine plays none of it.
            .merge(with: engine.$audioDelivery.filter { $0 == .droppedNoPipeline }.map { _ in .sound })
            .receive(on: DispatchQueue.main)
            .sink { [weak self] in self?.listener?.onError(error: $0) }
            .store(in: &subscriptions)
        engine.$audioTracks.combineLatest(engine.$subtitleTracks)
            .sink { [weak self] audio, subtitles in
                self?.listener?.onTracks(
                    audio: audio.map(Self.track),
                    subtitles: subtitles.filter { !$0.isExternal }.map(Self.track)
                )
            }
            .store(in: &subscriptions)
        engine.$subtitleCues
            .sink { [weak self] cues in
                guard let self else { return }
                show(images: cues.filter { if case .image = $0.body { true } else { false } })
                listener?.onCues(cues: cues.compactMap { cue in
                    guard let text = cue.text else { return nil }
                    let point = cue.placement?.position
                    return AppNativeCue(
                        start: cue.startTime, end: cue.endTime, text: text,
                        alignment: Int32(cue.placement?.alignment ?? 2),
                        x: point.map { KotlinDouble(value: $0.x) }, y: point.map { KotlinDouble(value: $0.y) }
                    )
                })
            }
            .store(in: &subscriptions)
    }

    private static func track(_ track: TrackInfo) -> AppNativeTrack {
        AppNativeTrack(
            id: Int32(track.id), codec: track.codec, language: track.language, channels: Int32(track.channels)
        )
    }

    private static func error(_ info: PlaybackErrorInfo?) -> AppNativeError {
        guard let info else { return .other }
        let lost = [
            NSURLErrorTimedOut, NSURLErrorCannotFindHost, NSURLErrorCannotConnectToHost,
            NSURLErrorNetworkConnectionLost, NSURLErrorDNSLookupFailed, NSURLErrorNotConnectedToInternet,
        ]
        if info.kind == .vodSourceFailed
            || info.underlyingDomain == NSURLErrorDomain && lost.contains(info.underlyingCode ?? 0) {
            return .unreachable
        }
        let sound: [PlaybackErrorKind] = [.audioBridgeProducedNoOutput, .audioTrackSwitchFailed, .audioSessionFailed]
        return sound.contains(info.kind) ? .sound : .other
    }

    func open(url: String, headers: [String: String], start: Double, play: Bool, audio: KotlinInt?) {
        guard let url = URL(string: url) else {
            listener?.onError(error: .other)
            return
        }
        // The engine writes its log on the device, in release builds too: without the server's address.
        if let host = url.host, Self.hosts.insert(host).inserted { _ = EngineLog.registerSecret(host) }
        var options = LoadOptions()
        options.httpHeaders = headers
        options.autoplay = play
        loading?.cancel()
        reading?.cancel()
        loading = Task {
            // A failure is also told by the state; a cancel is a newer open or a stop.
            _ = try? await engine.load(
                url: url, startPosition: start > 0 ? start : nil, options: options,
                audioSourceStreamIndex: audio?.int32Value
            )
        }
    }

    func play() {
        engine.play()
    }

    func pause() {
        engine.pause()
    }

    func seek(position: Double) {
        Task { await engine.seek(to: position) }
    }

    func setSpeed(speed: Float) {
        engine.setRate(speed)
    }

    func selectAudio(id: Int32) {
        engine.selectAudioTrack(index: Int(id))
    }

    func selectSubtitle(id: KotlinInt?) {
        reading?.cancel()
        if let id { engine.selectSubtitleTrack(index: id.intValue) } else { engine.clearSubtitle() }
    }

    func showSubtitleFile(content: Data, format: String) {
        reading?.cancel()
        removeFile()
        let file = FileManager.default.temporaryDirectory.appendingPathComponent("\(UUID().uuidString).\(format)")
        self.file = file
        reading = Task {
            do {
                try content.write(to: file)
                while true {
                    // The engine reads a file only while it plays, is paused or seeks.
                    for await state in engine.$state.values
                    where state == .playing || state == .paused || state == .seeking { break }
                    do {
                        try engine.commitExternalSubtitle(
                            try await engine.prepareExternalSubtitle(ExternalSubtitleTrack(url: file))
                        )
                        listener?.onSubtitleFile(read: true)
                        return
                    } catch ExternalSubtitlePreparationError.stale {
                        // The engine opened the stream again meanwhile; or another choice came, which cancels this.
                        try Task.checkCancellation()
                    }
                }
            } catch is CancellationError {
            } catch ExternalSubtitlePreparationError.cancelled {
            } catch {
                listener?.onSubtitleFile(read: false)
            }
        }
    }

    func stop() {
        loading?.cancel()
        reading?.cancel()
        engine.stop()
        show(images: [])
        removeFile()
    }

    private func removeFile() {
        if let file { try? FileManager.default.removeItem(at: file) }
        file = nil
    }

    /// The screen is refreshed only while the track has images to show.
    private func show(images: [SubtitleCue]) {
        self.images = images
        if images.isEmpty {
            link?.invalidate()
            link = nil
            surface.show([], picture: .zero, gravity: engine.videoGravity)
        } else if link == nil {
            link = CADisplayLink(target: self, selector: #selector(tick))
            link?.add(to: .main, forMode: .common)
        }
    }

    @objc private func tick() {
        let now = engine.sourceTime
        surface.show(
            images.filter { $0.startTime <= now && now < $0.endTime },
            picture: CGSize(
                width: Double(engine.sourceVideoWidth) * engine.sourceVideoPixelAspectRatio,
                height: Double(engine.sourceVideoHeight)
            ),
            gravity: engine.videoGravity
        )
    }
}

/// The engine's view and, over it, the subtitles that are images, each at its place on the picture.
private final class Surface: UIView {
    let video = AetherPlayerView()
    private var shown: [(cue: SubtitleCue, view: UIImageView)] = []
    private var picture = CGSize.zero
    private var gravity = AVLayerVideoGravity.resizeAspect

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = .black
        addSubview(video)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("not made from a storyboard")
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        video.frame = bounds
        for item in shown {
            if case .image(let image) = item.cue.body { item.view.frame = frame(of: image) }
        }
    }

    /// - Parameter picture: the size of the video's picture, whose shape places the images.
    func show(_ cues: [SubtitleCue], picture: CGSize, gravity: AVLayerVideoGravity) {
        if cues.map(\.id) == shown.map(\.cue.id), picture == self.picture, gravity == self.gravity { return }
        self.picture = picture
        self.gravity = gravity
        shown.forEach { $0.view.removeFromSuperview() }
        shown = cues.compactMap { cue in
            guard case .image(let image) = cue.body else { return nil }
            let view = UIImageView(image: UIImage(cgImage: image.cgImage))
            addSubview(view)
            return (cue, view)
        }
        setNeedsLayout()
    }

    private func frame(of image: SubtitleImage) -> CGRect {
        // The picture in the view, as the fit shows it.
        var area = bounds
        if picture.width > 0, picture.height > 0, gravity != .resize {
            let across = bounds.width / picture.width, down = bounds.height / picture.height
            let scale = gravity == .resizeAspectFill ? max(across, down) : min(across, down)
            area = CGRect(
                x: bounds.midX - picture.width * scale / 2, y: bounds.midY - picture.height * scale / 2,
                width: picture.width * scale, height: picture.height * scale
            )
        }
        // The canvas the images are placed on: as wide as the picture and centred on it; it can be taller.
        if image.canvasSize.width > 0 {
            let height = area.width * image.canvasSize.height / image.canvasSize.width
            area = CGRect(x: area.minX, y: area.midY - height / 2, width: area.width, height: height)
        }
        return CGRect(
            x: area.minX + image.position.minX * area.width, y: area.minY + image.position.minY * area.height,
            width: image.position.width * area.width, height: image.position.height * area.height
        )
    }
}
