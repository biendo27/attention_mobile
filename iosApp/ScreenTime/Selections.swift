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
