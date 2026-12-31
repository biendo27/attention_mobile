import ManagedSettings

final class AttentionAction: ShieldActionDelegate {
    override func handle(action: ShieldAction, for application: ApplicationToken,
                         completionHandler: @escaping (ShieldActionResponse) -> Void) {
        // An extension cannot launch the host. Only the app can approve an exception.
        completionHandler(.close)
    }
}
