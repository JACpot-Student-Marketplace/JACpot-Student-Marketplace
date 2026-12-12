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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.multiplatformapplication.model.MeetupZone
import com.example.multiplatformapplication.model.label
import kotlin.math.max

private const val MAP_ASPECT = 1024f / 791f

private val Ground = Color(0xFFF4F5F7)
private val Road = Color(0xFFE1E4E8)
private val SpotGreen = Color(0xFF22C55E)

private data class Footprint(
    val color: Color,
    val points: List<Pair<Float, Float>>,
    val dot: Pair<Float, Float>? = null,
)

private data class Spot(
    val zone: MeetupZone,
    val x: Float,
    val y: Float,
)

// Fractions of the 1024×791 campus frame, origin at the top-left.
private val footprints =
    listOf(
        Footprint(
            Color(0xFFD4D8DC),
            listOf(
                0.138f to 0.132f,
                0.245f to 0.132f,
                0.246f to 0.168f,
                0.196f to 0.172f,
                0.194f to 0.236f,
                0.052f to 0.293f,
                0.042f to 0.200f,
                0.122f to 0.178f,
            ),
        ),
        Footprint(
            Color(0xFFA3A6AB),
            listOf(0.674f to 0.199f, 0.692f to 0.186f, 0.714f to 0.221f, 0.696f to 0.231f),
        ),
        Footprint(
            Color(0xFF16A79E),
            listOf(
                0.328f to 0.253f,
                0.360f to 0.216f,
                0.476f to 0.357f,
                0.467f to 0.379f,
                0.409f to 0.355f,
            ),
            dot = 0.404f to 0.296f,
        ),
        Footprint(
            Color(0xFF8B991C),
            listOf(0.653f to 0.311f, 0.745f to 0.215f, 0.767f to 0.253f, 0.694f to 0.352f),
            dot = 0.709f to 0.282f,
        ),
        Footprint(
            Color(0xFFEA1C2E),
            listOf(0.454f to 0.249f, 0.515f to 0.249f, 0.515f to 0.312f, 0.454f to 0.312f),
            dot = 0.484f to 0.281f,
        ),
        Footprint(
            Color(0xFFA16D33),
            listOf(0.522f to 0.263f, 0.572f to 0.263f, 0.572f to 0.408f, 0.522f to 0.408f),
            dot = 0.547f to 0.336f,
        ),
        Footprint(
            Color(0xFFB43F2E),
            listOf(0.608f to 0.310f, 0.622f to 0.306f, 0.651f to 0.340f, 0.641f to 0.359f),
            dot = 0.630f to 0.334f,
        ),
        Footprint(
            Color(0xFFEE5B26),
            listOf(
                0.312f to 0.313f,
                0.373f to 0.379f,
                0.436f to 0.356f,
                0.477f to 0.406f,
                0.477f to 0.420f,
                0.446f to 0.455f,
                0.392f to 0.462f,
                0.392f to 0.528f,
                0.335f to 0.597f,
                0.300f to 0.585f,
                0.162f to 0.487f,
            ),
            dot = 0.300f to 0.470f,
        ),
        Footprint(
            Color(0xFF0D4EA0),
            listOf(0.451f to 0.426f, 0.645f to 0.426f, 0.645f to 0.502f, 0.451f to 0.502f),
            dot = 0.548f to 0.464f,
        ),
        Footprint(
            Color(0xFFC14F8C),
            listOf(
                0.789f to 0.262f,
                0.820f to 0.266f,
                0.812f to 0.410f,
                0.734f to 0.500f,
                0.708f to 0.508f,
                0.722f to 0.476f,
                0.770f to 0.400f,
            ),
            dot = 0.781f to 0.388f,
        ),
        Footprint(
            Color(0xFF492E69),
            listOf(
                0.749f to 0.527f,
                0.822f to 0.529f,
                0.836f to 0.565f,
                0.836f to 0.648f,
                0.820f to 0.693f,
                0.809f to 0.699f,
                0.711f to 0.699f,
                0.709f to 0.676f,
                0.733f to 0.648f,
                0.733f to 0.566f,
                0.749f to 0.560f,
            ),
            dot = 0.781f to 0.611f,
        ),
        Footprint(
            Color(0xFF0D9BE0),
            listOf(
                0.725f to 0.731f,
                0.699f to 0.759f,
                0.720f to 0.822f,
                0.772f to 0.884f,
                0.800f to 0.854f,
                0.876f to 0.852f,
                0.876f to 0.817f,
                0.804f to 0.815f,
            ),
            dot = 0.800f to 0.829f,
        ),
        Footprint(
            Color(0xFFF8B11C),
            listOf(0.886f to 0.733f, 0.932f to 0.733f, 0.932f to 0.867f, 0.886f to 0.867f),
            dot = 0.909f to 0.799f,
        ),
        Footprint(
            Color(0xFF65AC46),
            listOf(
                0.310f to 0.872f,
                0.356f to 0.858f,
                0.356f to 0.904f,
                0.319f to 0.931f,
                0.294f to 0.888f,
            ),
            dot = 0.325f to 0.896f,
        ),
    )

private val roadLines =
    listOf(
        listOf(0.026f to 0.00f, 0.026f to 1.00f),
        listOf(0.026f to 0.195f, 0.210f to 0.195f),
        listOf(0.236f to 0.250f, 0.236f to 0.370f),
        listOf(
            0.746f to 0.02f,
            0.780f to 0.07f,
            0.815f to 0.11f,
            0.835f to 0.16f,
            0.845f to 0.22f,
            0.854f to 0.40f,
            0.856f to 0.60f,
            0.862f to 0.70f,
            0.875f to 0.75f,
        ),
        listOf(0.700f to 0.09f, 0.760f to 0.07f, 0.820f to 0.12f, 0.860f to 0.18f),
        listOf(0.026f to 0.64f, 0.120f to 0.72f, 0.180f to 0.76f, 0.150f to 0.84f, 0.080f to 0.92f, 0.026f to 0.98f),
        listOf(0.390f to 0.80f, 0.430f to 0.86f, 0.470f to 0.92f, 0.520f to 0.97f),
        listOf(0.640f to 0.78f, 0.720f to 0.84f, 0.820f to 0.88f, 0.940f to 0.92f, 1.020f to 0.94f),
        listOf(0.280f to 0.98f, 0.380f to 0.94f, 0.500f to 0.96f, 0.640f to 1.00f),
    )

// cx, cy, rx, ry as fractions of width (rx) and height (ry).
private val roadOvals =
    listOf(
        0.565f to 0.055f to (0.185f to 0.100f),
        0.537f to 0.668f to (0.148f to 0.112f),
    )

private val spots =
    listOf(
        Spot(MeetupZone.LIBRARY_ENTRANCE, 0.547f, 0.415f),
        Spot(MeetupZone.CASGRAIN_LOUNGE, 0.365f, 0.489f),
        Spot(MeetupZone.AME_ENTRANCE, 0.709f, 0.499f),
        Spot(MeetupZone.STEWART_CAFETERIA, 0.785f, 0.669f),
    )

/**
 * Campus footprints from the John Abbott map. Green chips are the only meetup spots.
 * [onSelect] makes those chips tappable. Without it, only [selected] is marked.
 * [compact] letterboxes the map inside the space it is given instead of stretching it.
 */
@Composable
fun CampusMap(
    selected: MeetupZone?,
    modifier: Modifier = Modifier,
    onSelect: ((MeetupZone) -> Unit)? = null,
    compact: Boolean = false,
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val shape = MaterialTheme.shapes.medium
    if (compact) {
        BoxWithConstraints(modifier.semantics { contentDescription = "Campus map. Green areas are meetup locations." }) {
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
            modifier =
                modifier
                    .fillMaxWidth()
                    .aspectRatio(MAP_ASPECT)
                    .clip(shape)
                    .border(1.dp, outline, shape)
                    .background(Ground)
                    .semantics { contentDescription = "Campus map. Green areas are meetup locations." },
        )
    }
}

@Composable
private fun MapFrame(
    selected: MeetupZone?,
    onSelect: ((MeetupZone) -> Unit)?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawCampus(selected, interactive = onSelect != null)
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
    selected: MeetupZone?,
    interactive: Boolean,
) {
    val roadWidth = max(1.dp.toPx(), size.width * (12f / 1024f))
    val roadStroke =
        Stroke(width = roadWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    roadOvals.forEach { (center, radii) ->
        val (cx, cy) = center
        val (rx, ry) = radii
        drawPath(
            Path().apply {
                addOval(
                    Rect(
                        size.width * (cx - rx),
                        size.height * (cy - ry),
                        size.width * (cx + rx),
                        size.height * (cy + ry),
                    ),
                )
            },
            Road,
            style = roadStroke,
        )
    }
    roadLines.forEach { line -> drawRoad(line, roadStroke) }
    val outline = max(1.dp.toPx(), size.height * (2.2f / 791f))
    val shadowX = size.width * (2f / 1024f)
    val shadowY = size.height * (5f / 791f)
    footprints.forEach { building ->
        drawPath(polygon(building.points, shadowX, shadowY), Color(0x1A000000))
        val path = polygon(building.points)
        drawPath(path, building.color)
        drawPath(path, Color.White, style = Stroke(width = outline, join = StrokeJoin.Round))
    }
    val dotRadius = max(1.25.dp.toPx(), size.minDimension * (4.5f / 791f))
    footprints.forEach { building ->
        val dot = building.dot ?: return@forEach
        drawCircle(
            color = Color.White,
            radius = dotRadius,
            center = Offset(size.width * dot.first, size.height * dot.second),
        )
    }
    spots.forEach { spot ->
        val chosen = spot.zone == selected
        if (!interactive && !chosen) return@forEach
        drawChip(spot, chosen, outline, dotRadius)
    }
}

private fun DrawScope.drawChip(
    spot: Spot,
    chosen: Boolean,
    outline: Float,
    dotRadius: Float,
) {
    val center = Offset(size.width * spot.x, size.height * spot.y)
    val chip = Size(size.width * (36f / 1024f), size.height * (28f / 791f))
    val topLeft = center - Offset(chip.width / 2f, chip.height / 2f)
    val corner = CornerRadius(chip.height * 0.32f, chip.height * 0.32f)
    val halo = max(chip.width, chip.height) * if (chosen) 1.2f else 0.9f
    drawCircle(
        color = SpotGreen.copy(alpha = if (chosen) 0.42f else 0.24f),
        radius = halo,
        center = center,
    )
    drawRoundRect(color = SpotGreen, topLeft = topLeft, size = chip, cornerRadius = corner)
    drawRoundRect(
        color = Color.White,
        topLeft = topLeft,
        size = chip,
        cornerRadius = corner,
        style = Stroke(width = outline),
    )
    drawCircle(color = Color.White, radius = dotRadius, center = center)
}

private fun DrawScope.polygon(
    points: List<Pair<Float, Float>>,
    dx: Float = 0f,
    dy: Float = 0f,
): Path =
    Path().apply {
        val first = points.first()
        moveTo(size.width * first.first + dx, size.height * first.second + dy)
        points.drop(1).forEach { (x, y) -> lineTo(size.width * x + dx, size.height * y + dy) }
        close()
    }

private fun DrawScope.drawRoad(
    points: List<Pair<Float, Float>>,
    stroke: Stroke,
) {
    val path =
        Path().apply {
            val first = points.first()
            moveTo(size.width * first.first, size.height * first.second)
            points.drop(1).forEach { (x, y) -> lineTo(size.width * x, size.height * y) }
        }
    drawPath(path, Road, style = stroke)
}
