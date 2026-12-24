package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.engine.PathfindingEngine
import com.example.data.model.Building
import com.example.data.model.College
import com.example.data.model.Exam
import com.example.data.model.ExamStatus
import com.example.data.model.Place
import com.example.data.model.PlaceType
import com.example.data.model.SeatAllocation
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.DemoSeedData
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MapMode

@Composable
fun ExploreHomeScreen(
    profile: UserProfile?,
    colleges: List<College>,
    activeCollege: College?,
    buildings: List<Building>,
    places: List<Place>,
    exams: List<Exam>,
    seatAllocations: List<SeatAllocation>,
    searchQuery: String,
    selectedPlaceType: PlaceType?,
    onSearchChange: (String) -> Unit,
    onSelectTypeFilter: (PlaceType?) -> Unit,
    onSwitchCollege: (String) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onCreateCollege: (name: String, code: String, city: String, tagline: String) -> Unit,
    onNavigateToPlace: (Place, MapMode) -> Unit,
    onApplyQrDeepLink: (String) -> Unit,
    onOpenTab: (AppTab) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCollegeMenu by remember { mutableStateOf(false) }
    var showNewCollegeDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    val role = profile?.roleEnum ?: UserRole.STUDENT
    val roll = profile?.rollNumber.orEmpty()

    val filteredPlaces = remember(places, searchQuery, selectedPlaceType) {
        places.filter { place ->
            val matchesType = selectedPlaceType == null || place.typeEnum == selectedPlaceType
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                place.name.lowercase().contains(q) ||
                place.roomNumber.lowercase().contains(q) ||
                place.buildingName.lowercase().contains(q) ||
                place.facultyName.lowercase().contains(q) ||
                place.typeEnum.label.lowercase().contains(q)
            matchesType && matchesQuery
        }
    }

    val studentNextSeat = remember(seatAllocations, exams, roll) {
        if (roll.isBlank()) null
        else seatAllocations.firstOrNull { seat ->
            seat.published && seat.rollNumber.equals(roll, ignoreCase = true)
        }?.let { seat ->
            val exam = exams.firstOrNull { it.id == seat.examId && it.statusEnum == ExamStatus.PUBLISHED }
            if (exam != null) seat to exam else null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header with Active College Switcher & Sign Out
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .clickable { showCollegeMenu = true }
                            .testTag("college_switcher_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = "Active college",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = activeCollege?.name ?: "Loading Campus...",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(activeCollege?.code ?: "")
                                        if (activeCollege?.demo == true) append(" • Demo Mode")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Switch college"
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showCollegeMenu,
                        onDismissRequest = { showCollegeMenu = false }
                    ) {
                        colleges.forEach { college ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(college.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${college.code}${if (college.demo) " (Demo)" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Apartment, contentDescription = null)
                                },
                                onClick = {
                                    showCollegeMenu = false
                                    onSwitchCollege(college.id)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Register New College", color = MaterialTheme.colorScheme.primary) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.AddBusiness,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showCollegeMenu = false
                                showNewCollegeDialog = true
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Role Switcher Strip
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(UserRole.entries) { itemRole ->
                    FilterChip(
                        selected = role == itemRole,
                        onClick = { onSwitchRole(itemRole) },
                        label = { Text(itemRole.label) },
                        modifier = Modifier.testTag("role_chip_${itemRole.name.lowercase()}")
                    )
                }
            }
        }

        // Smart Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_search_input"),
                placeholder = { Text("Search rooms (105), labs, library, faculty, gates...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = "Search")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large
            )
        }

        // Quick Category Filter Chips
        item {
            val quickCategories = listOf(
                PlaceType.CLASSROOM,
                PlaceType.LAB,
                PlaceType.LIBRARY,
                PlaceType.WASHROOM,
                PlaceType.GATE,
                PlaceType.PARKING,
                PlaceType.FACULTY_OFFICE,
                PlaceType.EXAM_HALL
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickCategories) { cat ->
                    FilterChip(
                        selected = selectedPlaceType == cat,
                        onClick = { onSelectTypeFilter(cat) },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        // Empty-State Onboarding Card when a newly created college has 0 buildings
        if (buildings.isEmpty() && places.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_campus_1797933756492),
                            contentDescription = "New campus setup illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Text(
                            text = "Your new campus is a blank canvas",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Import buildings via OpenStreetMap coordinates, upload a CSV of rooms, or add blocks manually in the Admin Console.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onOpenTab(AppTab.ADMIN) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("empty_state_open_admin_button")
                        ) {
                            Icon(Icons.Rounded.AddBusiness, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start Campus Data Setup")
                        }
                    }
                }
            }
        } else {
            // Student Exam Seat Card (if Student or Faculty/Admin previewing roll)
            if (studentNextSeat != null && searchQuery.isBlank() && selectedPlaceType == null) {
                val (seat, exam) = studentNextSeat
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "ROLL ${seat.rollNumber} • SEAT ${seat.seatLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = exam.examDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                            Text(
                                text = "${exam.courseCode}: ${exam.subject}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "${seat.buildingName} • ${PathfindingEngine.formatFloor(seat.floor)} • Room ${seat.roomNumber}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        val targetPlace = places.firstOrNull { it.id == seat.roomId }
                                        if (targetPlace != null) {
                                            onNavigateToPlace(targetPlace, MapMode.INDOOR)
                                        } else {
                                            onOpenTab(AppTab.EXAMS)
                                        }
                                    },
                                    modifier = Modifier.testTag("home_route_to_seat_button")
                                ) {
                                    Icon(Icons.Rounded.Directions, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Route to Seat")
                                }
                                OutlinedButton(
                                    onClick = { onOpenTab(AppTab.EXAMS) },
                                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Icon(Icons.Rounded.EventSeat, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("All Exams")
                                }
                            }
                        }
                    }
                }
            }

            // Quick Actions: 3D View, QR Indoor Check-in, Raahi AI
            if (searchQuery.isBlank() && selectedPlaceType == null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            icon = Icons.Rounded.QrCode2,
                            title = "QR Check-in",
                            subtitle = "Indoor start",
                            onClick = { showQrDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_qr_button")
                        )
                        QuickActionTile(
                            icon = Icons.Rounded.Business,
                            title = "3D Campus",
                            subtitle = "${buildings.size} blocks",
                            onClick = {
                                places.firstOrNull()?.let { onNavigateToPlace(it, MapMode.VIEW_3D) }
                                    ?: onOpenTab(AppTab.MAPS)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_3d_button")
                        )
                        QuickActionTile(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Raahi AI",
                            subtitle = "Grounded Q&A",
                            onClick = { onOpenTab(AppTab.ASSISTANT) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_ai_button")
                        )
                    }
                }
            }

            // Directory Results Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank() && selectedPlaceType == null) {
                            "Campus Directory (${filteredPlaces.size})"
                        } else {
                            "Matching Locations (${filteredPlaces.size})"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = { showNewCollegeDialog = true }) {
                        Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New College")
                    }
                }
            }

            if (filteredPlaces.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No matching rooms or facilities", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Try clearing your filter or ask Raahi AI for help.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredPlaces, key = { it.id }) { place ->
                    PlaceDirectoryCard(
                        place = place,
                        onRouteClick = { onNavigateToPlace(place, MapMode.MAP_2D) },
                        onIndoorClick = { onNavigateToPlace(place, MapMode.INDOOR) }
                    )
                }
            }
        }
    }

    if (showNewCollegeDialog) {
        CreateCollegeDialog(
            onDismiss = { showNewCollegeDialog = false },
            onConfirm = { name, code, city, tagline ->
                showNewCollegeDialog = false
                onCreateCollege(name, code, city, tagline)
            }
        )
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
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlaceDirectoryCard(
    place: Place,
    onRouteClick: () -> Unit,
    onIndoorClick: () -> Unit
) {
    val icon = when (place.typeEnum) {
        PlaceType.LAB -> Icons.Rounded.Science
        PlaceType.LIBRARY -> Icons.Rounded.MenuBook
        PlaceType.WASHROOM -> Icons.Rounded.Wc
        PlaceType.PARKING -> Icons.Rounded.LocalParking
        else -> Icons.Rounded.Apartment
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = place.typeEnum.label,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (place.verified) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = "${place.buildingName} • ${PathfindingEngine.formatFloor(place.floor)}${if (place.roomNumber.isNotBlank()) " • #${place.roomNumber}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildString {
                    append(place.openHours)
                    if (place.capacity > 0) append(" • Cap ${place.capacity}")
                    if (place.facultyName.isNotBlank()) append(" • ${place.facultyName}")
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onIndoorClick,
                modifier = Modifier.testTag("indoor_btn_${place.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apartment,
                    contentDescription = "Open indoor floor plan",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onRouteClick,
                modifier = Modifier.testTag("route_btn_${place.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    contentDescription = "Navigate here",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun CreateCollegeDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, code: String, city: String, tagline: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register New College") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Each college gets an isolated database workspace with clean empty-state onboarding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("College Name") },
                    placeholder = { Text("e.g. National Institute of Tech") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("College Code") },
                    placeholder = { Text("e.g. NIT-2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Tagline (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, code, city, tagline) },
                enabled = name.trim().length >= 2 && code.trim().length >= 2
            ) {
                Text("Create Workspace")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun QrCheckInDialog(
    onDismiss: () -> Unit,
    onApplyQr: (String) -> Unit
) {
    var qrInput by remember { mutableStateOf(DemoSeedData.qrTestLinks[2].second) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("QR Indoor Check-in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Paste a campus QR deep link (?building=...&floor=...&node=...) or pick a demo kiosk QR below to set your indoor starting point.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qrInput,
                    onValueChange = { qrInput = it },
                    label = { Text("QR Deep Link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DemoSeedData.qrTestLinks.forEach { (label, link) ->
                        AssistChip(
                            onClick = { qrInput = link },
                            label = { Text("$label ($link)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApplyQr(qrInput) },
                enabled = qrInput.isNotBlank()
            ) {
                Text("Set Start Location")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
