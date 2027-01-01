import Foundation

enum Vault {
    static let group = "group.dev.attention.app"

    static func directory() throws -> URL {
        let manager = FileManager.default
        let container = manager.containerURL(forSecurityApplicationGroupIdentifier: group)
        #if targetEnvironment(simulator)
        // Unsigned simulator tests can still use the Compose app without Screen Time.
        let root = try container ?? manager.url(for: .applicationSupportDirectory,
                                                in: .userDomainMask, appropriateFor: nil, create: true)
        #else
        guard let root = container else { throw CocoaError(.fileNoSuchFile) }
        #endif
        var url = root.appendingPathComponent("Attention", isDirectory: true)
        try manager.createDirectory(at: url, withIntermediateDirectories: true)
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try url.setResourceValues(values)
        return url
    }

    static func load(_ key: String) throws -> Data? {
        let file = try directory().appendingPathComponent(key)
        do { return try Data(contentsOf: file) }
        catch let error as CocoaError where error.code == .fileReadNoSuchFile { return nil }
    }

    static func save(_ data: Data, as key: String) throws {
        let file = try directory().appendingPathComponent(key)
        try data.write(to: file, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }

    static var monitoring: Bool { (try? load("monitor-active")) == Data([1]) }

    static func snapshot() throws -> Snapshot {
        guard let data = try load("state") else { return .init() }
        return try JSONDecoder().decode(Snapshot.self, from: data)
    }
}

extension Date {
    var milliseconds: Int64 { Int64(timeIntervalSince1970 * 1_000) }
    var localDay: Int {
        Int(floor((timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT(for: self))) / 86_400))
    }
    var localMinute: Int {
        let parts = Calendar.current.dateComponents([.hour, .minute], from: self)
        return (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
    }
}

// Read-only subset of the Kotlin JSON. Extensions never load Compose or persist usage samples.
struct Snapshot: Decodable {
    struct Window: Decodable, Hashable {
        let start, end: Int
        func includes(_ minute: Int) -> Bool {
            (minute - start + 1440) % 1440 < (end - start + 1440) % 1440
        }
    }

    struct Session: Decodable {
        var phase = "IDLE"
        var endMs: Int64 = 0
        var pausedMs: Int64 = 0
    }

    var timer = Session()
    var language = "vi"
    var appearance: String?
    var focusMinutes: Int?
    var breakMinutes: Int?
    var goalDone: Bool?
    var goal = ""
    var goalDay = -1
    var hideGoal = true
    var protection = false
    var usage = false
    var budgetMinutes = 60
    var passes: [String: Int64] = [:]
    var schedules: [Window] = []

    func text(_ vi: String, _ en: String) -> String { language == "vi" ? vi : en }
    func visibleGoal(at date: Date) -> String? {
        !hideGoal && goalDay == date.localDay && !goal.isEmpty ? goal : nil
    }
    func focusEnd(at date: Date) -> Int64? {
        timer.phase == "FOCUS" && timer.pausedMs == 0 && timer.endMs > date.milliseconds ? timer.endMs : nil
    }
    enum ShieldReason { case focus, schedule, prompt }

    func shieldReason(_ id: String, in groups: Set<String>, at date: Date) -> ShieldReason? {
        guard protection, !groups.contains("ALLOW"), (passes[id] ?? 0) <= date.milliseconds else { return nil }
        if groups.contains("BLOCK") {
            if focusEnd(at: date) != nil { return .focus }
            if schedules.contains(where: { $0.includes(date.localMinute) }) { return .schedule }
        }
        return groups.contains("PROMPT") ? .prompt : nil
    }

    func shouldShield(_ id: String, in groups: Set<String>, at date: Date, authorized: Bool) -> Bool {
        authorized && shieldReason(id, in: groups, at: date) != nil
    }
}
