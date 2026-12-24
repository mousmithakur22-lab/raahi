package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.CampusAssistantService
import com.example.data.ai.GroundedSource
import com.example.data.engine.ExamAllocatorEngine
import com.example.data.engine.NavigationRoute
import com.example.data.engine.PathfindingEngine
import com.example.data.model.Building
import com.example.data.model.BuildingCategory
import com.example.data.model.College
import com.example.data.model.Exam
import com.example.data.model.NavEdge
import com.example.data.model.Place
import com.example.data.model.PlaceType
import com.example.data.model.SeatAllocation
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.RaahiRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DataLoadState<out T> {
    data object Loading : DataLoadState<Nothing>
    data class Success<T>(val data: T) : DataLoadState<T>
    data class Error(val message: String) : DataLoadState<Nothing>
}

data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val sources: List<GroundedSource> = emptyList(),
    val isError: Boolean = false
)

enum class AppTab {
    EXPLORE,
    MAPS,
    EXAMS,
    ADMIN,
    ASSISTANT
}

enum class MapMode {
    MAP_2D,
    VIEW_3D,
    INDOOR
}

@OptIn(ExperimentalCoroutinesApi::class)
class RaahiViewModel(
    private val repository: RaahiRepository,
    private val assistantService: CampusAssistantService,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String
) : ViewModel() {

    private fun <T> unwrapFirestoreErrors(
        flow: kotlinx.coroutines.flow.Flow<T>,
        fallbackMessage: String
    ): kotlinx.coroutines.flow.Flow<DataLoadState<T>> =
        flow.map<T, DataLoadState<T>> { DataLoadState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(DataLoadState.Error(root.message ?: fallbackMessage))
            }

    val userProfileState: StateFlow<DataLoadState<UserProfile?>> =
        unwrapFirestoreErrors(
            repository.observeUserProfile(currentUserId),
            "Failed to load profile"
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataLoadState.Loading)

    val collegesState: StateFlow<DataLoadState<List<College>>> =
        unwrapFirestoreErrors(
            repository.observeColleges(currentUserId),
            "Failed to load colleges"
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataLoadState.Loading)

    val activeCollege: StateFlow<College?> =
        combine(userProfileState, collegesState) { profileRes, collegesRes ->
            val colleges = (collegesRes as? DataLoadState.Success)?.data.orEmpty()
            val selectedId = (profileRes as? DataLoadState.Success)?.data?.activeCollegeId.orEmpty()
            colleges.firstOrNull { it.id == selectedId } ?: colleges.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val buildings: StateFlow<List<Building>> =
        activeCollege.flatMapLatest { college ->
            if (college == null) flowOf(emptyList())
            else repository.observeBuildings(college.id, currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val places: StateFlow<List<Place>> =
        activeCollege.flatMapLatest { college ->
            if (college == null) flowOf(emptyList())
            else repository.observePlaces(college.id, currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val navEdges: StateFlow<List<NavEdge>> =
        activeCollege.flatMapLatest { college ->
            if (college == null) flowOf(emptyList())
            else repository.observeNavEdges(college.id, currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val exams: StateFlow<List<Exam>> =
        activeCollege.flatMapLatest { college ->
            if (college == null) flowOf(emptyList())
            else repository.observeExams(college.id, currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val seatAllocations: StateFlow<List<SeatAllocation>> =
        activeCollege.flatMapLatest { college ->
            if (college == null) flowOf(emptyList())
            else repository.observeSeatAllocations(college.id, currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.EXPLORE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _mapMode = MutableStateFlow(MapMode.MAP_2D)
    val mapMode: StateFlow<MapMode> = _mapMode.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedPlaceType = MutableStateFlow<PlaceType?>(null)
    val selectedPlaceType: StateFlow<PlaceType?> = _selectedPlaceType.asStateFlow()

    private val _startPlaceId = MutableStateFlow<String?>(null)
    val startPlaceId: StateFlow<String?> = _startPlaceId.asStateFlow()

    private val _destinationPlaceId = MutableStateFlow<String?>(null)
    val destinationPlaceId: StateFlow<String?> = _destinationPlaceId.asStateFlow()

    private val _accessibleOnly = MutableStateFlow(false)
    val accessibleOnly: StateFlow<Boolean> = _accessibleOnly.asStateFlow()

    private val _selectedBuildingId = MutableStateFlow<String?>(null)
    val selectedBuildingId: StateFlow<String?> = _selectedBuildingId.asStateFlow()

    private val _selectedFloor = MutableStateFlow(0)
    val selectedFloor: StateFlow<Int> = _selectedFloor.asStateFlow()

    private val _activeRoute = MutableStateFlow<NavigationRoute?>(null)
    val activeRoute: StateFlow<NavigationRoute?> = _activeRoute.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                id = "welcome",
                fromUser = false,
                text = "Hi! I'm Raahi AI. Ask me about verified rooms, building hours, labs, facilities, or exam seating in your active college.",
                sources = emptyList()
            )
        )
    )
    val aiMessages: StateFlow<List<ChatMessage>> = _aiMessages.asStateFlow()

    private val _aiStreamingText = MutableStateFlow<String?>(null)
    val aiStreamingText: StateFlow<String?> = _aiStreamingText.asStateFlow()

    init {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.ensureUserAndDemoCollege(userDisplayName, userEmail)
            if (result.isFailure) {
                _bannerMessage.value = result.exceptionOrNull()?.message ?: "Failed to initialize demo campus."
            }
            _isBusy.value = false
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setMapMode(mode: MapMode) {
        _mapMode.value = mode
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setPlaceTypeFilter(type: PlaceType?) {
        _selectedPlaceType.value = if (_selectedPlaceType.value == type) null else type
    }

    fun selectBuilding(buildingId: String?) {
        _selectedBuildingId.value = buildingId
    }

    fun selectFloor(floor: Int) {
        _selectedFloor.value = floor
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun setStartPlace(placeId: String?) {
        _startPlaceId.value = placeId
        recomputeRoute()
    }

    fun setDestinationPlace(placeId: String?) {
        _destinationPlaceId.value = placeId
        val place = places.value.firstOrNull { it.id == placeId }
        if (place != null) {
            _selectedBuildingId.value = place.buildingId
            _selectedFloor.value = place.floor
        }
        recomputeRoute()
    }

    fun toggleAccessibleOnly(enabled: Boolean) {
        _accessibleOnly.value = enabled
        recomputeRoute()
    }

    fun navigateToPlace(place: Place, preferredMapMode: MapMode = MapMode.MAP_2D) {
        val currentPlaces = places.value
        val start = _startPlaceId.value
            ?: currentPlaces.firstOrNull { it.typeEnum == PlaceType.GATE }?.id
            ?: currentPlaces.firstOrNull { it.id != place.id }?.id
        _startPlaceId.value = start
        _destinationPlaceId.value = place.id
        _selectedBuildingId.value = place.buildingId
        _selectedFloor.value = place.floor
        _mapMode.value = preferredMapMode
        _selectedTab.value = AppTab.MAPS
        recomputeRoute()
    }

    fun applyQrDeepLink(rawQr: String) {
        val currentPlaces = places.value
        val resolved = PathfindingEngine.resolveQrStartPlace(currentPlaces, rawQr)
        if (resolved == null) {
            _bannerMessage.value = "QR node not found in this college's verified records."
            return
        }
        _startPlaceId.value = resolved.id
        _selectedBuildingId.value = resolved.buildingId
        _selectedFloor.value = resolved.floor
        _mapMode.value = MapMode.INDOOR
        _selectedTab.value = AppTab.MAPS
        _bannerMessage.value = "Indoor start set via QR: ${resolved.name} (${PathfindingEngine.formatFloor(resolved.floor)})"
        recomputeRoute()
    }

    private fun recomputeRoute() {
        val startId = _startPlaceId.value ?: return
        val endId = _destinationPlaceId.value ?: return
        val route = PathfindingEngine.findRoute(
            places = places.value,
            edges = navEdges.value,
            startPlaceId = startId,
            endPlaceId = endId,
            accessibleOnly = _accessibleOnly.value
        )
        _activeRoute.value = route
    }

    fun switchCollege(collegeId: String) {
        viewModelScope.launch {
            _startPlaceId.value = null
            _destinationPlaceId.value = null
            _activeRoute.value = null
            _selectedBuildingId.value = null
            _selectedFloor.value = 0
            val res = repository.updateUserWorkspace(activeCollegeId = collegeId)
            if (res.isFailure) {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "Could not switch college."
            }
        }
    }

    fun switchRole(role: UserRole) {
        viewModelScope.launch {
            val res = repository.updateUserWorkspace(role = role)
            if (res.isFailure) {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "Could not switch role."
            } else if (role == UserRole.ADMIN && _selectedTab.value == AppTab.EXAMS) {
                // Keep tab
            }
        }
    }

    fun updateRollNumber(roll: String) {
        viewModelScope.launch {
            val res = repository.updateUserWorkspace(rollNumber = roll)
            if (res.isFailure) {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "Failed to save roll number."
            } else {
                _bannerMessage.value = "Student Roll Number updated to ${roll.trim()}"
            }
        }
    }

    fun createNewCollege(name: String, code: String, city: String, tagline: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createNewCollege(name, code, city, tagline)
            _isBusy.value = false
            res.onSuccess {
                _startPlaceId.value = null
                _destinationPlaceId.value = null
                _activeRoute.value = null
                _selectedBuildingId.value = null
                _selectedTab.value = AppTab.ADMIN
                _bannerMessage.value = "Created '$name'. Start adding buildings, rooms, or import OSM/CSV data!"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to create college."
            }
        }
    }

    fun addBuilding(
        name: String,
        shortCode: String,
        category: BuildingCategory,
        floors: Int,
        openHours: String,
        description: String
    ) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val idx = buildings.value.size
            val x = (200.0 + (idx % 3) * 240.0).coerceIn(100.0, 900.0)
            val y = (260.0 + (idx / 3) * 220.0).coerceIn(120.0, 860.0)
            val res = repository.addBuilding(collegeId, name, shortCode, category, floors, x, y, openHours, description)
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Added building $name"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to add building"
            }
        }
    }

    fun addPlace(
        building: Building,
        name: String,
        roomNumber: String,
        type: PlaceType,
        floor: Int,
        capacity: Int,
        floorPlanX: Double,
        floorPlanY: Double,
        openHours: String,
        facultyName: String
    ) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val existingInBuilding = places.value.filter { it.buildingId == building.id }
            val res = repository.addPlace(
                collegeId = collegeId,
                building = building,
                name = name,
                roomNumber = roomNumber,
                type = type,
                floor = floor,
                capacity = capacity,
                floorPlanX = floorPlanX,
                floorPlanY = floorPlanY,
                openHours = openHours,
                facultyName = facultyName,
                existingPlacesInBuilding = existingInBuilding
            )
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Added $name to ${building.name}"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to add room/facility"
            }
        }
    }

    fun bulkImportRoomsCsv(csvText: String) {
        val collegeId = activeCollege.value?.id ?: return
        val parsed = ExamAllocatorEngine.parseRoomsCsv(csvText)
        if (parsed.isEmpty()) {
            _bannerMessage.value = "No valid rows found. Format: roomNumber,capacity,floor,building"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.bulkImportRooms(collegeId, parsed, buildings.value)
            _isBusy.value = false
            res.onSuccess { count ->
                _bannerMessage.value = "Imported $count rooms via CSV bulk upload!"
            }.onFailure {
                _bannerMessage.value = it.message ?: "CSV import failed."
            }
        }
    }

    fun importOsmFootprint(osmText: String) {
        val collegeId = activeCollege.value?.id ?: return
        val parsed = ExamAllocatorEngine.parseOsmImport(osmText, buildings.value)
        if (parsed.isEmpty()) {
            _bannerMessage.value = "No valid OSM rows found. Format: Name,Lat,Lon,Category"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.importOsmBuildings(collegeId, parsed)
            _isBusy.value = false
            res.onSuccess { count ->
                _bannerMessage.value = "Imported $count buildings from OpenStreetMap coordinates!"
            }.onFailure {
                _bannerMessage.value = it.message ?: "OSM import failed."
            }
        }
    }

    fun updateBuildingFloorPlan(buildingId: String, uri: String?, published: Boolean) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            val res = repository.updateBuildingFloorPlan(collegeId, buildingId, uri, published)
            res.onSuccess {
                _bannerMessage.value = if (published) "Floor plan verified & published!" else "Floor plan saved as draft."
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to update floor plan."
            }
        }
    }

    fun togglePlaceVerified(placeId: String, verified: Boolean) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            repository.togglePlaceVerified(collegeId, placeId, verified)
        }
    }

    fun deleteBuilding(buildingId: String) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            val res = repository.deleteBuilding(collegeId, buildingId)
            res.onFailure { _bannerMessage.value = it.message ?: "Delete failed." }
        }
    }

    fun createExamWithAutoAllocation(
        subject: String,
        courseCode: String,
        examDate: String,
        session: String,
        rollCsv: String,
        selectedRooms: List<Place>,
        publishImmediately: Boolean
    ) {
        val collegeId = activeCollege.value?.id ?: return
        val students = ExamAllocatorEngine.parseRollNumbers(rollCsv)
        if (subject.isBlank() || courseCode.isBlank()) {
            _bannerMessage.value = "Subject and Course Code are required."
            return
        }
        if (students.isEmpty()) {
            _bannerMessage.value = "Enter at least one student roll number."
            return
        }
        if (selectedRooms.isEmpty()) {
            _bannerMessage.value = "Select at least one room for seat allocation."
            return
        }
        val (assignments, unallocated) = ExamAllocatorEngine.allocateSeats(students, selectedRooms)
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createExamWithAllocations(
                collegeId = collegeId,
                subject = subject,
                courseCode = courseCode,
                examDate = examDate,
                session = session,
                publishImmediately = publishImmediately,
                assignments = assignments
            )
            _isBusy.value = false
            res.onSuccess {
                val warn = if (unallocated.isNotEmpty()) " (${unallocated.size} unallocated — capacity full)" else ""
                _bannerMessage.value = "Allocated ${assignments.size} seats for $courseCode$warn"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to create exam."
            }
        }
    }

    fun publishExam(examId: String, publish: Boolean) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            val res = repository.publishExamAndSeats(collegeId, examId, seatAllocations.value, publish)
            res.onSuccess {
                _bannerMessage.value = if (publish) "Exam & seat allocations published!" else "Exam reverted to draft."
            }.onFailure {
                _bannerMessage.value = it.message ?: "Publish toggle failed."
            }
        }
    }

    fun updateSeatLabel(allocationId: String, newSeatLabel: String) {
        val collegeId = activeCollege.value?.id ?: return
        viewModelScope.launch {
            val res = repository.updateSeatLabel(collegeId, allocationId, newSeatLabel)
            res.onSuccess {
                _bannerMessage.value = "Updated seat to $newSeatLabel"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to update seat."
            }
        }
    }

    fun askAssistant(question: String) {
        val clean = question.trim()
        if (clean.isEmpty() || _aiStreamingText.value != null) return
        val userMsg = ChatMessage(id = "u_${System.currentTimeMillis()}", fromUser = true, text = clean)
        _aiMessages.update { it + userMsg }
        _aiStreamingText.value = ""

        val roll = (userProfileState.value as? DataLoadState.Success)?.data?.rollNumber.orEmpty()
        viewModelScope.launch {
            try {
                var finalText = ""
                var finalSources = emptyList<GroundedSource>()
                assistantService.askGroundedStream(
                    question = clean,
                    college = activeCollege.value,
                    buildings = buildings.value,
                    places = places.value,
                    exams = exams.value,
                    seats = seatAllocations.value,
                    activeRollNumber = roll
                ).collect { chunk ->
                    finalText = chunk.text
                    finalSources = chunk.sources
                    _aiStreamingText.value = finalText
                }
                _aiStreamingText.value = null
                _aiMessages.update {
                    it + ChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        fromUser = false,
                        text = finalText.ifBlank { "This information is not in verified campus records." },
                        sources = finalSources
                    )
                }
            } catch (e: CancellationException) {
                _aiStreamingText.value = null
                throw e
            } catch (e: Exception) {
                _aiStreamingText.value = null
                _aiMessages.update {
                    it + ChatMessage(
                        id = "err_${System.currentTimeMillis()}",
                        fromUser = false,
                        text = e.localizedMessage ?: "Assistant request failed. Please verify connection and App Check.",
                        isError = true
                    )
                }
            }
        }
    }
}
