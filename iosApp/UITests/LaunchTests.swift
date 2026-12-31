import XCTest

final class LaunchTests: XCTestCase {
    func testHomeAndProtection() {
        let app = XCUIApplication()
        app.launch()
        let tabs = app.descendants(matching: .any)
        let protection = tabs.matching(NSPredicate(format: "label CONTAINS %@ OR label CONTAINS %@",
                                                    "Bảo vệ", "Protect")).firstMatch
        XCTAssertTrue(protection.waitForExistence(timeout: 30))
        capture("Today")
        protection.tap()
        let status = tabs.matching(NSPredicate(format: "label CONTAINS %@", "Screen Time")).firstMatch
        XCTAssertTrue(status.waitForExistence(timeout: 10))
        capture("Protection")
    }

    private func capture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
