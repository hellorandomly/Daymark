package com.daymark.reminders

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

@Composable
internal fun Modifier.dockBackdrop(bottomPadding: Dp): Modifier {
    if (Build.VERSION.SDK_INT < 31) return this
    val scene = rememberGraphicsLayer()
    val backdrop = rememberGraphicsLayer()
    return drawWithContent {
        val top = size.height - bottomPadding.toPx() + 12.dp.toPx()
        val height = 62.dp.toPx()
        val side = 24.dp.toPx()
        if (top < 0f || top + height > size.height || side * 2 >= size.width) {
            drawContent()
            return@drawWithContent
        }
        scene.record { this@drawWithContent.drawContent() }
        drawLayer(scene)

        val sampleTop = (top - 32.dp.toPx()).coerceAtLeast(0f)
        val sampleBottom = (top + height + 32.dp.toPx()).coerceAtMost(size.height)
        backdrop.renderEffect = BlurEffect(15.dp.toPx(), 15.dp.toPx(), TileMode.Clamp)
        backdrop.record(size = IntSize(ceil(size.width).toInt(), ceil(sampleBottom - sampleTop).toInt())) {
            translate(top = -sampleTop) { drawLayer(scene) }
        }
        val shape = Path().apply {
            addRoundRect(RoundRect(Rect(side, top, size.width - side, top + height), CornerRadius(height / 2)))
        }
        clipPath(shape) { translate(top = sampleTop) { drawLayer(backdrop) } }
    }
}
