import WebKit
import UIKit
import FamilyControls
import XCTest
@testable import Attention

final class PolicyTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_900_000_000)

    func testOvernightWindowsIncludeStartOnly() {
        let window = Snapshot.Window(start: 1380, end: 30)
        XCTAssertFalse(window.includes(1379))
        XCTAssertTrue(window.includes(1380))
        XCTAssertTrue(window.includes(0))
        XCTAssertFalse(window.includes(30))
        XCTAssertFalse(Snapshot.Window(start: 30, end: 30).includes(30))
    }

    func testMonitoringFailureKeepsAuthorizationAndAvailabilitySeparate() {
        XCTAssertEqual(Host.availability(authorization: "GRANTED", schedulingFailed: true), "MONITORING_FAILED")
        XCTAssertEqual(Host.availability(authorization: "GRANTED", schedulingFailed: false), "GRANTED")
        XCTAssertEqual(Host.availability(authorization: "DENIED", schedulingFailed: true), "DENIED")
    }

    @MainActor
    func testAppSwitcherPrivacyCoverIsOpaqueAndPreservesKeyWindow() throws {
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let original = scene.windows
        let key = scene.keyWindow
        let host = Host()
        let privacy = host.privacy
        defer { privacy.update(scene, inactive: false) }
        privacy.update(scene, inactive: true)
        let cover = try XCTUnwrap(scene.windows.first { !original.contains($0) && !$0.isHidden })
        XCTAssertTrue(cover.isOpaque)
        XCTAssertGreaterThan(cover.windowLevel.rawValue, UIWindow.Level.alert.rawValue)
        XCTAssertTrue(scene.keyWindow === key)
        privacy.update(scene, inactive: false)
        XCTAssertTrue(cover.isHidden)
        host.state.hideGoal = false
        privacy.update(scene, inactive: true)
        XCTAssertFalse(scene.windows.contains { !original.contains($0) && !$0.isHidden })
    }

    func testAuthorizationTransitions() {
        XCTAssertFalse(Shields.permits(.notDetermined))
        XCTAssertTrue(Shields.permits(.approved))
        XCTAssertFalse(Shields.permits(.denied))
        #if compiler(>=6.3)
        if #available(iOS 26.4, *) { XCTAssertTrue(Shields.permits(.approvedWithDataAccess)) }
        #endif
    }

    func testDeniedRevokedAndDisabledCannotShield() {
        var state = Snapshot()
        func shield(_ authorized: Bool) -> Bool {
            state.shouldShield("one", in: ["PROMPT"], at: now, authorized: authorized)
        }
        XCTAssertFalse(shield(false))
        state.protection = true
        XCTAssertTrue(shield(true))
        XCTAssertFalse(shield(false))
        state.protection = false
        XCTAssertFalse(shield(true))
    }

    func testFocusPassAndExactEndBoundaries() {
        var state = Snapshot()
        state.protection = true
        state.timer = .init(phase: "FOCUS", endMs: now.milliseconds + 1_800_000)
        state.passes = ["one": now.milliseconds + 900_000]
        func blocked(_ id: String, _ seconds: TimeInterval) -> Bool {
            state.shouldShield(id, in: ["BLOCK"], at: now.addingTimeInterval(seconds), authorized: true)
        }
        XCTAssertTrue(blocked("two", 1))
        XCTAssertFalse(blocked("one", 899))
        XCTAssertTrue(blocked("one", 900))
        XCTAssertFalse(blocked("one", 1800))
        XCTAssertFalse(state.shouldShield("two", in: ["ALLOW", "BLOCK", "PROMPT"], at: now, authorized: true))
        state.timer.pausedMs = 500
        XCTAssertFalse(blocked("two", 1))
        state.schedules = [.init(start: now.localMinute, end: (now.localMinute + 60) % 1440)]
        XCTAssertTrue(blocked("two", 1))
    }

    func testBlockTakesPriorityOverPromptOnlyWhileActive() {
        var state = Snapshot()
        state.protection = true
        let both: Set<String> = ["BLOCK", "PROMPT"]
        XCTAssertNil(state.shieldReason("app", in: ["BLOCK"], at: now))
        XCTAssertEqual(state.shieldReason("app", in: both, at: now), .prompt)
        state.schedules = [.init(start: now.localMinute, end: (now.localMinute + 60) % 1440)]
        XCTAssertEqual(state.shieldReason("app", in: both, at: now), .schedule)
        state.timer = .init(phase: "FOCUS", endMs: now.milliseconds + 60_000)
        XCTAssertEqual(state.shieldReason("app", in: both, at: now), .focus)
        XCTAssertEqual(state.shieldReason("app", in: ["PROMPT"], at: now), .prompt)
        state.passes = ["app": now.milliseconds + 30_000]
        XCTAssertNil(state.shieldReason("app", in: both, at: now))
    }

    func testWidgetHidesGoalByDefaultAndOnNewDay() {
        var state = Snapshot()
        state.goal = "Read"
        state.goalDay = now.localDay
        XCTAssertNil(state.visibleGoal(at: now))
        state.hideGoal = false
        XCTAssertEqual(state.visibleGoal(at: now), "Read")
        XCTAssertNil(state.visibleGoal(at: now.addingTimeInterval(90_000)))
    }

    func testViewerBlocksOtherSitesAndInsecureNavigation() {
        let site = ViewerSite.youtube
        XCTAssertTrue(site.permits(site.start))
        XCTAssertTrue(site.permits(URL(string: "https://youtube.com/watch")))
        for value in ["https://youtube.com.example.org", "https://notyoutube.com", "http://youtube.com",
                      "https://user@youtube.com", "https://youtube.com:8080", "file:///tmp/local"] {
            XCTAssertFalse(site.permits(URL(string: value)), value)
        }
        XCTAssertNotNil(Bundle.main.url(forResource: "attention", withExtension: "js"))
    }

    @MainActor
    func testWebKitAcceptsEachNetworkPolicy() async throws {
        for site in [ViewerSite.youtube, .instagram, .facebook] {
            let rules = try await WKContentRuleListStore.default().compileContentRuleList(
                forIdentifier: "test-" + site.rawValue, encodedContentRuleList: site.networkRules
            )
            XCTAssertNotNil(rules)
        }
    }

    #if targetEnvironment(simulator)
    func testSimulatorReportsUnavailableWithoutRequestingAccess() {
        let host = Host()
        XCTAssertEqual(host.permission(key: "PROTECTION"), "UNAVAILABLE")
        XCTAssertEqual(host.permission(key: "USAGE"), "UNAVAILABLE")
        host.choose(key: "PROMPT")
        XCTAssertNil(host.panel)
        XCTAssertNotNil(host.message)
    }
    #endif
}
