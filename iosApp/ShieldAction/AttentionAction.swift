import Foundation
import ManagedSettings

final class AttentionAction: ShieldActionDelegate {
    override func handle(action: ShieldAction, for application: ApplicationToken,
                         completionHandler: @escaping (ShieldActionResponse) -> Void) {
        #if compiler(>=6.3)
        if #available(iOS 26.5, *), case .secondaryButtonPressed = action {
            // Never persist the attempted app or grant access from the shield itself.
            try? Vault.save(Data(String(Date().milliseconds).utf8), as: "request-pass")
            completionHandler(.openParentalControlsApp)
            return
        }
        #endif
        completionHandler(.close)
    }
}
