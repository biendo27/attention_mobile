import UIKit

// A separate, non-key window covers presentations and Compose dialogs without
// dismissing them or moving the keyboard focus when the app becomes active again.
@MainActor
final class PrivacyCover: NSObject {
    private weak var host: Host?
    private var windows: [ObjectIdentifier: UIWindow] = [:]

    init(host: Host) {
        self.host = host
        super.init()
        let center = NotificationCenter.default
        for name in [UIScene.willDeactivateNotification, UIScene.didEnterBackgroundNotification] {
            center.addObserver(self, selector: #selector(deactivate(_:)), name: name, object: nil)
        }
        for name in [UIScene.didActivateNotification, UIScene.didDisconnectNotification] {
            center.addObserver(self, selector: #selector(restore(_:)), name: name, object: nil)
        }
    }

    @objc private func deactivate(_ notification: Notification) {
        guard let scene = notification.object as? UIWindowScene else { return }
        update(scene, inactive: true)
    }

    @objc private func restore(_ notification: Notification) {
        guard let scene = notification.object as? UIWindowScene else { return }
        update(scene, inactive: false)
    }

    func update(_ scene: UIWindowScene, inactive: Bool) {
        let id = ObjectIdentifier(scene)
        guard inactive, host?.state.hideGoal ?? true else {
            windows.removeValue(forKey: id)?.isHidden = true
            return
        }
        guard windows[id] == nil else { return }
        let cover = UIWindow(windowScene: scene)
        cover.frame = scene.coordinateSpace.bounds
        let highest = scene.windows.map { $0.windowLevel.rawValue }.max() ?? 0
        cover.windowLevel = UIWindow.Level(rawValue: max(highest, UIWindow.Level.alert.rawValue) + 1)
        cover.isUserInteractionEnabled = false
        cover.isOpaque = true
        cover.backgroundColor = .systemBackground
        let controller = UIViewController()
        controller.view.backgroundColor = .systemBackground
        cover.rootViewController = controller
        windows[id] = cover
        cover.isHidden = false
        cover.layoutIfNeeded()
    }
}
