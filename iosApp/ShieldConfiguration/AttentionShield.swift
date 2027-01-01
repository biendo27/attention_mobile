import ManagedSettings
import ManagedSettingsUI
import UIKit

final class AttentionShield: ShieldConfigurationDataSource {
    override func configuration(shielding application: Application) -> ShieldConfiguration {
        let state = (try? Vault.snapshot()) ?? Snapshot()
        let palette = LakeColors(state.appearance, systemDark: UITraitCollection.current.userInterfaceStyle == .dark)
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
            secondary = .init(text: state.text("Mở Attention", "Open Attention"), color: palette.ink)
            instructions = state.text("Mở Attention để xin 15 phút truy cập.",
                                      "Open Attention to request 15 minutes of access.")
        }
        #endif
        if reason != nil, let goal = state.visibleGoal(at: now) {
            instructions = state.text("Ưu tiên hôm nay", "Today's priority") + " · " + goal + "\n\n" + instructions
        }

        return ShieldConfiguration(
            backgroundBlurStyle: nil,
            backgroundColor: palette.paper,
            icon: UIImage(named: "AttentionMark"),
            title: .init(text: title, color: palette.ink),
            subtitle: .init(text: instructions, color: palette.secondary),
            primaryButtonLabel: .init(text: state.text("Quay lại", "Go back"), color: palette.paper),
            primaryButtonBackgroundColor: palette.accent,
            secondaryButtonLabel: secondary)
    }
}
