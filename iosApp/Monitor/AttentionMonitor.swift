import DeviceActivity
import Foundation
import UserNotifications

final class AttentionMonitor: DeviceActivityMonitor {
    override func intervalDidStart(for activity: DeviceActivityName) {
        super.intervalDidStart(for: activity)
        reconcile()
    }

    override func intervalDidEnd(for activity: DeviceActivityName) {
        super.intervalDidEnd(for: activity)
        reconcile()
    }

    private func reconcile() {
        do { try Shields.reconcile() }
        catch { Shields.store.clearAllSettings() }
    }

    override func eventDidReachThreshold(_ event: DeviceActivityEvent.Name, activity: DeviceActivityName) {
        super.eventDidReachThreshold(event, activity: activity)
        guard Shields.monitoring, Shields.authorized, let state = try? Vault.snapshot(), state.usage,
              activity.rawValue == "budget-\(state.budgetMinutes)" else { return }
        let limit = event.rawValue == "limit"
        let day = Date().localDay
        let content = UNMutableNotificationContent()
        content.title = "Attention"
        content.body = limit
            ? state.text("Đã hết thời gian hôm nay.", "You reached today's budget.")
            : state.text("Đã dùng 80% thời gian hôm nay.", "You used 80% of today's budget.")
        content.sound = .default
        let key = "budget-\(event.rawValue)"
        let payload = Data(String(day).utf8)
        guard (try? Vault.load(key)) != payload, (try? Vault.load("budget-limit")) != payload else { return }
        UNUserNotificationCenter.current().add(.init(identifier: key, content: content, trigger: nil)) { error in
            if error == nil { try? Vault.save(payload, as: key) }
        }
    }
}
