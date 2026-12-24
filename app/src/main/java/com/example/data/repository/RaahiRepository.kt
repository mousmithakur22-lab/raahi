package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.engine.GeneratedSeatAssignment
import com.example.data.engine.ParsedOsmBuilding
import com.example.data.engine.ParsedRoomRow
import com.example.data.model.Building
import com.example.data.model.BuildingCategory
import com.example.data.model.College
import com.example.data.model.Exam
import com.example.data.model.ExamStatus
import com.example.data.model.NavEdge
import com.example.data.model.Place
import com.example.data.model.PlaceType
import com.example.data.model.SeatAllocation
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RaahiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> wrapSnapshotErrors(
        upstream: Flow<T>,
        uid: String,
        path: String
    ): Flow<T> = upstream.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            wrapSnapshotErrors(
                db.collection("users").document(userId)
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else null
                    },
                userId,
                path
            )
        )
    }

    fun observeColleges(userId: String): Flow<List<College>> = flow {
        val path = "colleges"
        emitAll(
            wrapSnapshotErrors(
                db.collection("colleges")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(College::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.demo }
                    },
                userId,
                path
            )
        )
    }

    fun observeBuildings(collegeId: String, userId: String): Flow<List<Building>> = flow {
        val path = "colleges/$collegeId/buildings"
        emitAll(
            wrapSnapshotErrors(
                db.collection("colleges").document(collegeId).collection("buildings")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Building::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.name }
                    },
                userId,
                path
            )
        )
    }

    fun observePlaces(collegeId: String, userId: String): Flow<List<Place>> = flow {
        val path = "colleges/$collegeId/places"
        emitAll(
            wrapSnapshotErrors(
                db.collection("colleges").document(collegeId).collection("places")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Place::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedWith(compareBy({ it.buildingName }, { it.floor }, { it.name }))
                    },
                userId,
                path
            )
        )
    }

    fun observeNavEdges(collegeId: String, userId: String): Flow<List<NavEdge>> = flow {
        val path = "colleges/$collegeId/navEdges"
        emitAll(
            wrapSnapshotErrors(
                db.collection("colleges").document(collegeId).collection("navEdges")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(NavEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                userId,
                path
            )
        )
    }

    fun observeExams(collegeId: String, userId: String): Flow<List<Exam>> = flow {
        val path = "colleges/$collegeId/exams"
        emitAll(
            wrapSnapshotErrors(
                db.collection("colleges").document(collegeId).collection("exams")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Exam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.examDate }
                    },
                userId,
                path
            )
        )
    }

    fun observeSeatAllocations(collegeId: String, userId: String): Flow<List<SeatAllocation>> = flow {
        val path = "colleges/$collegeId/seatAllocations"
        emitAll(
            wrapSnapshotErrors(
                db.collection("colleges").document(collegeId).collection("seatAllocations")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(SeatAllocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedWith(compareBy({ it.rollNumber }, { it.roomNumber }))
                    },
                userId,
                path
            )
        )
    }

    suspend fun ensureUserAndDemoCollege(
        displayName: String,
        email: String
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val safeName = displayName.trim().ifBlank { "Campus Explorer" }.take(80)
        val safeEmail = email.trim().take(120)
        val demoCollegeId = "demo_${uid.take(40)}"

        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()

            val collegeRef = db.collection("colleges").document(demoCollegeId)
            val collegeSnap = collegeRef.get().await()

            if (!collegeSnap.exists()) {
                val collegePayload = mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "name" to DemoSeedData.DEMO_COLLEGE_NAME,
                    "code" to DemoSeedData.DEMO_COLLEGE_CODE,
                    "city" to DemoSeedData.DEMO_COLLEGE_CITY,
                    "tagline" to DemoSeedData.DEMO_COLLEGE_TAGLINE,
                    "demo" to true,
                    "publishedFloorPlans" to true,
                    "osmImported" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                collegeRef.set(collegePayload).await()

                val batch = db.batch()
                DemoSeedData.buildings.forEach { b ->
                    val bRef = collegeRef.collection("buildings").document(b.id)
                    batch.set(
                        bRef,
                        mapOf(
                            "collegeId" to demoCollegeId,
                            "ownerId" to uid,
                            "memberUids" to listOf(uid),
                            "name" to b.name,
                            "shortCode" to b.shortCode,
                            "category" to b.category.name,
                            "description" to b.description,
                            "floors" to b.floors,
                            "mapX" to b.mapX,
                            "mapY" to b.mapY,
                            "osmLat" to b.osmLat,
                            "osmLon" to b.osmLon,
                            "heightMeters" to b.heightMeters,
                            "colorHex" to b.colorHex,
                            "floorPlanPublished" to b.floorPlanPublished,
                            "openHours" to b.openHours,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                DemoSeedData.places.forEach { p ->
                    val pRef = collegeRef.collection("places").document(p.id)
                    val map = mutableMapOf<String, Any>(
                        "collegeId" to demoCollegeId,
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "buildingId" to p.buildingId,
                        "buildingName" to p.buildingName,
                        "name" to p.name,
                        "roomNumber" to p.roomNumber,
                        "type" to p.type.name,
                        "floor" to p.floor,
                        "capacity" to p.capacity,
                        "mapX" to p.mapX,
                        "mapY" to p.mapY,
                        "floorPlanX" to p.floorPlanX,
                        "floorPlanY" to p.floorPlanY,
                        "openHours" to p.openHours,
                        "verified" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (p.facultyName.isNotBlank()) {
                        map["facultyName"] = p.facultyName
                    }
                    batch.set(pRef, map)
                }

                DemoSeedData.edges.forEach { e ->
                    val eRef = collegeRef.collection("navEdges").document(e.id)
                    batch.set(
                        eRef,
                        mapOf(
                            "collegeId" to demoCollegeId,
                            "ownerId" to uid,
                            "memberUids" to listOf(uid),
                            "fromPlaceId" to e.fromPlaceId,
                            "toPlaceId" to e.toPlaceId,
                            "distanceMeters" to e.distanceMeters,
                            "accessible" to e.accessible,
                            "indoor" to e.indoor,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                DemoSeedData.exams.forEach { ex ->
                    val exRef = collegeRef.collection("exams").document(ex.id)
                    batch.set(
                        exRef,
                        mapOf(
                            "collegeId" to demoCollegeId,
                            "ownerId" to uid,
                            "memberUids" to listOf(uid),
                            "subject" to ex.subject,
                            "courseCode" to ex.courseCode,
                            "examDate" to ex.examDate,
                            "session" to ex.session,
                            "status" to ex.status.name,
                            "totalStudents" to ex.totalStudents,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                DemoSeedData.seatAllocations.forEach { s ->
                    val sRef = collegeRef.collection("seatAllocations").document(s.id)
                    batch.set(
                        sRef,
                        mapOf(
                            "collegeId" to demoCollegeId,
                            "ownerId" to uid,
                            "memberUids" to listOf(uid),
                            "examId" to s.examId,
                            "rollNumber" to s.rollNumber,
                            "studentName" to s.studentName,
                            "buildingId" to s.buildingId,
                            "buildingName" to s.buildingName,
                            "floor" to s.floor,
                            "roomId" to s.roomId,
                            "roomNumber" to s.roomNumber,
                            "seatLabel" to s.seatLabel,
                            "published" to s.published,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            if (!userSnap.exists()) {
                val userPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "activeCollegeId" to demoCollegeId,
                    "activeRole" to UserRole.STUDENT.name,
                    "rollNumber" to "230101",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(userPayload).await()
            }

            Result.success(demoCollegeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "colleges/$demoCollegeId")
            Result.failure(e)
        }
    }

    suspend fun updateUserWorkspace(
        activeCollegeId: String? = null,
        role: UserRole? = null,
        rollNumber: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (activeCollegeId != null && activeCollegeId.isNotBlank()) {
                updates["activeCollegeId"] = activeCollegeId.take(128)
            }
            if (role != null) {
                updates["activeRole"] = role.name
            }
            if (rollNumber != null) {
                updates["rollNumber"] = rollNumber.trim().take(40)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createNewCollege(
        name: String,
        code: String,
        city: String,
        tagline: String
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = name.trim()
        val cleanCode = code.trim().uppercase()
        if (cleanName.length < 2 || cleanCode.length < 2) {
            return Result.failure(IllegalArgumentException("College name and code must be at least 2 characters."))
        }
        val docRef = db.collection("colleges").document()
        return try {
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "name" to cleanName.take(120),
                "code" to cleanCode.take(32),
                "city" to city.trim().take(80),
                "tagline" to tagline.trim().ifBlank { "New Smart Campus Workspace" }.take(160),
                "demo" to false,
                "publishedFloorPlans" to false,
                "osmImported" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "activeCollegeId" to docRef.id,
                    "activeRole" to UserRole.ADMIN.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addBuilding(
        collegeId: String,
        name: String,
        shortCode: String,
        category: BuildingCategory,
        floors: Int,
        mapX: Double = 460.0,
        mapY: Double = 480.0,
        openHours: String = "08:00 AM - 08:00 PM",
        description: String = ""
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = name.trim()
        val cleanCode = shortCode.trim().uppercase()
        if (cleanName.length < 2 || cleanCode.isEmpty()) {
            return Result.failure(IllegalArgumentException("Building name and short code are required."))
        }
        val docRef = db.collection("colleges").document(collegeId).collection("buildings").document()
        val colorHex = when (category) {
            BuildingCategory.ACADEMIC -> "#0C3A47"
            BuildingCategory.LAB -> "#195768"
            BuildingCategory.LIBRARY -> "#2F855A"
            BuildingCategory.GATE -> "#E86A33"
            BuildingCategory.FACILITY -> "#D97706"
            BuildingCategory.ADMIN -> "#4C51BF"
            BuildingCategory.PARKING -> "#53646B"
        }
        return try {
            val payload = mapOf(
                "collegeId" to collegeId,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "name" to cleanName.take(100),
                "shortCode" to cleanCode.take(16),
                "category" to category.name,
                "description" to description.trim().take(300),
                "floors" to floors.coerceIn(1, 20),
                "mapX" to mapX.coerceIn(40.0, 960.0),
                "mapY" to mapY.coerceIn(40.0, 960.0),
                "osmLat" to 28.5450,
                "osmLon" to 77.1926,
                "heightMeters" to (6.0 + floors * 5.0).coerceIn(6.0, 90.0),
                "colorHex" to colorHex,
                "floorPlanPublished" to false,
                "openHours" to openHours.trim().ifBlank { "08:00 AM - 08:00 PM" }.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun importOsmBuildings(
        collegeId: String,
        parsed: List<ParsedOsmBuilding>
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (parsed.isEmpty()) return Result.failure(IllegalArgumentException("No valid OSM building rows found."))
        return try {
            val batch = db.batch()
            val colRef = db.collection("colleges").document(collegeId)
            parsed.forEach { b ->
                val ref = colRef.collection("buildings").document()
                batch.set(
                    ref,
                    mapOf(
                        "collegeId" to collegeId,
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "name" to b.name.take(100),
                        "shortCode" to b.shortCode.take(16),
                        "category" to b.category.name,
                        "description" to "Imported from OpenStreetMap coordinates (${b.lat}, ${b.lon})",
                        "floors" to 2,
                        "mapX" to b.mapX,
                        "mapY" to b.mapY,
                        "osmLat" to b.lat,
                        "osmLon" to b.lon,
                        "heightMeters" to 16.0,
                        "colorHex" to "#195768",
                        "floorPlanPublished" to false,
                        "openHours" to "08:00 AM - 08:00 PM",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                colRef,
                mapOf(
                    "osmImported" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(parsed.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "colleges/$collegeId/buildings")
            Result.failure(e)
        }
    }

    suspend fun updateBuildingFloorPlan(
        collegeId: String,
        buildingId: String,
        floorPlanUri: String?,
        published: Boolean
    ): Result<Unit> {
        val path = "colleges/$collegeId/buildings/$buildingId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "floorPlanPublished" to published,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!floorPlanUri.isNullOrBlank()) {
                updates["floorPlanUri"] = floorPlanUri.take(500)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPlace(
        collegeId: String,
        building: Building,
        name: String,
        roomNumber: String,
        type: PlaceType,
        floor: Int,
        capacity: Int,
        floorPlanX: Double = 0.5,
        floorPlanY: Double = 0.5,
        openHours: String = "08:00 AM - 06:00 PM",
        facultyName: String = "",
        existingPlacesInBuilding: List<Place> = emptyList()
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Place or room name cannot be empty."))
        }
        val colRef = db.collection("colleges").document(collegeId)
        val docRef = colRef.collection("places").document()
        return try {
            val offsetX = ((floorPlanX - 0.5) * 45.0)
            val offsetY = ((floorPlanY - 0.5) * 45.0)
            val payload = mutableMapOf<String, Any>(
                "collegeId" to collegeId,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "buildingId" to building.id,
                "buildingName" to building.name.take(100),
                "name" to cleanName.take(100),
                "roomNumber" to roomNumber.trim().take(32),
                "type" to type.name,
                "floor" to floor.coerceIn(-2, 20),
                "capacity" to capacity.coerceIn(0, 2000),
                "mapX" to (building.mapX + offsetX).coerceIn(20.0, 980.0),
                "mapY" to (building.mapY + offsetY).coerceIn(20.0, 980.0),
                "floorPlanX" to floorPlanX.coerceIn(0.05, 0.95),
                "floorPlanY" to floorPlanY.coerceIn(0.05, 0.95),
                "openHours" to openHours.trim().ifBlank { "08:00 AM - 06:00 PM" }.take(80),
                "verified" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (facultyName.isNotBlank()) {
                payload["facultyName"] = facultyName.trim().take(100)
            }

            val batch = db.batch()
            batch.set(docRef, payload)

            // Auto-connect to nearest existing place in same building so pathfinding works immediately
            val anchor = existingPlacesInBuilding.firstOrNull { it.floor == floor }
                ?: existingPlacesInBuilding.firstOrNull()
            if (anchor != null) {
                val edgeRef = colRef.collection("navEdges").document()
                batch.set(
                    edgeRef,
                    mapOf(
                        "collegeId" to collegeId,
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "fromPlaceId" to anchor.id,
                        "toPlaceId" to docRef.id,
                        "distanceMeters" to 18.0,
                        "accessible" to (type != PlaceType.STAIRS),
                        "indoor" to (floor > 0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePlaceVerified(
        collegeId: String,
        placeId: String,
        verified: Boolean
    ): Result<Unit> {
        val path = "colleges/$collegeId/places/$placeId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun bulkImportRooms(
        collegeId: String,
        rows: List<ParsedRoomRow>,
        existingBuildings: List<Building>
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (rows.isEmpty()) return Result.failure(IllegalArgumentException("No valid CSV room rows found."))
        return try {
            val colRef = db.collection("colleges").document(collegeId)
            val buildingMap = existingBuildings.associateBy { it.name.lowercase() }.toMutableMap()
            val batch = db.batch()

            rows.forEachIndexed { idx, row ->
                val bKey = row.buildingName.lowercase()
                var building = buildingMap[bKey]
                    ?: existingBuildings.firstOrNull {
                        it.name.contains(row.buildingName, ignoreCase = true) ||
                            it.shortCode.equals(row.buildingName, ignoreCase = true)
                    }

                if (building == null) {
                    val bRef = colRef.collection("buildings").document()
                    val newX = (240.0 + (idx % 4) * 180.0).coerceIn(100.0, 900.0)
                    val newY = (300.0 + (idx / 4) * 160.0).coerceIn(100.0, 900.0)
                    batch.set(
                        bRef,
                        mapOf(
                            "collegeId" to collegeId,
                            "ownerId" to uid,
                            "memberUids" to listOf(uid),
                            "name" to row.buildingName.take(100),
                            "shortCode" to row.buildingName.take(6).uppercase(),
                            "category" to BuildingCategory.ACADEMIC.name,
                            "description" to "Created via CSV Bulk Upload",
                            "floors" to (row.floor + 1).coerceIn(1, 20),
                            "mapX" to newX,
                            "mapY" to newY,
                            "osmLat" to 28.5450,
                            "osmLon" to 77.1926,
                            "heightMeters" to 16.0,
                            "colorHex" to "#0C3A47",
                            "floorPlanPublished" to false,
                            "openHours" to "08:00 AM - 08:00 PM",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    building = Building(
                        id = bRef.id,
                        collegeId = collegeId,
                        ownerId = uid,
                        name = row.buildingName,
                        mapX = newX,
                        mapY = newY
                    )
                    buildingMap[bKey] = building
                }

                val pRef = colRef.collection("places").document()
                val fx = (0.2 + ((idx % 4) * 0.2)).coerceIn(0.1, 0.9)
                val fy = (0.25 + (((idx / 4) % 3) * 0.25)).coerceIn(0.1, 0.9)
                batch.set(
                    pRef,
                    mapOf(
                        "collegeId" to collegeId,
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "buildingId" to building.id,
                        "buildingName" to building.name.take(100),
                        "name" to "${row.type.label} ${row.roomNumber}".take(100),
                        "roomNumber" to row.roomNumber.take(32),
                        "type" to row.type.name,
                        "floor" to row.floor,
                        "capacity" to row.capacity,
                        "mapX" to (building.mapX + (fx - 0.5) * 40.0).coerceIn(20.0, 980.0),
                        "mapY" to (building.mapY + (fy - 0.5) * 40.0).coerceIn(20.0, 980.0),
                        "floorPlanX" to fx,
                        "floorPlanY" to fy,
                        "openHours" to "08:00 AM - 07:00 PM",
                        "verified" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(rows.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "colleges/$collegeId/places")
            Result.failure(e)
        }
    }

    suspend fun createExamWithAllocations(
        collegeId: String,
        subject: String,
        courseCode: String,
        examDate: String,
        session: String,
        publishImmediately: Boolean,
        assignments: List<GeneratedSeatAssignment>
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val colRef = db.collection("colleges").document(collegeId)
        val examRef = colRef.collection("exams").document()
        return try {
            val status = if (publishImmediately) ExamStatus.PUBLISHED else ExamStatus.DRAFT
            val batch = db.batch()
            batch.set(
                examRef,
                mapOf(
                    "collegeId" to collegeId,
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "subject" to subject.trim().take(120),
                    "courseCode" to courseCode.trim().uppercase().take(32),
                    "examDate" to examDate.trim().take(40),
                    "session" to session.trim().take(40),
                    "status" to status.name,
                    "totalStudents" to assignments.size,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            assignments.forEach { seat ->
                val seatRef = colRef.collection("seatAllocations").document()
                val seatMap = mutableMapOf<String, Any>(
                    "collegeId" to collegeId,
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "examId" to examRef.id,
                    "rollNumber" to seat.rollNumber.take(40),
                    "buildingId" to seat.buildingId.take(128),
                    "buildingName" to seat.buildingName.take(100),
                    "floor" to seat.floor,
                    "roomId" to seat.roomId.take(128),
                    "roomNumber" to seat.roomNumber.take(32),
                    "seatLabel" to seat.seatLabel.take(24),
                    "published" to publishImmediately,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (seat.studentName.isNotBlank()) {
                    seatMap["studentName"] = seat.studentName.take(100)
                }
                batch.set(seatRef, seatMap)
            }
            batch.commit().await()
            Result.success(examRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, examRef.path)
            Result.failure(e)
        }
    }

    suspend fun publishExamAndSeats(
        collegeId: String,
        examId: String,
        seats: List<SeatAllocation>,
        publish: Boolean
    ): Result<Unit> {
        val colRef = db.collection("colleges").document(collegeId)
        val examRef = colRef.collection("exams").document(examId)
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                examRef,
                mapOf(
                    "status" to (if (publish) ExamStatus.PUBLISHED.name else ExamStatus.DRAFT.name),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            seats.filter { it.examId == examId }.forEach { seat ->
                batch.update(
                    colRef.collection("seatAllocations").document(seat.id),
                    mapOf(
                        "published" to publish,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, examRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSeatLabel(
        collegeId: String,
        allocationId: String,
        newSeatLabel: String
    ): Result<Unit> {
        val path = "colleges/$collegeId/seatAllocations/$allocationId"
        return try {
            requireUserId()
            val clean = newSeatLabel.trim().uppercase().take(24)
            if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Seat label required."))
            db.document(path).update(
                mapOf(
                    "seatLabel" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBuilding(collegeId: String, buildingId: String): Result<Unit> {
        val path = "colleges/$collegeId/buildings/$buildingId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
