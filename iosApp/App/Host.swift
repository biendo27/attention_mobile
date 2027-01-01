import Combine
import FamilyControls
import Shared
import SwiftUI
import UserNotifications
import WidgetKit

enum Panel: Identifiable {
    case selection(String), pass, report(Bool), viewer(ViewerSite, String)
    var id: String {
        switch self {
        case .selection(let key): return key
        case .pass: return "pass"
        case .report: return "report"
        case .viewer(let site, _): return site.rawValue
        }
    }
}

final class Host: ObservableObject, IosHost {
    @Published var panel: Panel?
    @Published var message: String?
    @Published var state = Snapshot()
    private(set) var selections = Selections()
    private var notifications = "UNKNOWN"
    private var writable = false
    private var initialized = false
    private var schedulingFailed = false
    @MainActor private(set) lazy var privacy = PrivacyCover(host: self)
    lazy var adapter = IosAdapter(host: self)

    var colorScheme: ColorScheme? {
        switch state.appearance {
        case "DARK": return .dark
        case "LIGHT": return .light
        default: return nil
        }
    }

    func clock() -> Moment {
        let now = Date()
        let window = Calendar.current.dateInterval(of: .day, for: now)!
        return Moment(nowMs: now.milliseconds, day: Int32(now.localDay), minute: Int32(now.localMinute),
                      midnightMs: window.start.milliseconds, nextMidnightMs: window.end.milliseconds)
    }

    func loadState() -> String? {
        do {
            let data = try Vault.load("state")
            if let data { state = try JSONDecoder().decode(Snapshot.self, from: data) }
            selections = try Selections.read()
            writable = true
            return data.flatMap { String(data: $0, encoding: .utf8) }
        } catch {
            storageFailed()
            return nil
        }
    }

    func saveState(json: String) -> Bool {
        guard writable else { storageFailed(); return false }
        do {
            let data = Data(json.utf8)
            let snapshot = try JSONDecoder().decode(Snapshot.self, from: data)
            try Vault.save(data, as: "state")
            let reload = snapshot.language != state.language || snapshot.goal != state.goal
                || snapshot.hideGoal != state.hideGoal || snapshot.goalDay != state.goalDay
                || snapshot.goalDone != state.goalDone || snapshot.appearance != state.appearance
                || snapshot.focusMinutes != state.focusMinutes || snapshot.breakMinutes != state.breakMinutes
                || snapshot.timer.phase != state.timer.phase
                || snapshot.timer.endMs != state.timer.endMs || snapshot.timer.pausedMs != state.timer.pausedMs
            state = snapshot
            if reload { WidgetCenter.shared.reloadAllTimelines() }
            synchronize()
            return true
        } catch {
            storageFailed()
            return false
        }
    }

    private func storageFailed() {
        DispatchQueue.main.async {
            self.message = self.state.text("Không thể lưu. Kiểm tra App Group và mở lại Attention.",
                                           "Storage unavailable. Check the App Group and reopen Attention.")
        }
    }

    func activate() {
        adapter.activate()
        initialized = true
        refreshNotifications()
        synchronize()
        do {
            if let data = try Vault.load("request-pass"), !data.isEmpty {
                try Vault.save(Data(), as: "request-pass")
                if let time = Int64(String(decoding: data, as: UTF8.self)),
                   (0..<120_000).contains(Date().milliseconds - time),
                   state.protection, permission(key: "PROTECTION") == "GRANTED" {
                    panel = .pass
                }
            }
        } catch { storageFailed() }
    }

    func synchronize() {
        #if !targetEnvironment(simulator)
        guard initialized else { return }
        guard writable else { Scheduler.stop(); return }
        do {
            try Scheduler.synchronize(state, selections)
            schedulingFailed = false
        } catch {
            schedulingFailed = true
            message = state.text("Không thể bật bảo vệ. Kiểm tra quyền và giảm số lịch.",
                                 "Monitoring stopped. Check access and reduce the number of schedules.")
        }
        #endif
    }

    func permission(key: String) -> String {
        if key == "NOTIFICATIONS" { return notifications }
        return Self.availability(authorization: screenTimeAccess, schedulingFailed: schedulingFailed)
    }

    static func availability(authorization: String, schedulingFailed: Bool) -> String {
        schedulingFailed && authorization == "GRANTED" ? "MONITORING_FAILED" : authorization
    }

    // The user can still change app selections after a scheduler error. Saving edits
    // or returning to the foreground retries registration with the current policy.
    private var screenTimeAccess: String {
        #if targetEnvironment(simulator)
        return "UNAVAILABLE"
        #else
        guard writable else { return "UNAVAILABLE" }
        let status = AuthorizationCenter.shared.authorizationStatus
        if Shields.permits(status) { return "GRANTED" }
        if status == .denied { return "DENIED" }
        return status == .notDetermined ? "UNKNOWN" : "UNAVAILABLE"
        #endif
    }

    func ask(key: String) {
        if key == "NOTIFICATIONS" {
            if notifications == "DENIED" {
                UIApplication.shared.open(URL(string: UIApplication.openSettingsURLString)!)
                return
            }
            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { _, _ in
                self.refreshNotifications()
            }
            return
        }
        #if targetEnvironment(simulator)
        explainAccess()
        #else
        Task { @MainActor in
            do { try await AuthorizationCenter.shared.requestAuthorization(for: .individual) }
            catch { explainAccess() }
            synchronize()
        }
        #endif
    }

    private func refreshNotifications() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            DispatchQueue.main.async {
                switch settings.authorizationStatus {
                case .authorized, .ephemeral, .provisional: self.notifications = "GRANTED"
                case .denied: self.notifications = "DENIED"
                case .notDetermined: self.notifications = "UNKNOWN"
                @unknown default: self.notifications = "UNAVAILABLE"
                }
            }
        }
    }

    private func explainAccess() {
        message = state.text("Cần iPhone thật và quyền Thời gian sử dụng trong Cài đặt.",
                             "Use a physical iPhone and allow Screen Time access in Settings.")
    }

    func choose(key: String) {
        guard screenTimeAccess == "GRANTED" else { explainAccess(); return }
        if key == "PASS" {
            if schedulingFailed { synchronize() }
            guard !schedulingFailed else { return }
            panel = .pass
        } else {
            panel = .selection(key)
        }
    }

    func count(key: String) -> Int32 { Int32(selections.tokens(key).count) }

    func saveSelection(_ selection: FamilyActivitySelection, key: String) {
        panel = nil
        guard Shields.authorized else { explainAccess(); return }
        guard selection.categoryTokens.isEmpty, selection.webDomainTokens.isEmpty else {
            message = state.text("Chỉ chọn từng ứng dụng. Lựa chọn chưa lưu.",
                                 "Choose individual apps only. Selection unchanged.")
            return
        }
        do {
            var updated = selections
            try updated.replace(key, with: selection.applicationTokens)
            selections = updated
            synchronize()
        } catch { storageFailed() }
    }

    func presentReport(weekly: Bool) {
        guard screenTimeAccess == "GRANTED" else { explainAccess(); return }
        guard state.usage, count(key: "BUDGET") > 0 else {
            message = state.text("Bật thống kê và chọn ứng dụng trước.", "Enable usage and choose budget apps first.")
            return
        }
        panel = .report(weekly)
    }

    func browse(site: String) {
        guard let choice = ViewerSite(rawValue: site),
              let url = Bundle.main.url(forResource: "attention", withExtension: "js"),
              let script = try? String(contentsOf: url, encoding: .utf8), !script.isEmpty else {
            message = state.text("Không tìm thấy bộ lọc.", "The bundled filter is unavailable.")
            return
        }
        panel = .viewer(choice, script.replacingOccurrences(of: "__ATTENTION_LANGUAGE__", with: state.text("vi", "en")))
    }

    func eraseHistory() {
        let center = UNUserNotificationCenter.current()
        center.removeAllDeliveredNotifications()
        center.removeAllPendingNotificationRequests()
        do {
            for key in ["budget-limit", "budget-warn", "request-pass"] { try Vault.save(Data(), as: key) }
        } catch { storageFailed() }
        WidgetCenter.shared.reloadAllTimelines()
    }
}
