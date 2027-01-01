package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.QsoViewModel
import com.example.ui.components.ios.IosBackButton
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LiquidGlassChip
import com.example.ui.components.liquid.LiquidGlassIconButton
import com.example.ui.components.liquid.LiquidGlassTextButton
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.util.GridDistanceHelper
import com.example.util.LogStatsCalculator
import com.example.util.LogbookStats
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsAndMapScreen(
    viewModel: QsoViewModel,
    onNavigateBack: () -> Unit
) {
    val qsos by viewModel.qsos.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentLogProfile.collectAsStateWithLifecycle()
    val isIosDesign = LocalLiquidGlassEnabled.current
    val stats = remember(qsos, currentProfile?.gridSquare) {
        LogStatsCalculator.calculate(qsos, currentProfile?.gridSquare.orEmpty())
    }
    var showPaths by remember { mutableStateOf(true) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Stats & Worked Map", fontWeight = FontWeight.Bold)
                        currentProfile?.logName?.takeIf { it.isNotBlank() }?.let { logName ->
                            Text(
                                text = logName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IosBackButton(onClick = onNavigateBack)
                },
                actions = {
                    if (stats.homeLatLon != null) {
                        LiquidGlassIconButton(onClick = { showPaths = !showPaths }) {
                            Icon(
                                imageVector = Icons.Default.Timeline,
                                contentDescription = "Toggle great-circle paths",
                                tint = if (showPaths) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            WorkedWorldMapCard(
                stats = stats,
                showPaths = showPaths,
                isIosDesign = isIosDesign
            )

            // Summary KPI grid
            StatsSectionHeader("OVERVIEW", isIosDesign)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard("Total QSOs", stats.totalQsos.toString(), null, isIosDesign, Modifier.weight(1f))
                    StatKpiCard("Unique Calls", stats.uniqueCallsigns.toString(), null, isIosDesign, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard("DXCC Entities", "${stats.uniqueDxccCount}", "of 340", isIosDesign, Modifier.weight(1f))
                    StatKpiCard("Worked Grids", "${stats.uniqueGrids.size}", "${stats.workedGrid4Cells.size} fields", isIosDesign, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard("CQ Zones", "${stats.uniqueCqZones.size}", "of 40", isIosDesign, Modifier.weight(1f))
                    StatKpiCard("ITU Zones", "${stats.uniqueItuZones.size}", "of 90", isIosDesign, Modifier.weight(1f))
                }
            }

            // Portable activity
            StatsSectionHeader("PORTABLE (POTA / SOTA)", isIosDesign)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKpiCard(
                    "POTA QSOs",
                    stats.potaQsosCount.toString(),
                    "${stats.uniquePotaRefs} park(s)",
                    isIosDesign,
                    Modifier.weight(1f)
                )
                StatKpiCard(
                    "SOTA QSOs",
                    stats.sotaQsosCount.toString(),
                    "${stats.uniqueSotaRefs} summit(s)",
                    isIosDesign,
                    Modifier.weight(1f)
                )
            }

            // Band breakdown
            if (stats.bandBreakdown.isNotEmpty()) {
                StatsSectionHeader("BAND BREAKDOWN", isIosDesign)
                BreakdownBarCard(
                    items = stats.bandBreakdown,
                    total = stats.totalQsos,
                    barColor = MaterialTheme.colorScheme.primary,
                    isIosDesign = isIosDesign
                )
            }

            // Mode breakdown
            if (stats.modeBreakdown.isNotEmpty()) {
                StatsSectionHeader("MODE BREAKDOWN", isIosDesign)
                BreakdownBarCard(
                    items = stats.modeBreakdown,
                    total = stats.totalQsos,
                    barColor = Color(0xFF00897B),
                    isIosDesign = isIosDesign
                )
            }

            // Top DXCC entities
            if (stats.topCountries.isNotEmpty()) {
                StatsSectionHeader("TOP DXCC ENTITIES", isIosDesign)
                StatsContainerCard(isIosDesign = isIosDesign) {
                    stats.topCountries.forEachIndexed { idx, (_, country, count) ->
                        val flag = getFlagEmojiForCountry(country)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (flag.isNotEmpty()) "$flag $country" else country,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count QSO${if (count == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (idx < stats.topCountries.lastIndex) {
                            IosCardHorizontalDivider(startIndent = 16.dp, endIndent = 16.dp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatsSectionHeader(title: String, isIosDesign: Boolean) {
    Text(
        text = title,
        style = if (isIosDesign) {
            MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        } else {
            MaterialTheme.typography.labelLarge
        },
        color = if (isIosDesign) IosTokens.placeholder else MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = if (isIosDesign) 8.dp else 0.dp, top = 4.dp)
    )
}

@Composable
private fun StatsContainerCard(
    isIosDesign: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (isIosDesign) {
        IosFormCard(modifier = modifier) { content() }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    subtitle: String?,
    isIosDesign: Boolean,
    modifier: Modifier = Modifier
) {
    StatsContainerCard(isIosDesign = isIosDesign, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BreakdownBarCard(
    items: List<Pair<String, Int>>,
    total: Int,
    barColor: Color,
    isIosDesign: Boolean
) {
    val maxCount = (items.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    StatsContainerCard(isIosDesign = isIosDesign) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.forEach { (name, count) ->
                val fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0.03f, 1f)
                val pct = if (total > 0) (count * 100f / total) else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$count (${String.format(Locale.US, "%.0f%%", pct)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(barColor.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkedWorldMapCard(
    stats: LogbookStats,
    showPaths: Boolean,
    isIosDesign: Boolean
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val oceanColor = if (isDark) Color(0xFF0E1B2A) else Color(0xFFE3EEF9)
    val landColor = if (isDark) Color(0xFF283848) else Color(0xFFCEDAE5)
    val landStrokeColor = if (isDark) Color(0xFF3E5266) else Color(0xFF9FB4C7)
    val graticuleColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val exactDotColor = Color(0xFF2E7D32)
    val approxDotColor = Color(0xFFF57C00)
    val homeColor = Color(0xFFD32F2F)

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    StatsContainerCard(isIosDesign = isIosDesign) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Worked World Map",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (scale > 1.05f || offsetX != 0f || offsetY != 0f) {
                    LiquidGlassTextButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Zoom", fontSize = 11.sp)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2.0f)
                    .clip(RoundedCornerShape(if (isIosDesign) 0.dp else 4.dp))
                    .background(oceanColor)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            if (newScale <= 1.01f) {
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                val maxPanX = size.width * (newScale - 1f) / 2f
                                val maxPanY = size.height * (newScale - 1f) / 2f
                                offsetX = (offsetX + pan.x).coerceIn(-maxPanX, maxPanX)
                                offsetY = (offsetY + pan.y).coerceIn(-maxPanY, maxPanY)
                            }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    fun toX(lon: Double): Float = ((lon + 180.0) / 360.0 * w).toFloat()
                    fun toY(lat: Double): Float = ((90.0 - lat) / 180.0 * h).toFloat()

                    // Maidenhead field graticule (every 20° lon, 10° lat)
                    var lon = -180
                    while (lon <= 180) {
                        val x = toX(lon.toDouble())
                        drawLine(graticuleColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.7f)
                        lon += 20
                    }
                    var lat = -80
                    while (lat <= 80) {
                        val y = toY(lat.toDouble())
                        drawLine(graticuleColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.7f)
                        lat += 20
                    }

                    // Continents
                    val path = Path()
                    for (poly in WorldMapGeometry.CONTINENTS) {
                        if (poly.size < 3) continue
                        path.reset()
                        path.moveTo(toX(poly[0].second), toY(poly[0].first))
                        for (i in 1 until poly.size) {
                            path.lineTo(toX(poly[i].second), toY(poly[i].first))
                        }
                        path.close()
                        drawPath(path, color = landColor)
                        drawPath(path, color = landStrokeColor, style = Stroke(width = 0.9f / scale.coerceAtLeast(1f)))
                    }

                    // Shaded worked 4-character Maidenhead grid squares
                    for (g4 in stats.workedGrid4Cells) {
                        val center = GridDistanceHelper.gridToLatLon(g4) ?: continue
                        val cellW = (2.0 / 360.0 * w).toFloat().coerceAtLeast(3f)
                        val cellH = (1.0 / 180.0 * h).toFloat().coerceAtLeast(3f)
                        val left = toX(center.lon - 1.0)
                        val top = toY(center.lat + 0.5)
                        drawRect(
                            color = exactDotColor.copy(alpha = 0.35f),
                            topLeft = Offset(left, top),
                            size = Size(cellW, cellH)
                        )
                    }

                    // Optional great-circle paths from home QTH
                    val home = stats.homeLatLon
                    if (showPaths && home != null) {
                        val maxArcs = 80
                        stats.mapPoints.take(maxArcs).forEach { pt ->
                            val segments = GridDistanceHelper.greatCircleSegments(
                                home,
                                com.example.util.LatLon(pt.lat, pt.lon),
                                steps = 18
                            )
                            for (seg in segments) {
                                if (seg.size < 2) continue
                                val arcPath = Path()
                                arcPath.moveTo(toX(seg[0].lon), toY(seg[0].lat))
                                for (i in 1 until seg.size) {
                                    arcPath.lineTo(toX(seg[i].lon), toY(seg[i].lat))
                                }
                                drawPath(
                                    path = arcPath,
                                    color = primaryColor.copy(alpha = if (pt.isExactGrid) 0.42f else 0.24f),
                                    style = Stroke(width = (1.1f / scale.coerceAtLeast(1f)).coerceAtLeast(0.4f))
                                )
                            }
                        }
                    }

                    // Worked points (exact grids & DXCC approximations)
                    for (pt in stats.mapPoints) {
                        val radius = ((2.4f + (pt.count.coerceAtMost(20) * 0.16f)) / scale.coerceAtLeast(1f) * 1.15f)
                            .coerceAtLeast(1.4f)
                        drawCircle(
                            color = if (pt.isExactGrid) exactDotColor else approxDotColor,
                            radius = radius,
                            center = Offset(toX(pt.lon), toY(pt.lat))
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.75f),
                            radius = radius,
                            center = Offset(toX(pt.lon), toY(pt.lat)),
                            style = Stroke(width = (0.7f / scale.coerceAtLeast(1f)).coerceAtLeast(0.25f))
                        )
                    }

                    // Home QTH marker
                    if (home != null) {
                        val hx = toX(home.lon)
                        val hy = toY(home.lat)
                        val r = (4.8f / scale.coerceAtLeast(1f)).coerceAtLeast(2.2f)
                        drawCircle(color = Color.White, radius = r + 1.2f / scale, center = Offset(hx, hy))
                        drawCircle(color = homeColor, radius = r, center = Offset(hx, hy))
                    }
                }
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MapLegendDot(homeColor, "Home QTH")
                MapLegendDot(exactDotColor, "Worked Grid")
                MapLegendDot(approxDotColor, "DXCC Entity")
                Text(
                    text = "Pinch to zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.6.dp, Color.White.copy(alpha = 0.8f), CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
