package com.daymark.reminders

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

private val Paper = Color(0xFFF1E9D5)
private val Pine = Color(0xFF123E39)
private val Poppy = Color(0xFFE77B5B)

@Composable
internal fun GuideCover(date: String, onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Paper)
        .border(1.dp, Pine, RoundedCornerShape(6.dp))) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(date.uppercase(), Modifier.weight(1f), color = Pine, fontSize = 11.sp,
                letterSpacing = 1.sp, fontFamily = FontFamily.Monospace)
            TextButton(onClick = onSettings) { Text("Settings", color = Pine) }
        }
        HorizontalDivider(color = Pine)
        Box(Modifier.fillMaxWidth().height(152.dp)) {
            CoastPrint(Modifier.matchParentSize())
            Text("Daymark", Modifier.padding(start = 15.dp), color = Pine, fontSize = 58.sp,
                letterSpacing = (-4).sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
                fontFamily = FontFamily.Serif)
        }
    }
}

// A two-ink coastal linocut, scaled in one coordinate space to keep the hatchwork aligned.
@Composable
private fun CoastPrint(modifier: Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 360f, size.height / 152f, Offset.Zero) }) {
            drawCircle(Poppy, 22f, Offset(299f, 36f))
            fun ridge(vararg points: Pair<Int, Int>) = Path().apply {
                moveTo(0f, 152f)
                points.forEach { (x,y) -> lineTo(x.toFloat(), y.toFloat()) }
                lineTo(360f, 152f); close()
            }
            val far = ridge(0 to 125, 49 to 105, 67 to 109, 121 to 80, 136 to 83,
                176 to 57, 193 to 72, 208 to 69, 245 to 92, 284 to 84, 360 to 109)
            drawPath(far, Color(0xFF99B0A1))
            clipPath(far) {
                for (x in -120..380 step 4) drawLine(Paper.copy(alpha = .65f),
                    Offset(x.toFloat(), 145f), Offset(x + 65f, 58f), .85f)
            }
            val headland = ridge(0 to 145, 52 to 136, 94 to 138, 117 to 129,
                165 to 133, 227 to 112, 218 to 106, 269 to 88, 301 to 87, 323 to 79, 360 to 74)
            drawPath(headland, Pine)
            clipPath(headland) {
                for (j in 0..22) {
                    val path = Path()
                    for (x in 0..360 step 4) {
                        val y = 110f + j * 3f - x * .09f + 3f * sin(x * .043f + j * .17f)
                        if (x == 0) path.moveTo(0f, y) else path.lineTo(x.toFloat(), y)
                    }
                    drawPath(path, Paper.copy(alpha = .55f), style = androidx.compose.ui.graphics.drawscope.Stroke(.7f))
                }
            }
            val tower = Path().apply {
                moveTo(281f,88f); lineTo(285f,56f); lineTo(293f,56f); lineTo(298f,88f); close()
            }
            drawPath(tower, Pine)
            drawLine(Paper, Offset(286f,72f), Offset(294f,69f), 4f)
            drawRect(Pine, Offset(283f,51f), androidx.compose.ui.geometry.Size(12f,5f))
            drawLine(Pine, Offset(283f,50f), Offset(289f,45f), 2f)
            drawLine(Pine, Offset(289f,45f), Offset(295f,50f), 2f)
        }
    }
}

@Composable
internal fun WorkCard(reminder: Reminder?, started: Boolean, onStart: () -> Unit,
    onChoose: (() -> Unit)?, onEdit: () -> Unit, onCapture: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Pine)
        .padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(if (started) "ON THE DESK" else "NEXT MOVE", color = Color(0xFFF8B99B),
            letterSpacing = 2.sp, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text(reminder?.title ?: "What’s one thing you can begin?", color = Paper,
            fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 34.sp)
        if (reminder != null && reminder.notes.isNotBlank())
            Text(reminder.notes, color = Paper, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = if (reminder == null) onCapture else onStart,
                colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Pine)) {
                Text(if (reminder == null) "Write a reminder" else if (started) "Mark done" else "Begin this")
            }
            if (reminder != null) TextButton(onClick = onEdit) { Text("Edit", color = Paper) }
        }
        if (onChoose != null) TextButton(onClick = onChoose) { Text("Pick another →", color = Paper) }
    }
}
