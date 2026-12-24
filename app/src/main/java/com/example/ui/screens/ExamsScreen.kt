package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.engine.ExamAllocatorEngine
import com.example.data.engine.PathfindingEngine
import com.example.data.model.Exam
import com.example.data.model.ExamStatus
import com.example.data.model.Place
import com.example.data.model.PlaceType
import com.example.data.model.SeatAllocation
import com.example.data.model.UserRole

@Composable
fun ExamsScreen(
    role: UserRole,
    savedRollNumber: String,
    exams: List<Exam>,
    seatAllocations: List<SeatAllocation>,
    places: List<Place>,
    onSaveRollNumber: (String) -> Unit,
    onNavigateToPlace: (Place) -> Unit,
    onCreateExamWithAllocations: (
        subject: String,
        courseCode: String,
        examDate: String,
        session: String,
        rollCsv: String,
        selectedRooms: List<Place>,
        publishImmediately: Boolean
    ) -> Unit,
    onPublishExam: (String, Boolean) -> Unit,
    onUpdateSeatLabel: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAdminViewDefault = role == UserRole.ADMIN || role == UserRole.FACULTY
    var showAdminAllocator by remember(role) { mutableStateOf(isAdminViewDefault) }
    var rollInput by remember(savedRollNumber) { mutableStateOf(savedRollNumber) }
    var editingSeat by remember { mutableStateOf<SeatAllocation?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !showAdminAllocator,
                onClick = { showAdminAllocator = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("exams_student_tab")
            ) {
                Text("Student Lookup")
            }
            SegmentedButton(
                selected = showAdminAllocator,
                onClick = { showAdminAllocator = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("exams_admin_tab")
            ) {
                Text("Admin Allocator")
            }
        }

        if (!showAdminAllocator) {
            StudentExamLookupView(
                rollInput = rollInput,
                onRollInputChange = { rollInput = it },
                onSaveRoll = { onSaveRollNumber(rollInput) },
                exams = exams,
                seatAllocations = seatAllocations,
                places = places,
                onNavigateToPlace = onNavigateToPlace
            )
        } else {
            AdminExamAllocatorView(
                exams = exams,
                seatAllocations = seatAllocations,
                places = places,
                onCreateExamWithAllocations = onCreateExamWithAllocations,
                onPublishExam = onPublishExam,
                onEditSeat = { editingSeat = it }
            )
        }
    }

    if (editingSeat != null) {
        var newLabel by remember(editingSeat) { mutableStateOf(editingSeat!!.seatLabel) }
        AlertDialog(
            onDismissRequest = { editingSeat = null },
            title = { Text("Edit Seat Assignment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Roll ${editingSeat!!.rollNumber} • ${editingSeat!!.buildingName} Room ${editingSeat!!.roomNumber}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Seat Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSeatLabel(editingSeat!!.id, newLabel)
                        editingSeat = null
                    },
                    enabled = newLabel.isNotBlank()
                ) {
                    Text("Save Seat")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSeat = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StudentExamLookupView(
    rollInput: String,
    onRollInputChange: (String) -> Unit,
    onSaveRoll: () -> Unit,
    exams: List<Exam>,
    seatAllocations: List<SeatAllocation>,
    places: List<Place>,
    onNavigateToPlace: (Place) -> Unit
) {
    val cleanRoll = rollInput.trim()
    val publishedExamsMap = remember(exams) {
        exams.filter { it.statusEnum == ExamStatus.PUBLISHED }.associateBy { it.id }
    }
    val matchingSeats = remember(seatAllocations, publishedExamsMap, cleanRoll) {
        if (cleanRoll.isBlank()) emptyList()
        else seatAllocations.filter {
            it.published &&
                it.rollNumber.equals(cleanRoll, ignoreCase = true) &&
                publishedExamsMap.containsKey(it.examId)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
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
                    Text("Find Your Exam Seat", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = rollInput,
                            onValueChange = onRollInputChange,
                            label = { Text("Student Roll Number") },
                            placeholder = { Text("e.g. 230101") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_roll_input")
                        )
                        Button(
                            onClick = onSaveRoll,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("save_roll_button")
                        ) {
                            Text("Lookup")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("230101", "230102", "230104", "230106").forEach { sample ->
                            AssistChip(
                                onClick = {
                                    onRollInputChange(sample)
                                },
                                label = { Text(sample) }
                            )
                        }
                    }
                }
            }
        }

        if (matchingSeats.isEmpty()) {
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
                        Icon(
                            imageVector = Icons.Rounded.EventSeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("No published exam seats found for '$cleanRoll'", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Try demo roll 230101 or ask your College Admin to publish exam seating.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(matchingSeats, key = { it.id }) { seat ->
                val exam = publishedExamsMap[seat.examId]
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "SEAT ${seat.seatLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = exam?.examDate ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${exam?.courseCode ?: "EXAM"}: ${exam?.subject ?: ""}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!exam?.session.isNullOrBlank()) {
                            Text(
                                text = exam!!.session,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${seat.buildingName} / ${PathfindingEngine.formatFloor(seat.floor)} / Room ${seat.roomNumber} / Seat ${seat.seatLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        val targetPlace = places.firstOrNull { it.id == seat.roomId }
                        if (targetPlace != null) {
                            FilledTonalButton(
                                onClick = { onNavigateToPlace(targetPlace) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exam_navigate_${seat.id}")
                            ) {
                                Icon(Icons.Rounded.Directions, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Navigate to Room ${seat.roomNumber}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminExamAllocatorView(
    exams: List<Exam>,
    seatAllocations: List<SeatAllocation>,
    places: List<Place>,
    onCreateExamWithAllocations: (
        subject: String,
        courseCode: String,
        examDate: String,
        session: String,
        rollCsv: String,
        selectedRooms: List<Place>,
        publishImmediately: Boolean
    ) -> Unit,
    onPublishExam: (String, Boolean) -> Unit,
    onEditSeat: (SeatAllocation) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var courseCode by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf("2027-01-05") }
    var session by remember { mutableStateOf("Morning (09:30 AM - 12:30 PM)") }
    var rollCsv by remember {
        mutableStateOf("230101,Aarav Sharma\n230102,Priya Nair\n230103,Rohan Verma\n230104,Sneha Iyer\n230105,Kabir Mehta")
    }
    var publishImmediately by remember { mutableStateOf(true) }
    val selectedRoomIds = remember { mutableStateListOf<String>() }

    val allocatableRooms = remember(places) {
        places.filter {
            it.capacity > 0 && (
                it.typeEnum == PlaceType.CLASSROOM ||
                    it.typeEnum == PlaceType.EXAM_HALL ||
                    it.typeEnum == PlaceType.LAB
                )
        }
    }
    val selectedRooms = allocatableRooms.filter { it.id in selectedRoomIds }
    val parsedRolls = remember(rollCsv) { ExamAllocatorEngine.parseRollNumbers(rollCsv) }
    val totalCapacity = selectedRooms.sumOf { it.capacity }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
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
                    Text("Create Exam & Auto-Allocate Seats", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courseCode,
                            onValueChange = { courseCode = it },
                            label = { Text("Code") },
                            placeholder = { Text("CS302") },
                            singleLine = true,
                            modifier = Modifier.weight(0.38f)
                        )
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Subject Name") },
                            placeholder = { Text("Operating Systems") },
                            singleLine = true,
                            modifier = Modifier.weight(0.62f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = examDate,
                            onValueChange = { examDate = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                        OutlinedTextField(
                            value = session,
                            onValueChange = { session = it },
                            label = { Text("Session") },
                            singleLine = true,
                            modifier = Modifier.weight(0.55f)
                        )
                    }

                    OutlinedTextField(
                        value = rollCsv,
                        onValueChange = { rollCsv = it },
                        label = { Text("Roll Numbers CSV (${parsedRolls.size} students)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Select Rooms (Selected Capacity: $totalCapacity / ${parsedRolls.size} students)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (allocatableRooms.isEmpty()) {
                        Text(
                            "No rooms with seating capacity found. Add rooms in Admin first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        allocatableRooms.forEach { room ->
                            val checked = room.id in selectedRoomIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) selectedRoomIds.add(room.id)
                                        else selectedRoomIds.remove(room.id)
                                    }
                                )
                                Text(
                                    text = "${room.buildingName} • Room ${room.roomNumber.ifBlank { room.name }} (${PathfindingEngine.formatFloor(room.floor)}) — Cap ${room.capacity}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Publish immediately", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = publishImmediately,
                            onCheckedChange = { publishImmediately = it }
                        )
                    }

                    Button(
                        onClick = {
                            onCreateExamWithAllocations(
                                subject,
                                courseCode,
                                examDate,
                                session,
                                rollCsv,
                                selectedRooms,
                                publishImmediately
                            )
                            subject = ""
                            courseCode = ""
                        },
                        enabled = subject.isNotBlank() && courseCode.isNotBlank() && parsedRolls.isNotEmpty() && selectedRooms.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_seat_allocator_button")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run Capacity Seat Allocation")
                    }
                }
            }
        }

        item {
            Text("Exam Schedules & Allocations (${exams.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(exams, key = { it.id }) { exam ->
            val examSeats = seatAllocations.filter { it.examId == exam.id }
            val isPublished = exam.statusEnum == ExamStatus.PUBLISHED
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
                            Text("${exam.courseCode}: ${exam.subject}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${exam.examDate} • ${exam.session} • ${examSeats.size} seats",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { onPublishExam(exam.id, !isPublished) }) {
                            Icon(
                                imageVector = if (isPublished) Icons.Rounded.CheckCircle else Icons.Rounded.Publish,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isPublished) "Published" else "Publish")
                        }
                    }

                    examSeats.take(8).forEach { seat ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${seat.rollNumber} • ${seat.buildingName} / Rm ${seat.roomNumber} / ${seat.seatLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onEditSeat(seat) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit seat label",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
