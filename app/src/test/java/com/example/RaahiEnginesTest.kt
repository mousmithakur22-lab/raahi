package com.example

import com.example.data.engine.ExamAllocatorEngine
import com.example.data.engine.PathfindingEngine
import com.example.data.model.NavEdge
import com.example.data.model.Place
import com.example.data.model.PlaceType
import com.example.data.repository.DemoSeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaahiEnginesTest {

    private val demoPlaces = DemoSeedData.places.map {
        Place(
            id = it.id,
            buildingId = it.buildingId,
            buildingName = it.buildingName,
            name = it.name,
            roomNumber = it.roomNumber,
            type = it.type.name,
            floor = it.floor,
            capacity = it.capacity,
            mapX = it.mapX,
            mapY = it.mapY,
            floorPlanX = it.floorPlanX,
            floorPlanY = it.floorPlanY
        )
    }

    private val demoEdges = DemoSeedData.edges.map {
        NavEdge(
            id = it.id,
            fromPlaceId = it.fromPlaceId,
            toPlaceId = it.toPlaceId,
            distanceMeters = it.distanceMeters,
            accessible = it.accessible,
            indoor = it.indoor
        )
    }

    @Test
    fun pathfinding_findsRouteFromGateToRoom105_andSupportsAccessibleMode() {
        val standardRoute = PathfindingEngine.findRoute(
            places = demoPlaces,
            edges = demoEdges,
            startPlaceId = "p_main_gate",
            endPlaceId = "p_ba_105",
            accessibleOnly = false
        )
        assertNotNull(standardRoute)
        assertTrue(standardRoute!!.pathPlaces.first().id == "p_main_gate")
        assertTrue(standardRoute.pathPlaces.last().id == "p_ba_105")
        assertTrue(standardRoute.totalDistanceMeters > 0)

        val accessibleRoute = PathfindingEngine.findRoute(
            places = demoPlaces,
            edges = demoEdges,
            startPlaceId = "p_main_gate",
            endPlaceId = "p_ba_105",
            accessibleOnly = true
        )
        assertNotNull(accessibleRoute)
        assertTrue(accessibleRoute!!.pathPlaces.none { it.typeEnum == PlaceType.STAIRS })
        assertTrue(accessibleRoute.pathPlaces.any { it.typeEnum == PlaceType.ELEVATOR })
    }

    @Test
    fun qrDeepLink_resolvesIndoorStartNode() {
        val place = PathfindingEngine.resolveQrStartPlace(
            demoPlaces,
            "?building=b_block_a&floor=1&node=p_ba_f1_stairs"
        )
        assertNotNull(place)
        assertEquals("p_ba_f1_stairs", place!!.id)
        assertEquals(1, place.floor)
    }

    @Test
    fun examAllocator_assignsSeatsWithinRoomCapacity() {
        val rooms = listOf(
            demoPlaces.first { it.id == "p_ba_105" }.copy(capacity = 2),
            demoPlaces.first { it.id == "p_ba_106" }.copy(capacity = 2)
        )
        val rolls = ExamAllocatorEngine.parseRollNumbers("230101,Aarav\n230102,Priya\n230103,Rohan")
        val (assigned, unallocated) = ExamAllocatorEngine.allocateSeats(rolls, rooms)
        assertEquals(3, assigned.size)
        assertTrue(unallocated.isEmpty())
        assertEquals("105", assigned[0].roomNumber)
        assertEquals("A-01", assigned[0].seatLabel)
        assertEquals("106", assigned[2].roomNumber)
        assertEquals("A-01", assigned[2].seatLabel)
    }
}
