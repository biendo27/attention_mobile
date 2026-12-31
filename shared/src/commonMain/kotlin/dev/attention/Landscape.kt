package dev.attention

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

/** The sky opens behind the timer. Shorelines and their reflections share a horizon. */
@Composable
internal fun Landscape(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val random = Random(328)
        val horizon = h * .72f
        drawRect(Brush.verticalGradient(0f to Color(0xffbfded9), .41f to Color(0xfff7ebcc),
            .68f to Color(0xffffbb85), .72f to Color(0xff9bb8a8),
            .82f to Color(0xff3e7876), 1f to Ink))
        val sun = Offset(w * .81f, h * .574f)
        val r = minOf(w,h)*.062f
        drawCircle(Brush.radialGradient(listOf(Color(0xffffe8a2), Color.Transparent), sun, r*4), r*4, sun)
        drawCircle(Color(0xfffff4c6), r, sun)
        repeat(28) {
            val x = w * random.nextFloat()
            val y = h * (.06f + random.nextFloat() * .5f)
            drawLine(Color.White.copy(.18f), Offset(x, y), Offset(x + w * random.nextFloat() * .23f, y),
                h * random.nextFloat() * .004f, StrokeCap.Round)
        }
        repeat(3) { i ->
            val x = (.09f + i*.048f)*w
            val y = (.46f - i*.023f + (i%2)*.03f)*h
            val d = (6-i)*1.5.dp.toPx()
            drawPath(Path().apply {
                moveTo(x-d, y); quadraticTo(x, y-d*.1f, x, y+d*.44f)
                quadraticTo(x+d*.2f, y-d*.2f, x+d, y-d*.15f)
            }, Ink.copy(.7f), style = Stroke(1.2.dp.toPx()))
        }
        fun ridge(color: Color, bottom: Float, vararg heights: Float, pines: Boolean = false) {
            val trees = Path()
            val path = Path().apply { moveTo(0f, bottom*h) }
            for (i in 0..360) {
                val x = w*i/360f
                val t = i/360f*(heights.size-1)
                val j = t.toInt().coerceAtMost(heights.size-2)
                val base = heights[j] + (heights[j+1]-heights[j])*(t-j)
                val y = h * (base + .003f*sin(i*.31f) + .008f*random.nextFloat())
                path.lineTo(x, y)
                if (pines && i%2 == 0 && y < bottom*h) {
                    val tree = (.008f + random.nextFloat()*.046f)*h
                    for (k in 0..2) {
                        val top = y - tree*(1-k*.26f)
                        val half = tree*(.08f + .035f*k)
                        trees.moveTo(x, top); trees.lineTo(x-half, top+tree*.55f)
                        trees.lineTo(x+half, top+tree*.55f); trees.close()
                    }
                }
            }
            path.lineTo(w, bottom*h); path.lineTo(0f, bottom*h); path.close()
            drawPath(path, color)
            drawPath(trees, color)
        }
        ridge(Color(0xffce9c7e), .72f, .57f,.53f,.59f,.565f,.62f,.58f,.645f,.61f,.575f)
        ridge(Color(0xff8a9991), .72f, .52f,.57f,.625f,.61f,.66f,.625f,.68f,.625f,.59f)
        ridge(Color(0xff507e79), .72f, .55f,.595f,.63f,.69f,.71f,.675f,.69f,.65f,.6f)
        repeat(145) {
            val t = random.nextFloat()
            val y = horizon + t*h*.245f
            val x = random.nextFloat()*w
            val shine = if (x in w*.73f..w*.88f) Color(0xffffd190) else Color.White
            drawLine(shine.copy(.08f + .21f*random.nextFloat()), Offset(x, y),
                Offset(x+w*.087f*random.nextFloat(),y), .9.dp.toPx())
        }
        ridge(Color(0xff285e5d), .733f, .605f,.65f,.7f,.735f,.74f,.74f,.735f,.695f,.64f, pines = true)
        ridge(Color(0xff123f43), .83f, .65f,.705f,.79f,.825f,.832f,.835f,.79f,.757f,.68f, pines = true)
        drawRect(Brush.verticalGradient(listOf(Ink.copy(0f), Ink), .735f*h, .9f*h))
    }
}
