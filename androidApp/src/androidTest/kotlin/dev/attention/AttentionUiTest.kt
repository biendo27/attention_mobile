package dev.attention

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

    @Test fun schedulesAreEditableWithoutGrantingAccess() {
        app.onNodeWithText("Bảo vệ").performClick()
        app.onNodeWithText("Thêm khung giờ").performScrollTo().performClick()
        app.onNodeWithText("Qua đêm").performClick()
        app.onNodeWithText("22:00").assertIsDisplayed()
        app.onNodeWithText("07:00").assertIsDisplayed()
        app.onNodeWithText("Lưu lịch").performScrollTo().performClick()
        app.onNodeWithText("22:00 – 07:00").performScrollTo().performClick()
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
                val view = context.prompt(snapshot, decision, false, { clicked.add("leave") }, { clicked.add("continue") })
                val metrics = context.resources.displayMetrics
                val width = metrics.widthPixels
                val height = metrics.heightPixels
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
                fun labels(node: View): List<TextView> = when (node) {
                    is TextView -> listOf(node)
                    is ViewGroup -> (0 until node.childCount).flatMap { labels(node.getChildAt(it)) }
                    else -> emptyList()
                }
                return labels(view)
            }
            val hidden = render(state, Decision.PROMPT, "private")
            assertFalse(hidden.any { it.text == state.goal })
            hidden.single { it.text == "Về màn hình chính" }.performClick()
            hidden.single { it.text == "Tiếp tục lần này" }.performClick()
            assertEquals(listOf("leave", "continue"), clicked)
            val blocked = render(state.copy(hideGoal = false, appearance = Appearance.DARK), Decision.BLOCK, "block")
            assertTrue(blocked.any { it.text == state.goal })
            assertTrue(blocked.any { it.text.contains("15 phút") && it.hasOnClickListeners() })
        }
    }
}
