import ManagedSettings
import ManagedSettingsUI
import UIKit

final class AttentionShield: ShieldConfigurationDataSource {
    override func configuration(shielding application: Application) -> ShieldConfiguration {
        let state = (try? Vault.snapshot()) ?? Snapshot()
        var secondary: ShieldConfiguration.Label?
        #if compiler(>=6.3)
        if #available(iOS 26.5, *) {
            secondary = .init(text: state.text("Mở Attention", "Open Attention"), color: .label)
        }
        #endif
        return ShieldConfiguration(
            backgroundBlurStyle: .systemMaterial,
            backgroundColor: .systemBackground,
            icon: UIImage(systemName: "leaf.fill"),
            title: .init(text: state.text("Bạn mở ứng dụng để làm gì?", "Why open this app?"), color: .label),
            subtitle: .init(text: state.text("Vào Attention › Bảo vệ để xin 15 phút truy cập.",
                                             "In Attention, choose Protect to request 15 minutes of access."), color: .secondaryLabel),
            primaryButtonLabel: .init(text: state.text("Quay lại", "Go back"), color: .white),
            primaryButtonBackgroundColor: .systemIndigo,
            secondaryButtonLabel: secondary)
    }
}
