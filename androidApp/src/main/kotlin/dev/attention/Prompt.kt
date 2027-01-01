package dev.attention

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

internal fun Context.prompt(
    state: AttentionState,
    decision: Decision,
    feed: Boolean,
    leave: () -> Unit,
    proceed: () -> Unit,
): View = with(NativeStyle(this, isDark(state))) {
    val screen = resources.displayMetrics
    val landscape = screen.widthPixels > screen.heightPixels
    val margin = dp(24)
    val body = LinearLayout(this@prompt).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundColor(paper)
    }
    val heading = LinearLayout(this@prompt).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(margin, margin, margin, dp(16))
        addView(ImageView(context).apply { setImageResource(R.drawable.brand) }, dp(46), dp(46))
    }
    fun message(label: String, size: Float, font: String, color: Int) {
        heading.addView(TextView(this@prompt).apply {
            text = label
            textSize = size
            typeface = type(font)
            gravity = Gravity.CENTER
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED
            }
            maxWidth = dp(490)
            setTextColor(color)
            setPadding(0, dp(12), 0, 0)
        })
    }
    message("Attention", 16f, "inter_semibold", accent)
    message(when {
        feed -> state.say("This feed is filtered", "Bảng tin đã được lọc")
        decision == Decision.BLOCK -> state.say("Focus protection is on", "Đang bảo vệ tập trung")
        else -> state.say("What are you here to do?", "Bạn mở ứng dụng để làm gì?")
    }, if (landscape) 26f else 34f, "newsreader", ink)
    if (!state.hideGoal && state.goal.isNotBlank()) {
        message(state.say("Today’s priority", "Ưu tiên hôm nay"), 13f, "inter_medium", accent)
        message(state.goal, 18f, "inter_medium", ink)
    }
    body.addView(heading, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1f))
    if (!landscape) {
        val shore = FrameLayout(this@prompt).apply {
            addView(ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(lake(2))
            }, MATCH_PARENT, MATCH_PARENT)
            foreground = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(
                paper, paper and 0x00ffffff, Color.TRANSPARENT, forest and 0x00ffffff, forest
            ))
        }
        body.addView(shore, MATCH_PARENT, minOf(screen.widthPixels * 3 / 5, screen.heightPixels / 3))
    }
    val actions = LinearLayout(this@prompt).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundColor(forest)
        setPadding(margin, dp(16), margin, dp(20))
    }
    fun button(label: String, primary: Boolean, click: () -> Unit) {
        actions.addView(Button(this@prompt).apply {
            text = label
            textSize = 16f
            typeface = type("inter_semibold")
            isAllCaps = false
            letterSpacing = 0f
            minHeight = dp(54)
            setTextColor(if (primary) Color.rgb(13, 48, 45) else cream)
            background = rounded(if (primary) pollen else Color.TRANSPARENT, 18)
            setOnClickListener { click() }
        }, minOf(dp(440), screen.widthPixels - 2 * margin), WRAP_CONTENT)
    }
    button(state.say("Return home", "Về màn hình chính"), true, leave)
    button(if (decision == Decision.BLOCK) state.say("Emergency access · 15 min", "Truy cập khẩn cấp · 15 phút")
        else state.say("Continue this time", "Tiếp tục lần này"), false, proceed)
    body.addView(actions, MATCH_PARENT, WRAP_CONTENT)
    ScrollView(this@prompt).apply {
        setBackgroundColor(paper)
        isFillViewport = true
        addView(body, MATCH_PARENT, WRAP_CONTENT)
    }
}
