import ManagedSettings
import ManagedSettingsUI
import UIKit

final class AttentionShield: ShieldConfigurationDataSource {
    override func configuration(shielding application: Application) -> ShieldConfiguration {
        let state = (try? Vault.snapshot()) ?? Snapshot()
        return ShieldConfiguration(
            backgroundBlurStyle: .systemMaterial,
            backgroundColor: .systemBackground,
            icon: UIImage(systemName: "leaf.fill"),
            title: .init(text: state.text("Bạn mở ứng dụng để làm gì?", "Why open this app?"), color: .label),
            subtitle: .init(text: state.text("Mở Attention để xin 15 phút truy cập.",
                                             "Open Attention to request 15 minutes of access."), color: .secondaryLabel),
            primaryButtonLabel: .init(text: state.text("Quay lại", "Go back"), color: .white),
            primaryButtonBackgroundColor: .systemIndigo)
    }
}
