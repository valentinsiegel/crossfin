import CrossfinKotlin
import UIKit

@main
class AppDelegate: UIResponder, UIApplicationDelegate {
    /// The Kotlin code of the app, one for the process, made when the first window opens.
    lazy var app = CrossfinApp(players: AetherPlayers(silent: Self.silent))

    /// Test switch of debug builds: launched with "-silent YES", the app plays without sound.
    private static var silent: Bool {
        #if DEBUG
        UserDefaults.standard.bool(forKey: "silent")
        #else
        false
        #endif
    }
}

class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options: UIScene.ConnectionOptions) {
        guard let scene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: scene)
        window.rootViewController = RootViewController()
        window.makeKeyAndVisible()
        self.window = window
    }
}

/// Shows the screens of the app, which the Kotlin code draws. An iPhone shows them in portrait only, but the
/// player's video, in landscape; an iPad, both ways. Over the video the status bar and the home indicator hide.
class RootViewController: UIViewController {
    private var video = false {
        didSet {
            setNeedsStatusBarAppearanceUpdate()
            setNeedsUpdateOfHomeIndicatorAutoHidden()
            setNeedsUpdateOfSupportedInterfaceOrientations()
        }
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        guard let delegate = UIApplication.shared.delegate as? AppDelegate else { return }
        let screens = delegate.app.mainViewController { [weak self] shown in
            self?.video = shown.boolValue
        }
        addChild(screens)
        screens.view.frame = view.bounds
        screens.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(screens.view)
        screens.didMove(toParent: self)
    }

    override var supportedInterfaceOrientations: UIInterfaceOrientationMask {
        if traitCollection.userInterfaceIdiom != .phone { return .all }
        return video ? .landscape : .portrait
    }

    override var prefersStatusBarHidden: Bool { video }

    override var prefersHomeIndicatorAutoHidden: Bool { video }
}
