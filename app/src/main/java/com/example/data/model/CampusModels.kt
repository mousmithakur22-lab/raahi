package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    ADMIN("College Admin"),
    FACULTY("Faculty / Staff"),
    STUDENT("Student"),
    VISITOR("Visitor / Guest");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class BuildingCategory(val label: String) {
    ACADEMIC("Academic Block"),
    LAB("Laboratory"),
    ADMIN("Administration"),
    LIBRARY("Library"),
    FACILITY("Campus Facility"),
    GATE("Entry Gate"),
    PARKING("Parking Zone");

    companion object {
        fun fromRaw(raw: String?): BuildingCategory =
            entries.firstOrNull { it.name == raw } ?: ACADEMIC
    }
}

enum class PlaceType(val label: String) {
    CLASSROOM("Classroom"),
    LAB("Laboratory"),
    LIBRARY("Library"),
    WASHROOM("Washroom"),
    GATE("Campus Gate"),
    PARKING("Parking"),
    FACULTY_OFFICE("Faculty Office"),
    STAIRS("Staircase"),
    ELEVATOR("Elevator"),
    CORRIDOR("Corridor / Junction"),
    CAFETERIA("Cafeteria"),
    EXAM_HALL("Exam Hall");

    companion object {
        fun fromRaw(raw: String?): PlaceType =
            entries.firstOrNull { it.name == raw } ?: CLASSROOM
    }
}

enum class ExamStatus {
    DRAFT,
    PUBLISHED;

    companion object {
        fun fromRaw(raw: String?): ExamStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeCollegeId: String = "",
    val activeRole: String = UserRole.STUDENT.name,
    val rollNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(activeRole)
}

@Keep
@IgnoreExtraProperties
data class College(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val code: String = "",
    val city: String = "",
    val tagline: String = "",
    val demo: Boolean = false,
    val publishedFloorPlans: Boolean = false,
    val osmImported: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Building(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val shortCode: String = "",
    val category: String = BuildingCategory.ACADEMIC.name,
    val description: String = "",
    val floors: Int = 1,
    val mapX: Double = 500.0,
    val mapY: Double = 500.0,
    val osmLat: Double = 28.5450,
    val osmLon: Double = 77.1926,
    val heightMeters: Double = 16.0,
    val colorHex: String = "#0C3A47",
    val floorPlanPublished: Boolean = false,
    val floorPlanUri: String? = null,
    val openHours: String = "08:00 AM - 08:00 PM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: BuildingCategory get() = BuildingCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class Place(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val buildingId: String = "",
    val buildingName: String = "",
    val name: String = "",
    val roomNumber: String = "",
    val type: String = PlaceType.CLASSROOM.name,
    val floor: Int = 0,
    val capacity: Int = 0,
    val mapX: Double = 500.0,
    val mapY: Double = 500.0,
    val floorPlanX: Double = 0.5,
    val floorPlanY: Double = 0.5,
    val openHours: String = "08:00 AM - 06:00 PM",
    val facultyName: String = "",
    val verified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: PlaceType get() = PlaceType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class NavEdge(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val fromPlaceId: String = "",
    val toPlaceId: String = "",
    val distanceMeters: Double = 20.0,
    val accessible: Boolean = true,
    val indoor: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Exam(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val subject: String = "",
    val courseCode: String = "",
    val examDate: String = "",
    val session: String = "",
    val status: String = ExamStatus.DRAFT.name,
    val totalStudents: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ExamStatus get() = ExamStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SeatAllocation(
    @DocumentId val id: String = "",
    val collegeId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val examId: String = "",
    val rollNumber: String = "",
    val studentName: String = "",
    val buildingId: String = "",
    val buildingName: String = "",
    val floor: Int = 0,
    val roomId: String = "",
    val roomNumber: String = "",
    val seatLabel: String = "",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
