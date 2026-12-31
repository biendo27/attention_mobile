package dev.attention

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

internal fun Context.prompt(
    state: AttentionState,
    decision: Decision,
    feed: Boolean,
    leave: () -> Unit,
    proceed: () -> Unit,
): View {
    val gap = (24 * resources.displayMetrics.density).toInt()
    val ink = Color.rgb(16, 63, 66)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(gap, gap, gap, gap)
    }
    fun message(label: String, size: Float) {
        content.addView(TextView(this).apply {
            text = label
            textSize = size
            typeface = Typeface.SERIF
            gravity = Gravity.CENTER
            setTextColor(ink)
            setPadding(0, 0, 0, gap)
        })
    }
    fun button(label: String, primary: Boolean, click: () -> Unit) {
        content.addView(Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(if (primary) Color.WHITE else ink)
            setBackgroundColor(if (primary) ink else Color.TRANSPARENT)
            setOnClickListener { click() }
        }, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    }
    message("Attention", 18f)
    message(when {
        feed -> state.say("This feed is filtered", "Bảng tin đã được lọc")
        decision == Decision.BLOCK -> state.say("Focus protection is on", "Đang bảo vệ tập trung")
        else -> state.say("What are you here to do?", "Bạn mở ứng dụng để làm gì?")
    }, 30f)
    if (!state.hideGoal && state.goal.isNotBlank()) message(state.goal, 20f)
    button(state.say("Return home", "Về màn hình chính"), true, leave)
    button(if (decision == Decision.BLOCK) state.say("Emergency access · 15 min", "Truy cập khẩn cấp · 15 phút")
        else state.say("Continue this time", "Tiếp tục lần này"), false, proceed)
    return ScrollView(this).apply {
        setBackgroundColor(Color.rgb(246, 247, 239))
        isFillViewport = true
        addView(content)
    }
}
