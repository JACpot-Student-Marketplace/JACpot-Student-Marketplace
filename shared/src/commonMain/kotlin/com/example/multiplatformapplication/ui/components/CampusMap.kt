package com.example.multiplatformapplication.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.label

private val Ground = Color(0xFFF4F0E6)
private val Road = Color(0xFFDDD7C8)
private val Ink = Color(0xFF1C1B18)
private val SpotGreen = Color(0xFF148F3A)

private data class Block(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val color: Color,
)

private data class Spot(
    val zone: MeetupZone,
    val x: Float,
    val y: Float,
    val pinLabel: String,
    val labelX: Float,
    val labelY: Float,
)

// Fractions of the map, origin at the top-left, matching the John Abbott campus map.
private val blocks =
    listOf(
        Block(0.05f, 0.26f, 0.42f, 0.66f, Color(0xFFE36A2A)),
        Block(0.26f, 0.15f, 0.42f, 0.28f, Color(0xFF3AAFA0)),
        Block(0.43f, 0.13f, 0.66f, 0.32f, Color(0xFFC4A46A)),
        Block(0.40f, 0.32f, 0.68f, 0.54f, Color(0xFF2F6FAD)),
        Block(0.72f, 0.18f, 0.96f, 0.44f, Color(0xFFC23B73)),
        Block(0.58f, 0.48f, 0.84f, 0.72f, Color(0xFF6A4C9C)),
        Block(0.84f, 0.50f, 0.97f, 0.68f, Color(0xFFF2C14E)),
    )

private val spots =
    listOf(
        Spot(MeetupZone.CASGRAIN_LOUNGE, 0.33f, 0.48f, "Lounge", 0.20f, 0.52f),
        Spot(MeetupZone.LIBRARY_ENTRANCE, 0.51f, 0.30f, "Library", 0.51f, 0.24f),
        Spot(MeetupZone.AME_ENTRANCE, 0.80f, 0.34f, "AME", 0.86f, 0.30f),
        Spot(MeetupZone.STEWART_CAFETERIA, 0.71f, 0.57f, "Cafe", 0.64f, 0.60f),
    )

/**
 * A simple campus map. Green dots are the only meetup spots.
 * [onSelect] makes those dots tappable. Without it, only [selected] is marked.
 */
@Composable
fun CampusMap(
    selected: MeetupZone?,
    modifier: Modifier = Modifier,
    onSelect: ((MeetupZone) -> Unit)? = null,
    compact: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val shape = MaterialTheme.shapes.medium
    val frame =
        if (compact) {
            modifier.fillMaxWidth()
        } else {
            modifier.fillMaxWidth().aspectRatio(1.55f)
        }
    BoxWithConstraints(
        frame
            .clip(shape)
            .border(1.dp, outline, shape)
            .background(Ground)
            .semantics { contentDescription = "Campus map. Green spots are meetup locations." },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCampus(measurer, selected, interactive = onSelect != null, compact = compact)
        }
        if (onSelect != null) {
            val hit = if (compact) 32.dp else 48.dp
            spots.forEach { spot ->
                Box(
                    Modifier
                        .offset(x = maxWidth * spot.x - hit / 2, y = maxHeight * spot.y - hit / 2)
                        .size(hit)
                        .semantics { contentDescription = spot.zone.label }
                        .clickable { onSelect(spot.zone) },
                )
            }
        }
    }
}

private fun DrawScope.drawCampus(
    measurer: TextMeasurer,
    selected: MeetupZone?,
    interactive: Boolean,
    compact: Boolean,
) {
    drawOval(
        color = Road,
        topLeft = Offset(size.width * 0.03f, size.height * 0.10f),
        size = Size(size.width * 0.94f, size.height * 0.80f),
        style = Stroke(width = size.minDimension * 0.045f),
    )
    blocks.forEach { block ->
        drawRoundRect(
            color = block.color,
            topLeft = Offset(size.width * block.left, size.height * block.top),
            size = Size(size.width * (block.right - block.left), size.height * (block.bottom - block.top)),
            cornerRadius = CornerRadius(10f, 10f),
        )
    }
    val labelSize = if (compact) 8.sp else 10.sp
    spots.forEach { spot ->
        val chosen = spot.zone == selected
        if (!interactive && !chosen) return@forEach
        if (interactive) placeLabel(measurer, spot.pinLabel, spot.labelX, spot.labelY, labelSize)
        val center = Offset(size.width * spot.x, size.height * spot.y)
        val radius = (if (chosen) if (compact) 6.dp else 9.dp else if (compact) 5.dp else 7.dp).toPx()
        drawCircle(color = Color.White, radius = radius + (if (compact) 2.dp else 3.dp).toPx(), center = center)
        drawCircle(color = SpotGreen, radius = radius, center = center)
    }
}

private fun DrawScope.placeLabel(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    labelSize: TextUnit,
) {
    val layout =
        measurer.measure(
            text,
            TextStyle(color = Ink, fontSize = labelSize, fontWeight = FontWeight.SemiBold),
        )
    val topLeft = Offset(size.width * x - layout.size.width / 2f, size.height * y - layout.size.height / 2f)
    drawRoundRect(
        color = Color.White,
        topLeft = topLeft - Offset(6f, 2f),
        size = Size(layout.size.width + 12f, layout.size.height + 4f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawText(textLayoutResult = layout, topLeft = topLeft)
}
