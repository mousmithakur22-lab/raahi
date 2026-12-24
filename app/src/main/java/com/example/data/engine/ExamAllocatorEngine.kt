package com.example.data.engine

import com.example.data.model.Building
import com.example.data.model.BuildingCategory
import com.example.data.model.Place
import com.example.data.model.PlaceType
import kotlin.math.abs

data class ParsedRoomRow(
    val roomNumber: String,
    val capacity: Int,
    val floor: Int,
    val buildingName: String,
    val type: PlaceType = PlaceType.CLASSROOM
)

data class ParsedRollRow(
    val rollNumber: String,
    val studentName: String
)

data class GeneratedSeatAssignment(
    val rollNumber: String,
    val studentName: String,
    val buildingId: String,
    val buildingName: String,
    val floor: Int,
    val roomId: String,
    val roomNumber: String,
    val seatLabel: String
)

data class ParsedOsmBuilding(
    val name: String,
    val shortCode: String,
    val lat: Double,
    val lon: Double,
    val mapX: Double,
    val mapY: Double,
    val category: BuildingCategory
)

object ExamAllocatorEngine {

    /**
     * Parses CSV lines formatted as: roomNumber,capacity,floor,building[,type]
     */
    fun parseRoomsCsv(csvText: String): List<ParsedRoomRow> {
        return csvText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                val parts = line.split(",").map { it.trim() }
                if (parts.size < 4) return@mapNotNull null
                if (parts[0].equals("room", ignoreCase = true) || parts[0].equals("number", ignoreCase = true)) {
                    return@mapNotNull null
                }
                val roomNumber = parts[0].takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val capacity = parts[1].toIntOrNull()?.coerceIn(1, 2000) ?: 30
                val floor = parts[2].toIntOrNull()?.coerceIn(-2, 20) ?: 0
                val building = parts[3].takeIf { it.isNotBlank() } ?: "Block A"
                val type = parts.getOrNull(4)?.let { raw ->
                    PlaceType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                } ?: PlaceType.CLASSROOM
                ParsedRoomRow(roomNumber, capacity, floor, building, type)
            }
    }

    /**
     * Parses roll numbers separated by commas, spaces, or newlines.
     * Supports `230101` or `230101,Aarav Sharma`.
     */
    fun parseRollNumbers(rawText: String): List<ParsedRollRow> {
        val result = mutableListOf<ParsedRollRow>()
        val seen = mutableSetOf<String>()
        rawText.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            if (trimmed.contains(",") && trimmed.split(",").size == 2 &&
                trimmed.split(",")[1].trim().any { it.isLetter() }
            ) {
                val parts = trimmed.split(",", limit = 2)
                val roll = parts[0].trim()
                val name = parts[1].trim()
                if (roll.isNotBlank() && !roll.equals("roll", ignoreCase = true) && seen.add(roll)) {
                    result.add(ParsedRollRow(roll, name))
                }
            } else {
                trimmed.split(",", ";", " ", "\t").map { it.trim() }.filter { it.isNotBlank() }.forEach { token ->
                    if (!token.equals("roll", ignoreCase = true) && seen.add(token)) {
                        result.add(ParsedRollRow(token, ""))
                    }
                }
            }
        }
        return result
    }

    /**
     * Allocates roll numbers sequentially across selected rooms respecting each room's capacity.
     * Produces labels like `A-01`, `A-02` ... `B-01` per row of 8 seats.
     */
    fun allocateSeats(
        students: List<ParsedRollRow>,
        selectedRooms: List<Place>
    ): Pair<List<GeneratedSeatAssignment>, List<ParsedRollRow>> {
        val assignments = mutableListOf<GeneratedSeatAssignment>()
        val unallocated = mutableListOf<ParsedRollRow>()
        if (selectedRooms.isEmpty()) return assignments to students

        var studentIdx = 0
        for (room in selectedRooms) {
            val cap = room.capacity.coerceAtLeast(1)
            for (slot in 0 until cap) {
                if (studentIdx >= students.size) break
                val student = students[studentIdx++]
                val rowLetter = ('A' + (slot / 8).coerceAtMost(25))
                val seatNum = (slot % 8) + 1
                val seatLabel = "$rowLetter-${seatNum.toString().padStart(2, '0')}"
                assignments.add(
                    GeneratedSeatAssignment(
                        rollNumber = student.rollNumber,
                        studentName = student.studentName,
                        buildingId = room.buildingId,
                        buildingName = room.buildingName,
                        floor = room.floor,
                        roomId = room.id,
                        roomNumber = room.roomNumber.ifBlank { room.name },
                        seatLabel = seatLabel
                    )
                )
            }
        }
        while (studentIdx < students.size) {
            unallocated.add(students[studentIdx++])
        }
        return assignments to unallocated
    }

    /**
     * Parses simple OSM Overpass/GeoJSON-like campus rows:
     * `name,lat,lon,category` or `Block C,28.5455,77.1932,ACADEMIC`
     */
    fun parseOsmImport(rawText: String, existingBuildings: List<Building>): List<ParsedOsmBuilding> {
        val rows = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val parsed = rows.mapNotNull { line ->
            val parts = line.split(",").map { it.trim() }
            if (parts.size < 3) return@mapNotNull null
            if (parts[0].equals("name", ignoreCase = true)) return@mapNotNull null
            val name = parts[0].takeIf { it.length >= 2 } ?: return@mapNotNull null
            val lat = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            val lon = parts[2].toDoubleOrNull() ?: return@mapNotNull null
            val cat = parts.getOrNull(3)?.let { raw ->
                BuildingCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            } ?: BuildingCategory.ACADEMIC
            Triple(name, lat to lon, cat)
        }
        if (parsed.isEmpty()) return emptyList()

        val minLat = parsed.minOf { it.second.first }
        val maxLat = parsed.maxOf { it.second.first }
        val minLon = parsed.minOf { it.second.second }
        val maxLon = parsed.maxOf { it.second.second }
        val latSpan = abs(maxLat - minLat).coerceAtLeast(0.001)
        val lonSpan = abs(maxLon - minLon).coerceAtLeast(0.001)

        return parsed.mapIndexed { idx, (name, coords, cat) ->
            val normX = 160.0 + ((coords.second - minLon) / lonSpan) * 680.0
            val normY = 780.0 - ((coords.first - minLat) / latSpan) * 560.0
            val code = name.split(" ").filter { it.isNotBlank() }.take(3)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "B${existingBuildings.size + idx + 1}" }
            ParsedOsmBuilding(
                name = name,
                shortCode = code.take(10),
                lat = coords.first,
                lon = coords.second,
                mapX = normX.coerceIn(80.0, 920.0),
                mapY = normY.coerceIn(80.0, 920.0),
                category = cat
            )
        }
    }
}
