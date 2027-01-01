import ManagedSettings
import ManagedSettingsUI
import UIKit

final class AttentionShield: ShieldConfigurationDataSource {
    override func configuration(shielding application: Application) -> ShieldConfiguration {
        let state = (try? Vault.snapshot()) ?? Snapshot()
        // The extension may be asked to configure a shield before any view has traits.
        let appearance = state.appearance
        func shade(_ key: KeyPath<LakeColors, UIColor>) -> UIColor {
            UIColor { traits in
                LakeColors(appearance, systemDark: traits.userInterfaceStyle == .dark)[keyPath: key]
            }
        }
        let now = Date()
        let reason = application.token.flatMap { token -> Snapshot.ShieldReason? in
            guard Vault.monitoring, let selection = try? Selections.read(),
                  let entry = selection.entries.first(where: { $0.token == token }) else { return nil }
            return state.shieldReason(entry.id, in: entry.groups, at: now)
        }
        let title: String
        switch reason {
        case .focus:
            title = state.text("Đã chặn trong phiên tập trung", "Blocked during Focus")
        case .schedule:
            title = state.text("Đã chặn theo lịch", "Blocked by your schedule")
        case .prompt:
            title = state.text("Bạn mở ứng dụng để làm gì?", "Why open this app?")
        case nil:
            title = "Attention"
        }

        var secondary: ShieldConfiguration.Label?
        var instructions = state.text("Vào Attention › Bảo vệ để xin 15 phút truy cập.",
                                      "In Attention, choose Protect to request 15 minutes of access.")
        #if compiler(>=6.3)
        if #available(iOS 26.5, *) {
            secondary = .init(text: state.text("Mở Attention", "Open Attention"), color: shade(\.ink))
            instructions = state.text("Mở Attention để xin 15 phút truy cập.",
                                      "Open Attention to request 15 minutes of access.")
        }
        #endif
        if reason != nil, let goal = state.visibleGoal(at: now) {
            instructions = state.text("Ưu tiên hôm nay", "Today's priority") + " · " + goal + "\n\n" + instructions
        }

        return ShieldConfiguration(
            backgroundBlurStyle: nil,
            backgroundColor: shade(\.paper),
            icon: UIImage(named: "AttentionMark"),
            title: .init(text: title, color: shade(\.ink)),
            subtitle: .init(text: instructions, color: shade(\.secondary)),
            primaryButtonLabel: .init(text: state.text("Quay lại", "Go back"), color: shade(\.paper)),
            primaryButtonBackgroundColor: shade(\.accent),
            secondaryButtonLabel: secondary)
    }
}
