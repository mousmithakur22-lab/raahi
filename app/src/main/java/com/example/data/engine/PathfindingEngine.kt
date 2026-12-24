package com.example.data.engine

import com.example.data.model.NavEdge
import com.example.data.model.Place
import com.example.data.model.PlaceType
import java.util.PriorityQueue
import kotlin.math.hypot
import kotlin.math.roundToInt

data class RouteStep(
    val place: Place,
    val instruction: String,
    val distanceMeters: Double,
    val indoor: Boolean
)

data class NavigationRoute(
    val startPlace: Place,
    val endPlace: Place,
    val pathPlaces: List<Place>,
    val steps: List<RouteStep>,
    val totalDistanceMeters: Double,
    val estimatedMinutes: Int,
    val floorTransitions: Int
)

data class QrCheckInTarget(
    val buildingHint: String?,
    val floorHint: Int?,
    val nodeIdOrRoom: String?
)

object PathfindingEngine {

    fun parseQrDeepLink(rawLink: String): QrCheckInTarget? {
        val trimmed = rawLink.trim()
        if (trimmed.isEmpty()) return null
        val queryPart = trimmed.substringAfter("?", trimmed)
        val params = queryPart.split("&").mapNotNull { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2) parts[0].trim().lowercase() to parts[1].trim() else null
        }.toMap()

        val building = params["building"]?.takeIf { it.isNotBlank() }
        val floor = params["floor"]?.toIntOrNull()
        val node = params["node"]?.takeIf { it.isNotBlank() } ?: params["room"]?.takeIf { it.isNotBlank() }
        if (building == null && floor == null && node == null) {
            return QrCheckInTarget(buildingHint = null, floorHint = null, nodeIdOrRoom = trimmed)
        }
        return QrCheckInTarget(buildingHint = building, floorHint = floor, nodeIdOrRoom = node)
    }

    fun resolveQrStartPlace(places: List<Place>, qrInput: String): Place? {
        val parsed = parseQrDeepLink(qrInput) ?: return null
        val node = parsed.nodeIdOrRoom
        if (node != null) {
            places.firstOrNull { it.id.equals(node, ignoreCase = true) }?.let { return it }
            places.firstOrNull {
                it.roomNumber.equals(node, ignoreCase = true) ||
                    it.name.equals(node, ignoreCase = true)
            }?.let { return it }
        }
        return places.firstOrNull { place ->
            val buildingMatch = parsed.buildingHint == null ||
                place.buildingId.contains(parsed.buildingHint, ignoreCase = true) ||
                place.buildingName.contains(parsed.buildingHint, ignoreCase = true)
            val floorMatch = parsed.floorHint == null || place.floor == parsed.floorHint
            buildingMatch && floorMatch
        }
    }

    fun findRoute(
        places: List<Place>,
        edges: List<NavEdge>,
        startPlaceId: String,
        endPlaceId: String,
        accessibleOnly: Boolean = false
    ): NavigationRoute? {
        val placeMap = places.associateBy { it.id }
        val start = placeMap[startPlaceId] ?: return null
        val goal = placeMap[endPlaceId] ?: return null
        if (startPlaceId == endPlaceId) {
            return NavigationRoute(
                startPlace = start,
                endPlace = goal,
                pathPlaces = listOf(start),
                steps = listOf(RouteStep(start, "You are already at ${start.name}.", 0.0, start.floor > 0)),
                totalDistanceMeters = 0.0,
                estimatedMinutes = 1,
                floorTransitions = 0
            )
        }

        val adjacency = mutableMapOf<String, MutableList<Pair<String, NavEdge>>>()
        edges.forEach { edge ->
            if (accessibleOnly && !edge.accessible) return@forEach
            val from = placeMap[edge.fromPlaceId]
            val to = placeMap[edge.toPlaceId]
            if (accessibleOnly && (from?.typeEnum == PlaceType.STAIRS || to?.typeEnum == PlaceType.STAIRS)) {
                return@forEach
            }
            adjacency.getOrPut(edge.fromPlaceId) { mutableListOf() }.add(edge.toPlaceId to edge)
            adjacency.getOrPut(edge.toPlaceId) { mutableListOf() }.add(edge.fromPlaceId to edge)
        }

        // A* search using scaled map coordinate heuristic
        data class NodeScore(val id: String, val fScore: Double)

        val gScore = mutableMapOf<String, Double>().withDefault { Double.POSITIVE_INFINITY }
        val cameFrom = mutableMapOf<String, String>()
        val edgeUsed = mutableMapOf<String, NavEdge>()
        val visited = mutableSetOf<String>()
        val open = PriorityQueue<NodeScore>(compareBy { it.fScore })

        gScore[startPlaceId] = 0.0
        open.add(NodeScore(startPlaceId, heuristic(start, goal)))

        while (open.isNotEmpty()) {
            val current = open.poll() ?: break
            if (!visited.add(current.id)) continue
            if (current.id == endPlaceId) {
                return reconstructRoute(start, goal, placeMap, cameFrom, edgeUsed)
            }
            val currentG = gScore.getValue(current.id)
            for ((neighborId, edge) in adjacency[current.id].orEmpty()) {
                val neighbor = placeMap[neighborId] ?: continue
                val tentativeG = currentG + edge.distanceMeters
                if (tentativeG < gScore.getValue(neighborId)) {
                    cameFrom[neighborId] = current.id
                    edgeUsed[neighborId] = edge
                    gScore[neighborId] = tentativeG
                    open.add(NodeScore(neighborId, tentativeG + heuristic(neighbor, goal)))
                }
            }
        }

        // Fallback direct path if graph edges are sparse (e.g. newly added admin rooms)
        val directDist = (hypot(goal.mapX - start.mapX, goal.mapY - start.mapY) * 0.45).coerceAtLeast(15.0)
        return NavigationRoute(
            startPlace = start,
            endPlace = goal,
            pathPlaces = listOf(start, goal),
            steps = listOf(
                RouteStep(start, "Start at ${start.name} (${formatFloor(start.floor)})", 0.0, false),
                RouteStep(
                    goal,
                    "Head towards ${goal.buildingName} • ${goal.name} (${formatFloor(goal.floor)})",
                    directDist,
                    goal.floor > 0
                )
            ),
            totalDistanceMeters = directDist,
            estimatedMinutes = ((directDist / 70.0).roundToInt()).coerceAtLeast(1),
            floorTransitions = if (start.floor != goal.floor) 1 else 0
        )
    }

    private fun heuristic(a: Place, b: Place): Double {
        val xy = hypot(b.mapX - a.mapX, b.mapY - a.mapY) * 0.35
        val z = kotlin.math.abs(b.floor - a.floor) * 12.0
        return xy + z
    }

    private fun reconstructRoute(
        start: Place,
        goal: Place,
        placeMap: Map<String, Place>,
        cameFrom: Map<String, String>,
        edgeUsed: Map<String, NavEdge>
    ): NavigationRoute {
        val path = mutableListOf<Place>()
        val edges = mutableListOf<NavEdge?>()
        var curr: String? = goal.id
        while (curr != null) {
            placeMap[curr]?.let { path.add(it) }
            edges.add(edgeUsed[curr])
            curr = cameFrom[curr]
        }
        path.reverse()
        edges.reverse()

        var totalDistance = 0.0
        var floorChanges = 0
        val steps = mutableListOf<RouteStep>()

        path.forEachIndexed { index, place ->
            if (index == 0) {
                steps.add(
                    RouteStep(
                        place = place,
                        instruction = "Start at ${place.name} (${place.buildingName}, ${formatFloor(place.floor)})",
                        distanceMeters = 0.0,
                        indoor = place.floor > 0
                    )
                )
            } else {
                val prev = path[index - 1]
                val edge = edges[index]
                val dist = edge?.distanceMeters ?: 15.0
                totalDistance += dist
                val instruction = when {
                    prev.floor != place.floor -> {
                        floorChanges++
                        val mode = if (place.typeEnum == PlaceType.ELEVATOR || prev.typeEnum == PlaceType.ELEVATOR) {
                            "Take elevator"
                        } else {
                            "Take stairs"
                        }
                        "$mode from ${formatFloor(prev.floor)} to ${formatFloor(place.floor)} (${dist.roundToInt()}m)"
                    }
                    index == path.lastIndex ->
                        "Arrive at ${place.name} (${place.buildingName}, ${formatFloor(place.floor)}) — ${dist.roundToInt()}m"
                    edge?.indoor == true ->
                        "Continue indoors via ${place.name} (${dist.roundToInt()}m)"
                    else ->
                        "Walk ${dist.roundToInt()}m along campus path to ${place.name}"
                }
                steps.add(
                    RouteStep(
                        place = place,
                        instruction = instruction,
                        distanceMeters = dist,
                        indoor = edge?.indoor == true
                    )
                )
            }
        }

        val minutes = ((totalDistance / 72.0) + floorChanges * 0.5).roundToInt().coerceAtLeast(1)
        return NavigationRoute(
            startPlace = start,
            endPlace = goal,
            pathPlaces = path,
            steps = steps,
            totalDistanceMeters = totalDistance,
            estimatedMinutes = minutes,
            floorTransitions = floorChanges
        )
    }

    fun formatFloor(floor: Int): String = when {
        floor < 0 -> "Basement ${-floor}"
        floor == 0 -> "Ground Floor"
        floor == 1 -> "1st Floor"
        floor == 2 -> "2nd Floor"
        floor == 3 -> "3rd Floor"
        else -> "${floor}th Floor"
    }
}
