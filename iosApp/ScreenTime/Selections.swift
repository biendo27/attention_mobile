import Darwin
import FamilyControls
import Foundation
import ManagedSettings

struct Selections: Codable {
    struct Entry: Codable, Identifiable {
        let id: String
        let token: ApplicationToken
        var groups: Set<String>
    }

    var entries: [Entry] = []

    static func read() throws -> Selections {
        guard let data = try Vault.load("selections") else { return .init() }
        return try JSONDecoder().decode(Self.self, from: data)
    }

    func tokens(_ group: String) -> Set<ApplicationToken> {
        Set(entries.filter { $0.groups.contains(group) }.map(\.token))
    }

    mutating func replace(_ group: String, with selection: Set<ApplicationToken>) throws {
        for index in entries.indices {
            if selection.contains(entries[index].token) {
                entries[index].groups.insert(group)
            } else {
                entries[index].groups.remove(group)
            }
        }
        entries.removeAll { $0.groups.isEmpty }
        for token in selection.subtracting(tokens(group)) {
            entries.append(Entry(id: UUID().uuidString, token: token, groups: [group]))
        }
        try Vault.save(JSONEncoder().encode(self), as: "selections")
    }
}

enum Shields {
    static let store = ManagedSettingsStore(named: .init("attention"))
    static var authorized: Bool { AuthorizationCenter.shared.authorizationStatus == .approved }

    static func reconcile() throws {
        guard authorized else { store.clearAllSettings(); return }
        // Callbacks may race the app. Serialize the read and apply against the latest snapshot.
        let url = try Vault.directory().appendingPathComponent("shield.lock")
        let fd = open(url.path, O_CREAT | O_RDWR, 0o600)
        guard fd >= 0 else { throw CocoaError(.fileWriteUnknown) }
        defer { close(fd) }
        guard flock(fd, LOCK_EX) == 0 else { throw CocoaError(.fileWriteUnknown) }
        defer { flock(fd, LOCK_UN) }
        let state = try Vault.snapshot()
        let date = Date()
        let blocked = try Selections.read().entries.filter {
            state.shouldShield($0.id, in: $0.groups, at: date, authorized: authorized)
        }
        store.shield.applications = blocked.isEmpty ? nil : Set(blocked.map(\.token))
    }
}
