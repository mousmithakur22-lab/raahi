package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Building
import com.example.data.model.BuildingCategory
import com.example.data.model.College
import com.example.data.model.Place
import com.example.data.model.PlaceType

@Composable
fun AdminDashboardScreen(
    activeCollege: College?,
    buildings: List<Building>,
    places: List<Place>,
    onCreateCollege: (name: String, code: String, city: String, tagline: String) -> Unit,
    onAddBuilding: (name: String, code: String, category: BuildingCategory, floors: Int, hours: String, desc: String) -> Unit,
    onAddPlace: (
        building: Building,
        name: String,
        roomNumber: String,
        type: PlaceType,
        floor: Int,
        capacity: Int,
        fpX: Double,
        fpY: Double,
        hours: String,
        faculty: String
    ) -> Unit,
    onBulkImportCsv: (String) -> Unit,
    onImportOsm: (String) -> Unit,
    onUpdateFloorPlan: (buildingId: String, uri: String?, published: Boolean) -> Unit,
    onTogglePlaceVerified: (placeId: String, verified: Boolean) -> Unit,
    onDeleteBuilding: (buildingId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewCollegeDialog by remember { mutableStateOf(false) }

    // Building form state
    var bName by remember { mutableStateOf("") }
    var bCode by remember { mutableStateOf("") }
    var bCategory by remember { mutableStateOf(BuildingCategory.ACADEMIC) }
    var bFloors by remember { mutableStateOf("3") }
    var bHours by remember { mutableStateOf("08:00 AM - 08:00 PM") }
    var showCatMenu by remember { mutableStateOf(false) }

    // Room/Facility form state
    var selectedBuilding by remember(buildings) { mutableStateOf(buildings.firstOrNull()) }
    var showBuildingMenu by remember { mutableStateOf(false) }
    var rName by remember { mutableStateOf("") }
    var rNumber by remember { mutableStateOf("") }
    var rType by remember { mutableStateOf(PlaceType.CLASSROOM) }
    var showPlaceTypeMenu by remember { mutableStateOf(false) }
    var rFloor by remember { mutableStateOf("1") }
    var rCapacity by remember { mutableStateOf("40") }
    var rFaculty by remember { mutableStateOf("") }

    // CSV & OSM state
    var csvText by remember {
        mutableStateOf("301,45,3,Block A,CLASSROOM\n302,40,3,Block A,LAB\nWC-3,0,3,Block A,WASHROOM")
    }
    var osmText by remember {
        mutableStateOf("Research Park Annex,28.5468,77.1945,LAB\nSports Complex,28.5432,77.1938,FACILITY")
    }

    // Photo Picker for Floor Plan image
    var floorPlanTargetBuildingId by remember { mutableStateOf<String?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val bId = floorPlanTargetBuildingId
        if (uri != null && bId != null) {
            onUpdateFloorPlan(bId, uri.toString(), true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header & New College Registration
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Admin Campus Setup", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${activeCollege?.name ?: "Campus"} • ${buildings.size} buildings • ${places.size} nodes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    FilledTonalButton(
                        onClick = { showNewCollegeDialog = true },
                        modifier = Modifier.testTag("admin_new_college_button")
                    ) {
                        Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New College")
                    }
                }
            }
        }

        // 1. Add Building CRUD
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("1. Add Campus Building / Block", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bName,
                            onValueChange = { bName = it },
                            label = { Text("Building Name") },
                            placeholder = { Text("Block C") },
                            singleLine = true,
                            modifier = Modifier.weight(0.65f)
                        )
                        OutlinedTextField(
                            value = bCode,
                            onValueChange = { bCode = it },
                            label = { Text("Code") },
                            placeholder = { Text("BLK-C") },
                            singleLine = true,
                            modifier = Modifier.weight(0.35f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(0.55f)) {
                            OutlinedButton(
                                onClick = { showCatMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Type: ${bCategory.label}")
                            }
                            DropdownMenu(expanded = showCatMenu, onDismissRequest = { showCatMenu = false }) {
                                BuildingCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            bCategory = cat
                                            showCatMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = bFloors,
                            onValueChange = { bFloors = it },
                            label = { Text("Floors") },
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                    OutlinedTextField(
                        value = bHours,
                        onValueChange = { bHours = it },
                        label = { Text("Opening Hours") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddBuilding(
                                bName,
                                bCode,
                                bCategory,
                                bFloors.toIntOrNull() ?: 2,
                                bHours,
                                "${bCategory.label} added by Admin"
                            )
                            bName = ""
                            bCode = ""
                        },
                        enabled = bName.trim().length >= 2 && bCode.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_add_building_button")
                    ) {
                        Text("Save Building")
                    }
                }
            }
        }

        // 2. Add Room / Facility / Washroom / Gate / Lab
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("2. Add Room, Lab, Washroom or Facility", style = MaterialTheme.typography.titleMedium)

                    if (buildings.isEmpty()) {
                        Text(
                            "Create a building or import OSM/CSV first to attach rooms.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Box {
                            OutlinedButton(
                                onClick = { showBuildingMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Building: ${selectedBuilding?.name ?: buildings.first().name}")
                            }
                            DropdownMenu(expanded = showBuildingMenu, onDismissRequest = { showBuildingMenu = false }) {
                                buildings.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text("${b.name} (${b.shortCode})") },
                                        onClick = {
                                            selectedBuilding = b
                                            showBuildingMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rName,
                                onValueChange = { rName = it },
                                label = { Text("Room / Facility Name") },
                                placeholder = { Text("Robotics Lab 204") },
                                singleLine = true,
                                modifier = Modifier.weight(0.65f)
                            )
                            OutlinedTextField(
                                value = rNumber,
                                onValueChange = { rNumber = it },
                                label = { Text("Number") },
                                placeholder = { Text("204") },
                                singleLine = true,
                                modifier = Modifier.weight(0.35f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.weight(0.5f)) {
                                OutlinedButton(
                                    onClick = { showPlaceTypeMenu = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(rType.label)
                                }
                                DropdownMenu(expanded = showPlaceTypeMenu, onDismissRequest = { showPlaceTypeMenu = false }) {
                                    PlaceType.entries.forEach { pt ->
                                        DropdownMenuItem(
                                            text = { Text(pt.label) },
                                            onClick = {
                                                rType = pt
                                                showPlaceTypeMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = rFloor,
                                onValueChange = { rFloor = it },
                                label = { Text("Floor") },
                                singleLine = true,
                                modifier = Modifier.weight(0.25f)
                            )
                            OutlinedTextField(
                                value = rCapacity,
                                onValueChange = { rCapacity = it },
                                label = { Text("Cap") },
                                singleLine = true,
                                modifier = Modifier.weight(0.25f)
                            )
                        }
                        OutlinedTextField(
                            value = rFaculty,
                            onValueChange = { rFaculty = it },
                            label = { Text("Faculty / Contact (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val target = selectedBuilding ?: buildings.first()
                                onAddPlace(
                                    target,
                                    rName,
                                    rNumber,
                                    rType,
                                    rFloor.toIntOrNull() ?: 0,
                                    rCapacity.toIntOrNull() ?: 30,
                                    0.45,
                                    0.55,
                                    "08:00 AM - 07:00 PM",
                                    rFaculty
                                )
                                rName = ""
                                rNumber = ""
                                rFaculty = ""
                            },
                            enabled = rName.trim().isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_place_button")
                        ) {
                            Icon(Icons.Rounded.MeetingRoom, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Room & Auto-Link Path")
                        }
                    }
                }
            }
        }

        // 3. CSV Bulk Room Upload
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("3. CSV Bulk Room Upload", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Columns: roomNumber, capacity, floor, building [, type]",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = csvText,
                        onValueChange = { csvText = it },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = { onBulkImportCsv(csvText) },
                        enabled = csvText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_csv_upload_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import CSV Rooms")
                    }
                }
            }
        }

        // 4. OpenStreetMap Coordinate Import
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("4. OpenStreetMap (OSM) Building Import", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Paste OSM building coordinates: Name, Lat, Lon, Category",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = osmText,
                        onValueChange = { osmText = it },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onImportOsm(osmText) },
                        enabled = osmText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_osm_import_button")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import OSM Campus Layer")
                    }
                }
            }
        }

        // 5. Floor Plan Image Upload & Publish Toggle per Building
        if (buildings.isNotEmpty()) {
            item {
                Text("5. Floor Plans & Building Controls", style = MaterialTheme.typography.titleMedium)
            }
            items(buildings, key = { it.id }) { b ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${b.name} (${b.shortCode})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${b.floors} floors • ${b.categoryEnum.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteBuilding(b.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete building")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    floorPlanTargetBuildingId = b.id
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (b.floorPlanUri.isNullOrBlank()) "Upload Floor Plan" else "Replace Image")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Published", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = b.floorPlanPublished,
                                    onCheckedChange = { pub ->
                                        onUpdateFloorPlan(b.id, b.floorPlanUri, pub)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Room Label Verification Toggle
        if (places.isNotEmpty()) {
            item {
                Text("6. Room & Node Verification", style = MaterialTheme.typography.titleMedium)
            }
            items(places.take(15), key = { it.id }) { p ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.name} (${p.roomNumber.ifBlank { p.typeEnum.label }})", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${p.buildingName} • Floor ${p.floor}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = p.verified,
                            onCheckedChange = { v -> onTogglePlaceVerified(p.id, v) }
                        )
                    }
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
}
