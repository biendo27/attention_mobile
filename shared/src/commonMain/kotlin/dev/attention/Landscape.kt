package dev.attention

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import dev.attention.resources.Res
import dev.attention.resources.lake_day
import dev.attention.resources.lake_night
import org.jetbrains.compose.resources.painterResource

/** Keep the boat at the same horizon on both prints. The shore fades into the action area. */
@Composable
internal fun Lake(modifier: Modifier, framed: Boolean = false) {
    val paper = paints.paper
    val shore = paints.forest
    val artwork = if (paints.dark) Res.drawable.lake_night else Res.drawable.lake_day
    Box(modifier.background(paper)) {
        Image(painterResource(artwork), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, .34f))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to paper.copy(alpha = if (framed) 0f else 1f), .10f to paper.copy(alpha = 0f),
            .72f to shore.copy(alpha = 0f), 1f to shore
        )))
    }
}
