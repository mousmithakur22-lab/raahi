package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.engine.NavigationRoute
import com.example.data.engine.PathfindingEngine
import com.example.data.model.Building
import com.example.data.model.NavEdge
import com.example.data.model.Place
import com.example.data.model.PlaceType
import com.example.ui.viewmodel.MapMode
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CampusMapsScreen(
    mapMode: MapMode,
    buildings: List<Building>,
    places: List<Place>,
    navEdges: List<NavEdge>,
    startPlaceId: String?,
    destinationPlaceId: String?,
    selectedBuildingId: String?,
    selectedFloor: Int,
    accessibleOnly: Boolean,
    activeRoute: NavigationRoute?,
    onMapModeChange: (MapMode) -> Unit,
    onSelectStart: (String?) -> Unit,
    onSelectDestination: (String?) -> Unit,
    onSelectBuilding: (String?) -> Unit,
    onSelectFloor: (Int) -> Unit,
    onToggleAccessible: (Boolean) -> Unit,
    onApplyQrDeepLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    val startPlace = places.firstOrNull { it.id == startPlaceId }
    val endPlace = places.firstOrNull { it.id == destinationPlaceId }
    val activeBuilding = buildings.firstOrNull { it.id == selectedBuildingId } ?: buildings.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Segmented Map Mode Switcher: 2D | 3D | Indoor
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val modes = listOf(
                Triple(MapMode.MAP_2D, "2D Campus", Icons.Rounded.MyLocation),
                Triple(MapMode.VIEW_3D, "3D View", Icons.Rounded.ViewInAr),
                Triple(MapMode.INDOOR, "Indoor Plan", Icons.Rounded.Layers)
            )
            modes.forEachIndexed { idx, (mode, label, icon) ->
                SegmentedButton(
                    selected = mapMode == mode,
                    onClick = { onMapModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("map_mode_${mode.name.lowercase()}")
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Route Picker & Accessible / QR controls
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showStartPicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("route_start_picker"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "From: ${startPlace?.name ?: "Select start"}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        DropdownMenu(
                            expanded = showStartPicker,
                            onDismissRequest = { showStartPicker = false }
                        ) {
                            places.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} (${p.buildingName}, ${PathfindingEngine.formatFloor(p.floor)})") },
                                    onClick = {
                                        showStartPicker = false
                                        onSelectStart(p.id)
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showEndPicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("route_end_picker"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "To: ${endPlace?.name ?: "Destination"}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        DropdownMenu(
                            expanded = showEndPicker,
                            onDismissRequest = { showEndPicker = false }
                        ) {
                            places.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} (${p.buildingName}, ${PathfindingEngine.formatFloor(p.floor)})") },
                                    onClick = {
                                        showEndPicker = false
                                        onSelectDestination(p.id)
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Accessible,
                            contentDescription = "Accessible route",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Step-free route", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = accessibleOnly,
                            onCheckedChange = onToggleAccessible
                        )
                    }

                    OutlinedButton(
                        onClick = { showQrDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("maps_qr_checkin_button")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("QR Check-in", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Main Interactive Map Canvas Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            when (mapMode) {
                MapMode.MAP_2D -> {
                    Campus2DMapCanvas(
                        buildings = buildings,
                        places = places,
                        edges = navEdges,
                        activeRoute = activeRoute,
                        selectedBuildingId = selectedBuildingId,
                        onBuildingTap = { b ->
                            onSelectBuilding(b.id)
                            val firstPlace = places.firstOrNull { it.buildingId == b.id }
                            if (firstPlace != null) onSelectDestination(firstPlace.id)
                        }
                    )
                }
                MapMode.VIEW_3D -> {
                    Campus3DExtrudedCanvas(
                        buildings = buildings,
                        activeRoute = activeRoute,
                        selectedBuildingId = selectedBuildingId,
                        onBuildingTap = { b ->
                            onSelectBuilding(b.id)
                            val firstPlace = places.firstOrNull { it.buildingId == b.id }
                            if (firstPlace != null) onSelectDestination(firstPlace.id)
                        }
                    )
                }
                MapMode.INDOOR -> {
                    IndoorFloorPlanView(
                        buildings = buildings,
                        activeBuilding = activeBuilding,
                        places = places,
                        selectedFloor = selectedFloor,
                        activeRoute = activeRoute,
                        onSelectBuilding = onSelectBuilding,
                        onSelectFloor = onSelectFloor,
                        onSelectPlace = { p -> onSelectDestination(p.id) }
                    )
                }
            }
        }

        // Turn-by-Turn Route Summary Card
        if (activeRoute != null) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${activeRoute.totalDistanceMeters.roundToInt()} m • ~${activeRoute.estimatedMinutes} min walk",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (activeRoute.floorTransitions > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${activeRoute.floorTransitions} floor change",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.height(92.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(activeRoute.steps) { step ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (step.indoor) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                                Text(
                                    text = step.instruction,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog) {
        QrCheckInDialog(
            onDismiss = { showQrDialog = false },
            onApplyQr = { link ->
                showQrDialog = false
                onApplyQrDeepLink(link)
            }
        )
    }
}

@Composable
private fun Campus2DMapCanvas(
    buildings: List<Building>,
    places: List<Place>,
    edges: List<NavEdge>,
    activeRoute: NavigationRoute?,
    selectedBuildingId: String?,
    onBuildingTap: (Building) -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val textMeasurer = rememberTextMeasurer()

    val bgColor = Color(0xFFF3EFE6)
    val gridColor = Color(0xFFE0D9CC)
    val roadColor = Color(0xFFD6CEC0)
    val routeColor = MaterialTheme.colorScheme.secondary
    val startColor = MaterialTheme.colorScheme.tertiary
    val selectedStroke = MaterialTheme.colorScheme.secondary

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.75f, 2.8f)
                        panOffset += pan
                    }
                }
                .pointerInput(buildings, scale, panOffset) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val tapped = buildings.minByOrNull { b ->
                            val bx = (b.mapX.toFloat() / 1000f) * w * scale + panOffset.x
                            val by = (b.mapY.toFloat() / 1000f) * h * scale + panOffset.y
                            hypot(tap.x - bx, tap.y - by)
                        }
                        if (tapped != null) {
                            val bx = (tapped.mapX.toFloat() / 1000f) * w * scale + panOffset.x
                            val by = (tapped.mapY.toFloat() / 1000f) * h * scale + panOffset.y
                            if (hypot(tap.x - bx, tap.y - by) <= 72f * scale) {
                                onBuildingTap(tapped)
                            }
                        }
                    }
                }
        ) {
            drawRect(color = bgColor)

            // OSM-style Campus Grid
            val step = 50f * scale
            var gx = (panOffset.x % step)
            while (gx < size.width) {
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += step
            }
            var gy = (panOffset.y % step)
            while (gy < size.height) {
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += step
            }

            fun toScreen(mx: Double, my: Double): Offset = Offset(
                x = (mx.toFloat() / 1000f) * size.width * scale + panOffset.x,
                y = (my.toFloat() / 1000f) * size.height * scale + panOffset.y
            )

            // Campus walkways (outdoor NavEdges)
            val placeMap = places.associateBy { it.id }
            edges.filter { !it.indoor }.forEach { edge ->
                val a = placeMap[edge.fromPlaceId]
                val b = placeMap[edge.toPlaceId]
                if (a != null && b != null) {
                    drawLine(
                        color = roadColor,
                        start = toScreen(a.mapX, a.mapY),
                        end = toScreen(b.mapX, b.mapY),
                        strokeWidth = 7f * scale,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Building Footprints
            buildings.forEach { b ->
                val center = toScreen(b.mapX, b.mapY)
                val bw = 76f * scale
                val bh = 54f * scale
                val fill = parseColorSafe(b.colorHex, Color(0xFF0C3A47))
                val isSelected = b.id == selectedBuildingId

                drawRoundRect(
                    color = fill.copy(alpha = 0.90f),
                    topLeft = Offset(center.x - bw / 2f, center.y - bh / 2f),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(12f * scale, 12f * scale)
                )
                if (isSelected) {
                    drawRoundRect(
                        color = selectedStroke,
                        topLeft = Offset(center.x - bw / 2f - 4f, center.y - bh / 2f - 4f),
                        size = Size(bw + 8f, bh + 8f),
                        cornerRadius = CornerRadius(14f * scale, 14f * scale),
                        style = Stroke(width = 3.5f)
                    )
                }
                drawCenteredLabel(
                    textMeasurer = textMeasurer,
                    text = b.shortCode,
                    center = center,
                    color = Color.White,
                    fontSizeSp = (11f * scale.coerceIn(0.85f, 1.3f))
                )
            }

            // Active A* / Dijkstra Route Overlay
            if (activeRoute != null && activeRoute.pathPlaces.size >= 2) {
                val path = Path()
                activeRoute.pathPlaces.forEachIndexed { idx, p ->
                    val pt = toScreen(p.mapX, p.mapY)
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = routeColor,
                    style = Stroke(
                        width = 6f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f)
                    )
                )
                val startPt = toScreen(activeRoute.startPlace.mapX, activeRoute.startPlace.mapY)
                val endPt = toScreen(activeRoute.endPlace.mapX, activeRoute.endPlace.mapY)
                drawCircle(color = startColor, radius = 11f, center = startPt)
                drawCircle(color = Color.White, radius = 5f, center = startPt)
                drawCircle(color = routeColor, radius = 13f, center = endPt)
                drawCircle(color = Color.White, radius = 5f, center = endPt)
            }
        }

        // OSM Attribution / Zoom Hint Pill
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                text = "2D Campus Map • Drag & Pinch • Tap building",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun Campus3DExtrudedCanvas(
    buildings: List<Building>,
    activeRoute: NavigationRoute?,
    selectedBuildingId: String?,
    onBuildingTap: (Building) -> Unit
) {
    var yawDegrees by remember { mutableFloatStateOf(35f) }
    var pitchFactor by remember { mutableFloatStateOf(0.55f) }
    val textMeasurer = rememberTextMeasurer()

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        yawDegrees = (yawDegrees + dragAmount.x * 0.35f) % 360f
                        pitchFactor = (pitchFactor - dragAmount.y * 0.0015f).coerceIn(0.35f, 0.85f)
                    }
                }
        ) {
            // Sky-to-ground architectural gradient
            drawRect(color = Color(0xFFECE8DF))

            val cx = size.width / 2f
            val cy = size.height * 0.56f
            val rad = Math.toRadians(yawDegrees.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val worldScale = size.minDimension * 0.65f

            fun project3D(mx: Double, my: Double, z: Float): Offset {
                val nx = ((mx - 500.0) / 500.0).toFloat()
                val ny = ((my - 500.0) / 500.0).toFloat()
                val rx = nx * cosA - ny * sinA
                val ry = nx * sinA + ny * cosA
                return Offset(
                    x = cx + rx * worldScale,
                    y = cy + ry * worldScale * pitchFactor - z
                )
            }

            // Ground plane diamond
            val g1 = project3D(100.0, 100.0, 0f)
            val g2 = project3D(900.0, 100.0, 0f)
            val g3 = project3D(900.0, 900.0, 0f)
            val g4 = project3D(100.0, 900.0, 0f)
            val groundPath = Path().apply {
                moveTo(g1.x, g1.y); lineTo(g2.x, g2.y); lineTo(g3.x, g3.y); lineTo(g4.x, g4.y); close()
            }
            drawPath(groundPath, color = Color(0xFFE1DBCE))
            drawPath(groundPath, color = Color(0xFFC5BCAE), style = Stroke(width = 2f))

            // Depth-sort buildings back-to-front by rotated Y
            val sortedBuildings = buildings.sortedBy { b ->
                val nx = ((b.mapX - 500.0) / 500.0)
                val ny = ((b.mapY - 500.0) / 500.0)
                nx * sinA + ny * cosA
            }

            sortedBuildings.forEach { b ->
                val half = 52.0
                val h = (b.heightMeters.toFloat() * 2.2f).coerceIn(18f, 95f)
                val baseColor = parseColorSafe(b.colorHex, Color(0xFF0C3A47))
                val isSelected = b.id == selectedBuildingId

                val b1 = project3D(b.mapX - half, b.mapY - half, 0f)
                val b2 = project3D(b.mapX + half, b.mapY - half, 0f)
                val b3 = project3D(b.mapX + half, b.mapY + half, 0f)
                val b4 = project3D(b.mapX - half, b.mapY + half, 0f)

                val t1 = project3D(b.mapX - half, b.mapY - half, h)
                val t2 = project3D(b.mapX + half, b.mapY - half, h)
                val t3 = project3D(b.mapX + half, b.mapY + half, h)
                val t4 = project3D(b.mapX - half, b.mapY + half, h)

                // Draw 4 side walls (painter's order with front-facing walls on top)
                val sides = listOf(
                    Triple(listOf(b1, b2, t2, t1), baseColor.copy(alpha = 0.78f), (b1.y + b2.y) / 2f),
                    Triple(listOf(b2, b3, t3, t2), baseColor.copy(alpha = 0.88f), (b2.y + b3.y) / 2f),
                    Triple(listOf(b3, b4, t4, t3), baseColor.copy(alpha = 0.96f), (b3.y + b4.y) / 2f),
                    Triple(listOf(b4, b1, t1, t4), baseColor.copy(alpha = 0.84f), (b4.y + b1.y) / 2f)
                ).sortedBy { it.third }

                sides.forEach { (pts, col, _) ->
                    val sidePath = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        lineTo(pts[1].x, pts[1].y)
                        lineTo(pts[2].x, pts[2].y)
                        lineTo(pts[3].x, pts[3].y)
                        close()
                    }
                    drawPath(sidePath, color = col)
                }

                // Roof face
                val roofPath = Path().apply {
                    moveTo(t1.x, t1.y); lineTo(t2.x, t2.y); lineTo(t3.x, t3.y); lineTo(t4.x, t4.y); close()
                }
                val roofColor = if (isSelected) Color(0xFFE86A33) else baseColor.copy(alpha = 1f)
                drawPath(roofPath, color = roofColor)
                drawPath(roofPath, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 2f))

                val roofCenter = Offset((t1.x + t3.x) / 2f, (t1.y + t3.y) / 2f)
                drawCenteredLabel(
                    textMeasurer = textMeasurer,
                    text = "${b.shortCode} (${b.floors}F)",
                    center = roofCenter,
                    color = Color.White,
                    fontSizeSp = 10f
                )
            }

            // 3D Floating Route Ribbon
            if (activeRoute != null && activeRoute.pathPlaces.size >= 2) {
                val routePath = Path()
                activeRoute.pathPlaces.forEachIndexed { idx, p ->
                    val z = 6f + p.floor.coerceAtLeast(0) * 14f
                    val pt = project3D(p.mapX, p.mapY, z)
                    if (idx == 0) routePath.moveTo(pt.x, pt.y) else routePath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = routePath,
                    color = Color(0xFFE86A33),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = "3D Campus View • Drag to orbit (${yawDegrees.roundToInt()}°)",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun IndoorFloorPlanView(
    buildings: List<Building>,
    activeBuilding: Building?,
    places: List<Place>,
    selectedFloor: Int,
    activeRoute: NavigationRoute?,
    onSelectBuilding: (String) -> Unit,
    onSelectFloor: (Int) -> Unit,
    onSelectPlace: (Place) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val buildingPlaces = remember(places, activeBuilding, selectedFloor) {
        places.filter {
            (activeBuilding == null || it.buildingId == activeBuilding.id) && it.floor == selectedFloor
        }
    }
    val floorsCount = (activeBuilding?.floors ?: 3).coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Building Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(buildings, key = { it.id }) { b ->
                FilterChip(
                    selected = b.id == activeBuilding?.id,
                    onClick = { onSelectBuilding(b.id) },
                    label = { Text(b.shortCode) }
                )
            }
        }

        // Floor Switcher
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Floor:", style = MaterialTheme.typography.labelMedium)
            (0 until floorsCount).forEach { fl ->
                FilterChip(
                    selected = selectedFloor == fl,
                    onClick = { onSelectFloor(fl) },
                    label = { Text(if (fl == 0) "GF" else "${fl}F") },
                    modifier = Modifier.testTag("floor_chip_$fl")
                )
            }
        }

        // Floor Plan Canvas (with optional uploaded image overlay via Coil)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .background(Color(0xFFFAF7F0))
        ) {
            val uriString = activeBuilding?.floorPlanUri
            if (!uriString.isNullOrBlank()) {
                AsyncImage(
                    model = Uri.parse(uriString),
                    contentDescription = "Uploaded floor plan",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            }

            val routeColor = MaterialTheme.colorScheme.secondary
            val nodeColor = MaterialTheme.colorScheme.primary
            val stairsColor = MaterialTheme.colorScheme.tertiary

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(buildingPlaces) {
                        detectTapGestures { tap ->
                            val tapped = buildingPlaces.minByOrNull { p ->
                                val px = p.floorPlanX.toFloat() * size.width
                                val py = p.floorPlanY.toFloat() * size.height
                                hypot(tap.x - px, tap.y - py)
                            }
                            if (tapped != null) {
                                val px = tapped.floorPlanX.toFloat() * size.width
                                val py = tapped.floorPlanY.toFloat() * size.height
                                if (hypot(tap.x - px, tap.y - py) <= 65f) {
                                    onSelectPlace(tapped)
                                }
                            }
                        }
                    }
            ) {
                // Architectural Blueprint Frame
                if (uriString.isNullOrBlank()) {
                    val pad = 26f
                    drawRoundRect(
                        color = Color(0xFF0C3A47).copy(alpha = 0.14f),
                        topLeft = Offset(pad, pad),
                        size = Size(size.width - pad * 2, size.height - pad * 2),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 4f)
                    )
                    // Central corridor guide
                    drawLine(
                        color = Color(0xFF0C3A47).copy(alpha = 0.12f),
                        start = Offset(pad + 20f, size.height * 0.5f),
                        end = Offset(size.width - pad - 20f, size.height * 0.5f),
                        strokeWidth = 28f,
                        cap = StrokeCap.Round
                    )
                }

                // Indoor path segments on this floor
                if (activeRoute != null) {
                    val floorPathPlaces = activeRoute.pathPlaces.filter {
                        (activeBuilding == null || it.buildingId == activeBuilding.id) && it.floor == selectedFloor
                    }
                    if (floorPathPlaces.size >= 2) {
                        val p = Path()
                        floorPathPlaces.forEachIndexed { idx, node ->
                            val pt = Offset(node.floorPlanX.toFloat() * size.width, node.floorPlanY.toFloat() * size.height)
                            if (idx == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
                        }
                        drawPath(
                            path = p,
                            color = routeColor,
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                            )
                        )
                    }
                }

                // Room & Node Pins
                buildingPlaces.forEach { place ->
                    val pt = Offset(
                        x = (place.floorPlanX.toFloat().coerceIn(0.08f, 0.92f)) * size.width,
                        y = (place.floorPlanY.toFloat().coerceIn(0.10f, 0.90f)) * size.height
                    )
                    val isDest = activeRoute?.endPlace?.id == place.id
                    val isStart = activeRoute?.startPlace?.id == place.id
                    val fill = when {
                        isDest -> routeColor
                        isStart -> stairsColor
                        place.typeEnum == PlaceType.STAIRS || place.typeEnum == PlaceType.ELEVATOR -> stairsColor
                        else -> nodeColor
                    }
                    drawCircle(color = fill, radius = 16f, center = pt)
                    drawCircle(color = Color.White, radius = 6f, center = pt)

                    val tag = place.roomNumber.ifBlank { place.name.take(10) }
                    drawCenteredLabel(
                        textMeasurer = textMeasurer,
                        text = tag,
                        center = Offset(pt.x, pt.y + 26f),
                        color = Color(0xFF122126),
                        fontSizeSp = 10f
                    )
                }
            }

            if (buildingPlaces.isEmpty()) {
                Text(
                    text = "No rooms mapped on ${PathfindingEngine.formatFloor(selectedFloor)} yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCenteredLabel(
    textMeasurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color,
    fontSizeSp: Float
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Bold
        )
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(
            x = (center.x - result.size.width / 2f).coerceIn(0f, (size.width - result.size.width).coerceAtLeast(0f)),
            y = (center.y - result.size.height / 2f).coerceIn(0f, (size.height - result.size.height).coerceAtLeast(0f))
        )
    )
}

private fun parseColorSafe(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
