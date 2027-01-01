import XCTest

final class LaunchTests: XCTestCase {
    func testHomeAndProtection() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        let nodes = app.descendants(matching: .any)
        func item(_ vi: String, _ en: String) -> XCUIElement {
            let query = NSPredicate(format: "label CONTAINS %@ OR label CONTAINS %@", vi, en)
            return nodes.matching(query).firstMatch
        }
        func tap(_ vi: String, _ en: String) {
            let control = item(vi, en)
            XCTAssertTrue(control.waitForExistence(timeout: 12), "Missing \(en)")
            control.tap()
        }

        XCTAssertTrue(item("Bảo vệ", "Protect").waitForExistence(timeout: 30))
        capture("Today")
        tap("Bắt đầu tập trung", "Start focus")
        XCTAssertTrue(item("Tạm dừng", "Pause").waitForExistence(timeout: 10))
        capture("Focus")
        tap("Tạm dừng", "Pause")
        tap("Tiếp tục", "Resume")
        tap("Dừng", "Stop")
        tap("Kết thúc", "End now")
        XCTAssertTrue(item("Bắt đầu tập trung", "Start focus").waitForExistence(timeout: 10))

        tap("Bảo vệ", "Protect")
        XCTAssertTrue(item("Screen Time", "Screen Time").waitForExistence(timeout: 10))
        capture("Protection")
        tap("Báo cáo", "Insights")
        tap("7 ngày qua", "Last 7 days")
        XCTAssertTrue(item("Thời gian tập trung", "Focus time").waitForExistence(timeout: 10))
        capture("Week")
        tap("Cài đặt", "Settings")
        XCTAssertTrue(item("Giao diện", "Appearance").waitForExistence(timeout: 10))
        capture("Settings")
    }

    private func capture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
