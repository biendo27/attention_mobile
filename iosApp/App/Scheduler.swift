import DeviceActivity
import Foundation
import ManagedSettings

enum Scheduler {
    private static let center = DeviceActivityCenter()
    private static var currentBudget: Set<ApplicationToken>?

    static func stop() {
        do { try Shields.reconcile(setMonitoring: false) }
        catch { Shields.store.clearAllSettings() }
        center.stopMonitoring()
        currentBudget = nil
    }

    static func synchronize(_ state: Snapshot, _ selections: Selections) throws {
        guard Shields.authorized else { stop(); return }
        let now = Date()
        var wanted: [DeviceActivityName: DeviceActivitySchedule] = [:]
        var events: [DeviceActivityEvent.Name: DeviceActivityEvent] = [:]
        let tokens = selections.tokens("BUDGET")
        let budget = DeviceActivityName("budget-\(state.budgetMinutes)")
        if state.usage && !tokens.isEmpty {
            wanted[budget] = DeviceActivitySchedule(
                intervalStart: DateComponents(hour: 0, minute: 0),
                intervalEnd: DateComponents(hour: 23, minute: 59, second: 59), repeats: true)
            for (name, value) in [("warn", (state.budgetMinutes * 4 + 4) / 5), ("limit", state.budgetMinutes)] {
                events[.init(name)] = DeviceActivityEvent(applications: tokens, threshold: DateComponents(minute: value))
            }
        }
        if state.protection {
            for window in state.schedules {
                wanted[.init("daily-\(window.start)-\(window.end)")] = DeviceActivitySchedule(
                    intervalStart: clock(window.start), intervalEnd: clock(window.end), repeats: true)
            }
            let deadlines = Array(state.passes.values) + [state.focusEnd(at: now)].compactMap { $0 }
            for endMs in deadlines where endMs > now.milliseconds {
                // An already-running interval also handles a resumed session shorter than 15 minutes.
                let end = Date(timeIntervalSince1970: ceil(Double(endMs) / 1000))
                let start = min(now.addingTimeInterval(-1), end.addingTimeInterval(-901))
                let parts: Set<Calendar.Component> = [.year, .month, .day, .hour, .minute, .second]
                wanted[.init("expiry-\(endMs)")] = DeviceActivitySchedule(
                    intervalStart: Calendar.current.dateComponents(parts, from: start),
                    intervalEnd: Calendar.current.dateComponents(parts, from: end), repeats: false)
            }
        }

        var running = Set(center.activities)
        // Avoid resetting accumulated usage when the user edits a goal or starts Focus.
        if running.contains(budget), currentBudget != tokens,
           center.events(for: budget)[.init("limit")]?.applications != tokens {
            center.stopMonitoring([budget])
            running.remove(budget)
        }
        let obsolete = running.subtracting(wanted.keys)
        if !obsolete.isEmpty { center.stopMonitoring(Array(obsolete)) }
        do {
            for (name, schedule) in wanted where !running.contains(name) {
                try center.startMonitoring(name, during: schedule, events: name == budget ? events : [:])
            }
            currentBudget = tokens
            try Shields.reconcile(setMonitoring: state.protection || !wanted.isEmpty)
        } catch {
            stop()
            throw error
        }
    }

    private static func clock(_ minute: Int) -> DateComponents {
        DateComponents(hour: minute / 60, minute: minute % 60)
    }
}
