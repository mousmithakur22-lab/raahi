package com.example.data.repository

import com.example.data.model.BuildingCategory
import com.example.data.model.ExamStatus
import com.example.data.model.PlaceType

data class SeedBuilding(
    val id: String,
    val name: String,
    val shortCode: String,
    val category: BuildingCategory,
    val description: String,
    val floors: Int,
    val mapX: Double,
    val mapY: Double,
    val osmLat: Double,
    val osmLon: Double,
    val heightMeters: Double,
    val colorHex: String,
    val floorPlanPublished: Boolean,
    val openHours: String
)

data class SeedPlace(
    val id: String,
    val buildingId: String,
    val buildingName: String,
    val name: String,
    val roomNumber: String,
    val type: PlaceType,
    val floor: Int,
    val capacity: Int,
    val mapX: Double,
    val mapY: Double,
    val floorPlanX: Double,
    val floorPlanY: Double,
    val openHours: String,
    val facultyName: String = ""
)

data class SeedEdge(
    val id: String,
    val fromPlaceId: String,
    val toPlaceId: String,
    val distanceMeters: Double,
    val accessible: Boolean,
    val indoor: Boolean
)

data class SeedExam(
    val id: String,
    val subject: String,
    val courseCode: String,
    val examDate: String,
    val session: String,
    val status: ExamStatus,
    val totalStudents: Int
)

data class SeedSeat(
    val id: String,
    val examId: String,
    val rollNumber: String,
    val studentName: String,
    val buildingId: String,
    val buildingName: String,
    val floor: Int,
    val roomId: String,
    val roomNumber: String,
    val seatLabel: String,
    val published: Boolean
)

object DemoSeedData {

    const val DEMO_COLLEGE_NAME = "Indraprastha Institute of Technology"
    const val DEMO_COLLEGE_CODE = "IITD-DEMO"
    const val DEMO_COLLEGE_CITY = "New Delhi"
    const val DEMO_COLLEGE_TAGLINE = "Demo Smart Campus • Multi-Floor & Exam Ready"

    val qrTestLinks = listOf(
        "Main Gate Kiosk" to "?building=b_gate&floor=0&node=p_main_gate",
        "Block A Lobby" to "?building=b_block_a&floor=0&node=p_ba_lobby",
        "Block A 1st Floor Stairs" to "?building=b_block_a&floor=1&node=p_ba_f1_stairs",
        "Central Library Desk" to "?building=b_library&floor=0&node=p_lib_hall"
    )

    val buildings = listOf(
        SeedBuilding(
            id = "b_gate",
            name = "Main Gate & Plaza",
            shortCode = "GATE-1",
            category = BuildingCategory.GATE,
            description = "Primary visitor entrance, security check-in, and campus orientation plaza.",
            floors = 1,
            mapX = 180.0,
            mapY = 790.0,
            osmLat = 28.5438,
            osmLon = 77.1905,
            heightMeters = 8.0,
            colorHex = "#E86A33",
            floorPlanPublished = true,
            openHours = "24 Hours"
        ),
        SeedBuilding(
            id = "b_block_a",
            name = "Block A (CSE & Lecture Hall)",
            shortCode = "BLK-A",
            category = BuildingCategory.ACADEMIC,
            description = "3-floor academic building housing lecture rooms 101-205, Dean's wing, and elevator core.",
            floors = 3,
            mapX = 320.0,
            mapY = 440.0,
            osmLat = 28.5452,
            osmLon = 77.1918,
            heightMeters = 24.0,
            colorHex = "#0C3A47",
            floorPlanPublished = true,
            openHours = "07:30 AM - 08:30 PM"
        ),
        SeedBuilding(
            id = "b_block_b",
            name = "Block B (Innovation & Labs)",
            shortCode = "BLK-B",
            category = BuildingCategory.LAB,
            description = "Engineering labs, AI & Robotics Center, VLSI Lab, and high-capacity Exam Hall B-201.",
            floors = 3,
            mapX = 720.0,
            mapY = 420.0,
            osmLat = 28.5456,
            osmLon = 77.1941,
            heightMeters = 22.0,
            colorHex = "#195768",
            floorPlanPublished = true,
            openHours = "08:00 AM - 09:00 PM"
        ),
        SeedBuilding(
            id = "b_library",
            name = "Central Knowledge Library",
            shortCode = "LIB",
            category = BuildingCategory.LIBRARY,
            description = "24x7 reading rotunda, quiet study pods, digital archives, and thesis repository.",
            floors = 2,
            mapX = 520.0,
            mapY = 260.0,
            osmLat = 28.5465,
            osmLon = 77.1929,
            heightMeters = 18.0,
            colorHex = "#2F855A",
            floorPlanPublished = true,
            openHours = "08:00 AM - 11:30 PM"
        ),
        SeedBuilding(
            id = "b_cafe",
            name = "Student Commons & Cafeteria",
            shortCode = "CAFE",
            category = BuildingCategory.FACILITY,
            description = "Campus dining hall, coffee counter, and student helpdesk.",
            floors = 1,
            mapX = 520.0,
            mapY = 630.0,
            osmLat = 28.5444,
            osmLon = 77.1928,
            heightMeters = 11.0,
            colorHex = "#D97706",
            floorPlanPublished = true,
            openHours = "07:30 AM - 10:00 PM"
        ),
        SeedBuilding(
            id = "b_parking",
            name = "North Visitor Parking",
            shortCode = "PARK-N",
            category = BuildingCategory.PARKING,
            description = "EV charging bays, student two-wheeler zone, and guest parking.",
            floors = 1,
            mapX = 810.0,
            mapY = 760.0,
            osmLat = 28.5440,
            osmLon = 77.1948,
            heightMeters = 5.0,
            colorHex = "#53646B",
            floorPlanPublished = true,
            openHours = "06:00 AM - 11:00 PM"
        )
    )

    val places = listOf(
        // Outdoor / Ground connectors
        SeedPlace("p_main_gate", "b_gate", "Main Gate & Plaza", "Main Gate Security", "G-01", PlaceType.GATE, 0, 0, 180.0, 790.0, 0.50, 0.80, "24 Hours"),
        SeedPlace("p_quad", "b_cafe", "Student Commons & Cafeteria", "Central Plaza & Cafe", "CF-01", PlaceType.CAFETERIA, 0, 180, 520.0, 630.0, 0.50, 0.50, "07:30 AM - 10:00 PM"),
        SeedPlace("p_parking", "b_parking", "North Visitor Parking", "Visitor Parking Lot", "PK-N1", PlaceType.PARKING, 0, 120, 810.0, 760.0, 0.50, 0.50, "06:00 AM - 11:00 PM"),
        SeedPlace("p_lib_hall", "b_library", "Central Knowledge Library", "Reading Rotunda", "L-01", PlaceType.LIBRARY, 0, 240, 520.0, 260.0, 0.50, 0.52, "08:00 AM - 11:30 PM"),
        SeedPlace("p_lib_quiet", "b_library", "Central Knowledge Library", "Digital Archive & Quiet Pods", "L-102", PlaceType.LIBRARY, 1, 80, 535.0, 245.0, 0.72, 0.36, "08:00 AM - 11:30 PM"),

        // Block A Ground Floor (0)
        SeedPlace("p_ba_lobby", "b_block_a", "Block A (CSE & Lecture Hall)", "Block A Reception Lobby", "A-001", PlaceType.CORRIDOR, 0, 0, 320.0, 470.0, 0.50, 0.84, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_wash_0", "b_block_a", "Block A (CSE & Lecture Hall)", "Ground Floor Washroom", "WC-A0", PlaceType.WASHROOM, 0, 0, 295.0, 455.0, 0.22, 0.74, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_f0_stairs", "b_block_a", "Block A (CSE & Lecture Hall)", "Block A Main Staircase (GF)", "ST-A0", PlaceType.STAIRS, 0, 0, 315.0, 445.0, 0.25, 0.32, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_f0_elev", "b_block_a", "Block A (CSE & Lecture Hall)", "Block A Elevator (GF)", "EL-A0", PlaceType.ELEVATOR, 0, 0, 338.0, 445.0, 0.78, 0.32, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_101", "b_block_a", "Block A (CSE & Lecture Hall)", "Seminar Room 101", "101", PlaceType.CLASSROOM, 0, 36, 305.0, 425.0, 0.50, 0.50, "08:00 AM - 06:00 PM"),

        // Block A 1st Floor (1)
        SeedPlace("p_ba_f1_stairs", "b_block_a", "Block A (CSE & Lecture Hall)", "Block A Staircase (1F)", "ST-A1", PlaceType.STAIRS, 1, 0, 315.0, 445.0, 0.25, 0.32, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_f1_elev", "b_block_a", "Block A (CSE & Lecture Hall)", "Block A Elevator (1F)", "EL-A1", PlaceType.ELEVATOR, 1, 0, 338.0, 445.0, 0.78, 0.32, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_105", "b_block_a", "Block A (CSE & Lecture Hall)", "Lecture Room 105", "105", PlaceType.CLASSROOM, 1, 48, 295.0, 420.0, 0.30, 0.65, "08:00 AM - 07:00 PM", "Dr. Meera Kulkarni"),
        SeedPlace("p_ba_106", "b_block_a", "Block A (CSE & Lecture Hall)", "Lecture Room 106", "106", PlaceType.CLASSROOM, 1, 48, 345.0, 420.0, 0.72, 0.65, "08:00 AM - 07:00 PM", "Prof. R. Sengupta"),
        SeedPlace("p_ba_hod", "b_block_a", "Block A (CSE & Lecture Hall)", "CSE Faculty & HOD Wing", "A-112", PlaceType.FACULTY_OFFICE, 1, 10, 320.0, 405.0, 0.50, 0.20, "09:30 AM - 05:30 PM", "Dr. Ananya Rao"),

        // Block A 2nd Floor (2)
        SeedPlace("p_ba_f2_stairs", "b_block_a", "Block A (CSE & Lecture Hall)", "Block A Staircase (2F)", "ST-A2", PlaceType.STAIRS, 2, 0, 315.0, 445.0, 0.25, 0.32, "07:30 AM - 08:30 PM"),
        SeedPlace("p_ba_201", "b_block_a", "Block A (CSE & Lecture Hall)", "Algorithms Studio 201", "201", PlaceType.CLASSROOM, 2, 40, 320.0, 415.0, 0.52, 0.62, "08:00 AM - 06:00 PM"),

        // Block B Ground & 1st Floor
        SeedPlace("p_bb_lobby", "b_block_b", "Block B (Innovation & Labs)", "Block B Atrium", "B-001", PlaceType.CORRIDOR, 0, 0, 720.0, 450.0, 0.50, 0.82, "08:00 AM - 09:00 PM"),
        SeedPlace("p_bb_ai_lab", "b_block_b", "Block B (Innovation & Labs)", "AI & Robotics Lab", "B-102", PlaceType.LAB, 0, 36, 705.0, 420.0, 0.28, 0.45, "09:00 AM - 08:00 PM", "Dr. Vikram Joshi"),
        SeedPlace("p_bb_f0_stairs", "b_block_b", "Block B (Innovation & Labs)", "Block B Staircase (GF)", "ST-B0", PlaceType.STAIRS, 0, 0, 740.0, 430.0, 0.78, 0.72, "08:00 AM - 09:00 PM"),
        SeedPlace("p_bb_f1_stairs", "b_block_b", "Block B (Innovation & Labs)", "Block B Staircase (1F)", "ST-B1", PlaceType.STAIRS, 1, 0, 740.0, 430.0, 0.78, 0.72, "08:00 AM - 09:00 PM"),
        SeedPlace("p_bb_exam_hall", "b_block_b", "Block B (Innovation & Labs)", "Exam Hall B-201", "B-201", PlaceType.EXAM_HALL, 1, 64, 715.0, 405.0, 0.42, 0.34, "08:00 AM - 07:00 PM")
    )

    val edges = listOf(
        // Outdoor campus walkways
        SeedEdge("e_gate_quad", "p_main_gate", "p_quad", 110.0, true, false),
        SeedEdge("e_gate_ba", "p_main_gate", "p_ba_lobby", 135.0, true, false),
        SeedEdge("e_quad_ba", "p_quad", "p_ba_lobby", 95.0, true, false),
        SeedEdge("e_quad_bb", "p_quad", "p_bb_lobby", 105.0, true, false),
        SeedEdge("e_quad_park", "p_quad", "p_parking", 125.0, true, false),
        SeedEdge("e_park_bb", "p_parking", "p_bb_lobby", 115.0, true, false),
        SeedEdge("e_ba_lib", "p_ba_lobby", "p_lib_hall", 115.0, true, false),
        SeedEdge("e_bb_lib", "p_bb_lobby", "p_lib_hall", 110.0, true, false),

        // Library indoor
        SeedEdge("e_lib_up", "p_lib_hall", "p_lib_quiet", 18.0, true, true),

        // Block A indoor ground floor
        SeedEdge("e_ba_wash", "p_ba_lobby", "p_ba_wash_0", 14.0, true, true),
        SeedEdge("e_ba_stairs0", "p_ba_lobby", "p_ba_f0_stairs", 16.0, false, true),
        SeedEdge("e_ba_elev0", "p_ba_lobby", "p_ba_f0_elev", 18.0, true, true),
        SeedEdge("e_ba_101", "p_ba_lobby", "p_ba_101", 20.0, true, true),

        // Block A vertical transitions
        SeedEdge("e_ba_st_0_1", "p_ba_f0_stairs", "p_ba_f1_stairs", 14.0, false, true),
        SeedEdge("e_ba_el_0_1", "p_ba_f0_elev", "p_ba_f1_elev", 16.0, true, true),
        SeedEdge("e_ba_st_1_2", "p_ba_f1_stairs", "p_ba_f2_stairs", 14.0, false, true),

        // Block A 1st floor
        SeedEdge("e_ba_f1_105_st", "p_ba_f1_stairs", "p_ba_105", 15.0, false, true),
        SeedEdge("e_ba_f1_105_el", "p_ba_f1_elev", "p_ba_105", 22.0, true, true),
        SeedEdge("e_ba_f1_106_el", "p_ba_f1_elev", "p_ba_106", 14.0, true, true),
        SeedEdge("e_ba_f1_106_st", "p_ba_f1_stairs", "p_ba_106", 20.0, false, true),
        SeedEdge("e_ba_f1_hod", "p_ba_f1_elev", "p_ba_hod", 16.0, true, true),

        // Block A 2nd floor
        SeedEdge("e_ba_f2_201", "p_ba_f2_stairs", "p_ba_201", 16.0, false, true),

        // Block B indoor
        SeedEdge("e_bb_ailab", "p_bb_lobby", "p_bb_ai_lab", 18.0, true, true),
        SeedEdge("e_bb_st0", "p_bb_lobby", "p_bb_f0_stairs", 15.0, false, true),
        SeedEdge("e_bb_st_0_1", "p_bb_f0_stairs", "p_bb_f1_stairs", 14.0, false, true),
        SeedEdge("e_bb_exam", "p_bb_f1_stairs", "p_bb_exam_hall", 18.0, false, true)
    )

    val exams = listOf(
        SeedExam(
            id = "ex_cs201",
            subject = "Data Structures & Algorithms",
            courseCode = "CS201",
            examDate = "2026-12-28",
            session = "Morning (09:30 AM - 12:30 PM)",
            status = ExamStatus.PUBLISHED,
            totalStudents = 6
        ),
        SeedExam(
            id = "ex_ec304",
            subject = "Embedded Systems & IoT",
            courseCode = "EC304",
            examDate = "2026-12-30",
            session = "Afternoon (02:00 PM - 05:00 PM)",
            status = ExamStatus.PUBLISHED,
            totalStudents = 4
        )
    )

    val seatAllocations = listOf(
        SeedSeat("s_cs_230101", "ex_cs201", "230101", "Aarav Sharma", "b_block_a", "Block A (CSE & Lecture Hall)", 1, "p_ba_105", "105", "A-01", true),
        SeedSeat("s_cs_230102", "ex_cs201", "230102", "Priya Nair", "b_block_a", "Block A (CSE & Lecture Hall)", 1, "p_ba_105", "105", "A-02", true),
        SeedSeat("s_cs_230103", "ex_cs201", "230103", "Rohan Verma", "b_block_a", "Block A (CSE & Lecture Hall)", 1, "p_ba_105", "105", "A-03", true),
        SeedSeat("s_cs_230104", "ex_cs201", "230104", "Sneha Iyer", "b_block_a", "Block A (CSE & Lecture Hall)", 1, "p_ba_106", "106", "A-01", true),
        SeedSeat("s_cs_230105", "ex_cs201", "230105", "Kabir Mehta", "b_block_a", "Block A (CSE & Lecture Hall)", 1, "p_ba_106", "106", "A-02", true),
        SeedSeat("s_cs_230106", "ex_cs201", "230106", "Zoya Khan", "b_block_b", "Block B (Innovation & Labs)", 1, "p_bb_exam_hall", "B-201", "A-01", true),

        SeedSeat("s_ec_230101", "ex_ec304", "230101", "Aarav Sharma", "b_block_b", "Block B (Innovation & Labs)", 1, "p_bb_exam_hall", "B-201", "B-04", true),
        SeedSeat("s_ec_230102", "ex_ec304", "230102", "Priya Nair", "b_block_b", "Block B (Innovation & Labs)", 1, "p_bb_exam_hall", "B-201", "B-05", true),
        SeedSeat("s_ec_230103", "ex_ec304", "230103", "Rohan Verma", "b_block_a", "Block A (CSE & Lecture Hall)", 2, "p_ba_201", "201", "A-01", true),
        SeedSeat("s_ec_230104", "ex_ec304", "230104", "Sneha Iyer", "b_block_a", "Block A (CSE & Lecture Hall)", 2, "p_ba_201", "201", "A-02", true)
    )
}
