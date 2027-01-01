package dev.attention

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.TextView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Run on a dedicated emulator with a fresh installation and the default Vietnamese language. */
class AttentionUiTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    @Test fun startPauseResumeAndEndAboveTheNavigationBar() {
        fun primary(text: String) = app.onNodeWithText(text).assertIsDisplayed().assertHasClickAction()
        fun aboveNavigation(button: SemanticsNodeInteraction) {
            val action = button.getUnclippedBoundsInRoot()
            val tab = app.onNodeWithText("Bảo vệ").getUnclippedBoundsInRoot()
            assertTrue("Action extends under the tabs", action.bottom <= tab.top)
        }
        val start = primary("Bắt đầu tập trung")
        aboveNavigation(start)
        start.performClick()
        val pause = primary("Tạm dừng")
        aboveNavigation(pause)
        pause.performClick()
        primary("Tiếp tục").performClick()
        primary("Dừng").performClick()
        primary("Kết thúc").performClick()
        primary("Bắt đầu tập trung")
        assertEquals(Phase.IDLE, app.activity.read().timer.phase)
    }

    @Test fun prioritySupportsVietnameseCompletionAndRemoval() {
        val title = "Đọc 20 trang sách"
        app.onNodeWithText("Đặt một mục tiêu").performClick()
        app.onNode(hasSetTextAction()).performTextReplacement(title)
        app.onNodeWithText("Lưu mục tiêu").performScrollTo().performClick()
        app.onNodeWithText(title).assertIsDisplayed()
        app.onNodeWithContentDescription("Hoàn thành mục tiêu").performClick().assertIsOn()
        app.onNodeWithText(title).performClick()
        app.onNode(hasSetTextAction()).performTextClearance()
        app.onNodeWithText("Xóa mục tiêu").performScrollTo().performClick()
        app.onNodeWithText("Đặt một mục tiêu").assertIsDisplayed()
        assertTrue(app.activity.read().goal.isEmpty())
    }

    @Test fun permissionExplanationReturnsToSettingsWithoutRequestingAccess() {
        app.onNodeWithContentDescription("Cài đặt").performClick()
        app.onNodeWithText("Trợ năng").performScrollTo().performClick()
        app.onNodeWithText("Để sau").performScrollTo().performClick()
        app.onNodeWithText("Giao diện").performScrollTo().assertIsDisplayed()
        app.onNodeWithContentDescription("Đóng").performClick()
        app.onNodeWithText("Bắt đầu tập trung").assertIsDisplayed()
        assertFalse(app.activity.read().protection)
    }

    @Test fun changingThemeAndLanguageUpdatesTheOpenSheet() {
        fun checkBars(light: Boolean) {
            if (Build.VERSION.SDK_INT < 30) return
            app.runOnIdle {
                val window = WindowInspector.getGlobalWindowViews().single { it.hasWindowFocus() }
                assertNotSame(app.activity.window.decorView, window)
                val appearance = checkNotNull(window.windowInsetsController).systemBarsAppearance
                assertEquals(light, appearance and WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS != 0)
                assertEquals(light, appearance and WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS != 0)
            }
        }
        app.onNodeWithContentDescription("Cài đặt").performClick()
        app.onNodeWithText("Tối").performScrollTo().performClick().assertIsSelected()
        app.onNodeWithText("English").performScrollTo().performClick()
        app.onNodeWithText("Dark").assertIsSelected()
        checkBars(light = false)
        app.onNodeWithText("Light").performScrollTo().performClick().assertIsSelected()
        checkBars(light = true)
        app.onNodeWithText("System").performScrollTo().performClick()
        app.onNodeWithText("Tiếng Việt").performScrollTo().performClick()
        app.onNodeWithContentDescription("Đóng").performClick()
        app.onNodeWithText("Bắt đầu tập trung").assertIsDisplayed()
    }

    @Test fun selectAnAppWhileSearchingAndClearItAgain() {
        val choice = app.activity.applications().first()
        fun openPicker() = app.onNodeWithText("Nhắc trước khi mở").performScrollTo().performClick()
        app.onNodeWithText("Bảo vệ").performClick()
        openPicker()
        app.onNode(hasSetTextAction()).performClick().performTextReplacement(choice.id)
        val result = hasText(choice.label) and isToggleable()
        app.waitUntil(8_000) { app.onAllNodes(result).fetchSemanticsNodes().size == 1 }
        val row = app.onNode(result).assertIsDisplayed()
        val bounds = row.getBoundsInRoot()
        assertTrue("Search result is obscured by the keyboard", bounds.bottom - bounds.top >= 44.dp)
        row.performClick()
        app.waitUntil(5_000) { app.onAllNodesWithText("Lưu (1)").fetchSemanticsNodes().isNotEmpty() }
        app.onNodeWithText("Lưu (1)").assertIsDisplayed().performClick()
        app.waitForIdle()
        assertEquals(setOf(choice.id), app.activity.read().apps[Group.PROMPT])
        openPicker()
        app.onNodeWithText("Bỏ chọn").performClick()
        app.onNodeWithText("Lưu (0)").performClick()
        app.waitForIdle()
        assertTrue(app.activity.read().apps[Group.PROMPT].isNullOrEmpty())
    }

    @Test fun eachDayHasAnAccessibleValueAndCanBeSelected() {
        app.onNodeWithText("Báo cáo").performClick()
        app.onNodeWithText("7 ngày qua").performClick()
        val days = app.onAllNodes(hasContentDescription(", ", substring = true) and isSelectable())
        days.assertCountEquals(7)
        days[6].assertIsSelected()
        days[0].performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        days[6].performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        val configuration = app.activity.resources.configuration
        if (configuration.screenWidthDp <= 360 && configuration.fontScale >= 1.4f) {
            val top = days[0].getUnclippedBoundsInRoot()
            val next = days[1].getUnclippedBoundsInRoot()
            assertTrue("Day labels need room at larger font sizes", top.bottom <= next.top)
        }
    }

    @Test fun schedulesAreEditableWithoutGrantingAccess() {
        app.onNodeWithText("Bảo vệ").performClick()
        app.onNodeWithText("Thêm khung giờ").performScrollTo().performClick()
        app.onNodeWithText("Qua đêm").performClick()
        app.onNodeWithText("22:00").performScrollTo().performClick()
        app.onNodeWithContentDescription("Quay lại").assertIsDisplayed()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        app.waitForIdle()
        app.onNodeWithText("22:00").performScrollTo().performClick()
        app.onNodeWithText("Chọn 22:00").performScrollTo().performClick()
        app.onNodeWithText("07:00").performScrollTo().performClick()
        app.onNodeWithContentDescription("Dùng bàn phím").performScrollTo().performClick()
        val fields = app.onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement("08")
        fields[1].performTextReplacement("61")
        app.onNodeWithText("Chọn giờ").performScrollTo().assertIsNotEnabled()
        fields[1].performTextReplacement("30")
        app.onNodeWithText("Chọn 08:30").performScrollTo().performClick()
        app.onNodeWithText("Lưu lịch").performScrollTo().performClick()
        app.onNodeWithText("22:00 – 08:30").performScrollTo().performClick()
        app.onNodeWithText("Xóa khung giờ").performScrollTo().performClick()
        app.onNodeWithText("Xóa").performScrollTo().performClick()
        app.waitForIdle()
        assertTrue(app.activity.read().schedules.isEmpty())
    }

    @Test fun privatePromptHidesGoalAndOffersBothExits() {
        val context = app.activity
        val state = AttentionState(goal = "Đọc một chương sách")
        app.runOnUiThread {
            val clicked = mutableListOf<String>()
            fun render(snapshot: AttentionState, decision: Decision, name: String): List<TextView> {
                val view = context.prompt(snapshot, decision, false, { clicked.add("leave") }, { clicked.add("continue") }) as ViewGroup
                val metrics = context.resources.displayMetrics
                val width = metrics.widthPixels
                val height = metrics.heightPixels
                val bars = Insets.of(16, 86, 30, 120)
                ViewCompat.dispatchApplyWindowInsets(view, WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.systemBars(), bars).build())
                view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, width, height)
                if (InstrumentationRegistry.getArguments().getString("capture") == "true") {
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    File(context.cacheDir, "$name.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    bitmap.recycle()
                }
                assertEquals(bars.top, view.getChildAt(0).paddingTop)
                val margin = (24 * metrics.density + .5f).toInt()
                fun labels(node: View): List<TextView> = when (node) {
                    is TextView -> listOf(node)
                    is ViewGroup -> (0 until node.childCount).flatMap { labels(node.getChildAt(it)) }
                    else -> emptyList()
                }
                val labels = labels(view)
                val actions = labels.filterIsInstance<Button>()
                assertEquals(2, actions.size)
                actions.forEach { button ->
                    val bounds = Rect()
                    button.getDrawingRect(bounds)
                    view.offsetDescendantRectToMyCoords(button, bounds)
                    assertTrue(bounds.left >= bars.left + margin && bounds.right <= width - bars.right - margin)
                    assertTrue(bounds.top >= bars.top && bounds.bottom <= height - bars.bottom)
                }
                return labels
            }
            val hidden = render(state, Decision.PROMPT, "private")
            assertFalse(hidden.any { it.text == state.goal })
            hidden.single { it.text == "Về màn hình chính" }.performClick()
            hidden.single { it.text == "Tiếp tục lần này" }.performClick()
            assertEquals(listOf("leave", "continue"), clicked)
            val blocked = render(state.copy(hideGoal = false, appearance = Appearance.DARK), Decision.BLOCK, "block")
            assertTrue(blocked.any { it.text == state.goal })
            assertTrue(blocked.any { it.text == "Đã chặn theo lịch" })
            assertTrue(blocked.any { it.text.contains("15 phút") && it.hasOnClickListeners() })
            val longGoal = state.copy(hideGoal = false, goal = "Đọc sách ".repeat(16).take(140),
                timer = Timer(phase = Phase.FOCUS))
            val focused = render(longGoal, Decision.BLOCK, "long")
            assertTrue(focused.any { it.text == "Đã chặn trong phiên tập trung" })
        }
    }
}
