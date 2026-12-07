package com.MatthewBaerg.certmaster.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Foundation
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Carpenter
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.House
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Roofing
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.Plumbing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.MatthewBaerg.certmaster.ui.theme.CertTheme

/** Maps the "icon" value in each trade file to an icon. */
fun tradeIcon(key: String): ImageVector = when (key) {
    "hvac" -> Icons.Rounded.Thermostat
    "bolt" -> Icons.Rounded.Bolt
    "water" -> Icons.Rounded.Plumbing
    "water_drop" -> Icons.Rounded.WaterDrop
    "cdl" -> Icons.Rounded.LocalShipping
    "car" -> Icons.Rounded.DirectionsCar
    "hammer" -> Icons.Rounded.Carpenter
    "drywall" -> Icons.Rounded.Layers
    "sheet_metal" -> Icons.Rounded.Air
    "tractor" -> Icons.Rounded.Agriculture
    "solar_power" -> Icons.Rounded.WbSunny
    "roofing" -> Icons.Rounded.Roofing
    "forklift" -> Icons.Rounded.Inventory
    "format_paint" -> Icons.Rounded.FormatPaint
    "grass" -> Icons.Rounded.Grass
    "bug_report" -> Icons.Rounded.BugReport
    "lock" -> Icons.Rounded.Key
    "settings_remote" -> Icons.Rounded.SettingsRemote
    "settings" -> Icons.Rounded.PrecisionManufacturing
    "search" -> Icons.Rounded.House
    "directions_boat" -> Icons.Rounded.DirectionsBoat
    "warning" -> Icons.Rounded.Warning
    "wind_power" -> Icons.Rounded.WindPower
    "construction" -> Icons.Rounded.Construction
    "elevator" -> Icons.Rounded.Elevator
    "map" -> Icons.Rounded.Map
    "router" -> Icons.Rounded.Router
    "forest" -> Icons.Rounded.Forest
    "window" -> Icons.Rounded.Window
    "wall" -> Icons.Rounded.Foundation
    "welding" -> Icons.Rounded.Whatshot
    else -> Icons.Rounded.Build
}

/** The trade's icon on a tinted rounded square. */
@Composable
fun TradeBadge(iconKey: String, modifier: Modifier = Modifier, size: Dp = 48.dp, selected: Boolean = false) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(tradeIcon(iconKey), contentDescription = null, tint = fg, modifier = Modifier.size(size * 0.52f))
    }
}

/** A circular progress ring with content in the middle. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    stroke: Dp = 10.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable () -> Unit = {},
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val arcSize = Size(this.size.width - w, this.size.height - w)
            val topLeft = Offset(w / 2, w / 2)
            drawArc(trackColor, -90f, 360f, false, topLeft, arcSize, style = Stroke(w))
            if (animated > 0f) {
                drawArc(color, -90f, 360f * animated, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** A thin rounded progress bar. */
@Composable
fun SlimBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "bar")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        if (animated > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** Small gold "PRO" label. */
@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.horizontalGradient(CertTheme.extra.goldGradient))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text("PRO", style = MaterialTheme.typography.labelSmall, color = Color(0xFF2B1D00), fontWeight = FontWeight.Bold)
    }
}

/** Gold circle with the Pro icon. */
@Composable
fun ProEmblem(size: Dp = 64.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(CertTheme.extra.goldGradient)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFF2B1D00), modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        trailing()
    }
}

/** A number with a label, used on the progress tab and results. */
@Composable
fun StatTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A row of seven bars for the last week's activity. */
@Composable
fun WeekBars(values: List<Int>, labels: List<String>, goal: Int, modifier: Modifier = Modifier) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(goal).coerceAtLeast(1)
    val primary = MaterialTheme.colorScheme.primary
    val met = CertTheme.extra.success
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(32.dp)) {
                Text(
                    if (v > 0) v.toString() else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .width(22.dp)
                        .height(96.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                    val fraction = v.toFloat() / max
                    if (fraction > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(96.dp * fraction)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (v >= goal) met else primary),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(labels[i], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
