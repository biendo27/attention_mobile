package dev.attention

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import androidx.core.graphics.toColorInt
import android.graphics.drawable.GradientDrawable

// Same packaged prints and lettering as Compose, also usable outside an Activity.
private const val assetsRoot = "composeResources/dev.attention.resources"

internal class NativeStyle(private val context: Context, val dark: Boolean) {
    val paper = (if (dark) "#0C2121" else "#FCF7ED").toColorInt()
    val ink = (if (dark) "#F7F3E9" else "#152F2B").toColorInt()
    val accent = (if (dark) "#9CE3C8" else "#0D5849").toColorInt()
    val forest = (if (dark) "#051C1C" else "#0D302D").toColorInt()
    val pollen = Color.rgb(255, 214, 152)
    val cream = Color.rgb(255, 250, 239)

    fun dp(value: Int) = (value * context.resources.displayMetrics.density + .5f).toInt()
    fun type(name: String): Typeface = Typeface.createFromAsset(context.assets, "$assetsRoot/font/$name.ttf")

    fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(color)
    }

    fun lake(sample: Int): Bitmap {
        val name = if (dark) "lake_night" else "lake_day"
        return context.assets.open("$assetsRoot/drawable/$name.webp").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })!!
        }
    }
}
