package com.example.multiplatformapplication.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.label

private const val MAP_ASPECT = 1.5f

private val Ground = Color(0xFFF7F4EE)
private val Road = Color(0xFFC9C3B4)
private val Ink = Color(0xFF1C1B18)
private val SpotGreen = Color(0xFF148F3A)

private data class Footprint(
    val name: String,
    val color: Color,
    val labelOnLight: Boolean,
    val labelX: Float,
    val labelY: Float,
    val points: List<Pair<Float, Float>>,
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
private val footprints =
    listOf(
        Footprint(
            "Macdonald",
            Color(0xFFC5C8CE),
            labelOnLight = true,
            labelX = 0.12f,
            labelY = 0.25f,
            points = listOf(0.02f to 0.18f, 0.22f to 0.18f, 0.22f to 0.32f, 0.02f to 0.32f),
        ),
        Footprint(
            "Brittain",
            Color(0xFF3D9A45),
            labelOnLight = false,
            labelX = 0.29f,
            labelY = 0.79f,
            points = listOf(0.22f to 0.74f, 0.35f to 0.72f, 0.37f to 0.84f, 0.24f to 0.86f),
        ),
        Footprint(
            "Apts",
            Color(0xFF2E6FB5),
            labelOnLight = false,
            labelX = 0.70f,
            labelY = 0.76f,
            points = listOf(0.58f to 0.66f, 0.78f to 0.68f, 0.88f to 0.78f, 0.80f to 0.84f, 0.54f to 0.74f),
        ),
        Footprint(
            "East",
            Color(0xFFF2C14E),
            labelOnLight = true,
            labelX = 0.90f,
            labelY = 0.60f,
            points = listOf(0.84f to 0.52f, 0.97f to 0.52f, 0.97f to 0.68f, 0.86f to 0.70f, 0.84f to 0.60f),
        ),
        Footprint(
            "Stewart",
            Color(0xFF6A3F93),
            labelOnLight = false,
            labelX = 0.72f,
            labelY = 0.54f,
            points = listOf(0.62f to 0.48f, 0.82f to 0.48f, 0.84f to 0.58f, 0.80f to 0.68f, 0.64f to 0.66f, 0.60f to 0.56f),
        ),
        Footprint(
            "AME",
            Color(0xFFC23B73),
            labelOnLight = false,
            labelX = 0.88f,
            labelY = 0.28f,
            points = listOf(0.78f to 0.22f, 0.94f to 0.20f, 0.97f to 0.32f, 0.90f to 0.45f, 0.76f to 0.40f),
        ),
        Footprint(
            "Hochelaga",
            Color(0xFF7CB342),
            labelOnLight = true,
            labelX = 0.71f,
            labelY = 0.24f,
            points = listOf(0.64f to 0.16f, 0.78f to 0.16f, 0.80f to 0.28f, 0.70f to 0.34f, 0.62f to 0.28f),
        ),
        Footprint(
            "Annex",
            Color(0xFF9AAB4A),
            labelOnLight = true,
            labelX = 0.58f,
            labelY = 0.18f,
            points = listOf(0.52f to 0.12f, 0.66f to 0.12f, 0.68f to 0.20f, 0.62f to 0.26f, 0.50f to 0.24f),
        ),
        Footprint(
            "Maple",
            Color(0xFFD64545),
            labelOnLight = false,
            labelX = 0.47f,
            labelY = 0.15f,
            points = listOf(0.44f to 0.12f, 0.51f to 0.12f, 0.51f to 0.19f, 0.44f to 0.19f),
        ),
        Footprint(
            "Penfield",
            Color(0xFF2A9D8F),
            labelOnLight = false,
            labelX = 0.36f,
            labelY = 0.22f,
            points = listOf(0.28f to 0.16f, 0.43f to 0.16f, 0.43f to 0.30f, 0.32f to 0.30f, 0.32f to 0.22f, 0.28f to 0.22f),
        ),
        Footprint(
            "Herzberg",
            Color(0xFF2F6FAD),
            labelOnLight = false,
            labelX = 0.55f,
            labelY = 0.45f,
            points = listOf(0.42f to 0.36f, 0.68f to 0.36f, 0.70f to 0.42f, 0.68f to 0.52f, 0.46f to 0.52f, 0.42f to 0.46f),
        ),
        Footprint(
            "Library",
            Color(0xFFC4A46A),
            labelOnLight = true,
            labelX = 0.54f,
            labelY = 0.24f,
            points = listOf(0.44f to 0.19f, 0.64f to 0.19f, 0.64f to 0.36f, 0.44f to 0.36f),
        ),
        Footprint(
            "Casgrain",
            Color(0xFFE36A2A),
            labelOnLight = false,
            labelX = 0.18f,
            labelY = 0.46f,
            points =
                listOf(
                    0.09f to 0.36f,
                    0.24f to 0.36f,
                    0.24f to 0.28f,
                    0.40f to 0.28f,
                    0.43f to 0.34f,
                    0.43f to 0.50f,
                    0.36f to 0.52f,
                    0.36f to 0.62f,
                    0.26f to 0.62f,
                    0.24f to 0.56f,
                    0.09f to 0.56f,
                ),
        ),
    )

private val ringRoad =
    listOf(
        0.14f to 0.12f,
        0.48f to 0.06f,
        0.78f to 0.10f,
        0.96f to 0.28f,
        0.98f to 0.52f,
        0.86f to 0.78f,
        0.55f to 0.90f,
        0.22f to 0.86f,
        0.08f to 0.62f,
        0.08f to 0.28f,
    )

private val spots =
    listOf(
        Spot(MeetupZone.CASGRAIN_LOUNGE, 0.34f, 0.47f, "Lounge", 0.34f, 0.55f),
        Spot(MeetupZone.LIBRARY_ENTRANCE, 0.54f, 0.33f, "Library", 0.38f, 0.32f),
        Spot(MeetupZone.AME_ENTRANCE, 0.80f, 0.36f, "AME", 0.70f, 0.42f),
        Spot(MeetupZone.STEWART_CAFETERIA, 0.74f, 0.61f, "Cafe", 0.74f, 0.68f),
    )

/**
 * Campus footprints from the John Abbott map. Green dots are the only meetup spots.
 * [onSelect] makes those dots tappable. Without it, only [selected] is marked.
 * [compact] letterboxes the map inside the space it is given instead of stretching it.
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
    if (compact) {
        BoxWithConstraints(modifier.semantics { contentDescription = "Campus map. Green spots are meetup locations." }) {
            val heightBounded = maxHeight != Dp.Infinity && maxHeight > 0.dp
            val slotWider = heightBounded && maxWidth / maxHeight > MAP_ASPECT
            val fitted =
                if (slotWider) {
                    Modifier.fillMaxHeight().aspectRatio(MAP_ASPECT, matchHeightConstraintsFirst = true)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(MAP_ASPECT)
                }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MapFrame(
                    selected = selected,
                    onSelect = onSelect,
                    compact = true,
                    measurer = measurer,
                    modifier =
                        fitted
                            .clip(shape)
                            .border(1.dp, outline, shape)
                            .background(Ground),
                )
            }
        }
    } else {
        MapFrame(
            selected = selected,
            onSelect = onSelect,
            compact = false,
            measurer = measurer,
            modifier =
                modifier
                    .fillMaxWidth()
                    .aspectRatio(MAP_ASPECT)
                    .clip(shape)
                    .border(1.dp, outline, shape)
                    .background(Ground)
                    .semantics { contentDescription = "Campus map. Green spots are meetup locations." },
        )
    }
}

@Composable
private fun MapFrame(
    selected: MeetupZone?,
    onSelect: ((MeetupZone) -> Unit)?,
    compact: Boolean,
    measurer: TextMeasurer,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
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
    drawRoad(listOf(0.045f to 0.02f, 0.045f to 0.98f), 0.018f, loop = false)
    drawRoad(listOf(0.02f to 0.95f, 0.98f to 0.95f), 0.018f, loop = false)
    drawRoad(ringRoad, 0.032f, loop = true)
    val labelSize = if (compact) 8.sp else 10.sp
    footprints.forEach { building ->
        val path = polygon(building.points)
        drawPath(path, building.color)
        drawPath(path, Color.White.copy(alpha = 0.75f), style = Stroke(width = 1.5.dp.toPx()))
        placeLabel(
            measurer,
            building.name,
            building.labelX,
            building.labelY,
            labelSize,
            if (building.labelOnLight) Ink else Color.White,
        )
    }
    spots.forEach { spot ->
        val chosen = spot.zone == selected
        if (!interactive && !chosen) return@forEach
        if (interactive) placeLabel(measurer, spot.pinLabel, spot.labelX, spot.labelY, labelSize, Ink, backing = true)
        val center = Offset(size.width * spot.x, size.height * spot.y)
        val radius = (if (chosen) if (compact) 6.dp else 9.dp else if (compact) 5.dp else 7.dp).toPx()
        drawCircle(color = Color.White, radius = radius + (if (compact) 2.dp else 3.dp).toPx(), center = center)
        drawCircle(color = SpotGreen, radius = radius, center = center)
    }
}

private fun DrawScope.polygon(points: List<Pair<Float, Float>>): Path =
    Path().apply {
        val first = points.first()
        moveTo(size.width * first.first, size.height * first.second)
        points.drop(1).forEach { (x, y) -> lineTo(size.width * x, size.height * y) }
        close()
    }

private fun DrawScope.drawRoad(
    points: List<Pair<Float, Float>>,
    widthFraction: Float,
    loop: Boolean,
) {
    val path =
        Path().apply {
            val first = points.first()
            moveTo(size.width * first.first, size.height * first.second)
            points.drop(1).forEach { (x, y) -> lineTo(size.width * x, size.height * y) }
            if (loop) close()
        }
    drawPath(
        path,
        Road,
        style =
            Stroke(
                width = size.minDimension * widthFraction,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
    )
}

private fun DrawScope.placeLabel(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    labelSize: TextUnit,
    color: Color,
    backing: Boolean = false,
) {
    val layout =
        measurer.measure(
            text,
            TextStyle(color = color, fontSize = labelSize, fontWeight = FontWeight.Bold),
        )
    val topLeft = Offset(size.width * x - layout.size.width / 2f, size.height * y - layout.size.height / 2f)
    if (backing) {
        drawRoundRect(
            color = Color.White,
            topLeft = topLeft - Offset(4f, 2f),
            size = Size(layout.size.width + 8f, layout.size.height + 4f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }
    drawText(textLayoutResult = layout, topLeft = topLeft)
}
