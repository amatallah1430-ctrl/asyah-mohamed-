package com.example

import com.example.game.map.RedlineFacilityMap
import com.example.game.model.InspectionTasks
import com.example.game.model.SpriteKind
import com.example.game.model.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `facility map spawn, patrol loop, and key rooms are walkable`() {
        val map = RedlineFacilityMap()
        assertTrue("Security booth spawn must be walkable", map.isWalkable(3.5, 3.0))
        assertTrue("North corridor must be walkable", map.isWalkable(7.5, 2.5))
        assertTrue("West loop must be walkable", map.isWalkable(3.5, 9.5))
        assertTrue("South tunnel must be walkable", map.isWalkable(8.5, 14.5))
        assertTrue("East maintenance must be walkable", map.isWalkable(15.5, 7.5))
        assertTrue("Generator bay must be walkable", map.isWalkable(15.5, 14.5))

        for ((wx, wy) in map.patrolWaypoints) {
            assertTrue("Patrol waypoint ($wx, $wy) must be walkable", map.isWalkable(wx, wy))
        }

        // Control room door starts sealed and opens dynamically
        assertFalse(map.isWalkable(13.2, 2.2))
        map.setTile(13, 2, TileType.DOOR_CONTROL_OPEN)
        assertTrue(map.isWalkable(13.5, 2.5))
    }

    @Test
    fun `initial sprites include specimen, dummies, beacons, and generator parts`() {
        val map = RedlineFacilityMap()
        val sprites = map.createInitialSprites()
        assertEquals(1, sprites.count { it.kind == SpriteKind.ENTITY_MIMIC })
        assertEquals(2, sprites.count { it.kind == SpriteKind.TRANSIT_DUMMY })
        assertEquals(2, sprites.count { it.kind == SpriteKind.BEACON })
        assertEquals(1, sprites.count { it.kind == SpriteKind.PICKUP_FUSE })
        assertEquals(1, sprites.count { it.kind == SpriteKind.PICKUP_FUEL })
    }

    @Test
    fun `inspection tasks completion tracks all five audit objectives`() {
        val incomplete = InspectionTasks(
            beaconsTested = 2,
            cracksLogged = 2,
            generatorRestored = true,
            controlRoomAudited = false,
            liftAuthorized = false
        )
        assertFalse(incomplete.allCoreTasksComplete)
        assertEquals(3, incomplete.completedCount)

        val complete = incomplete.copy(controlRoomAudited = true, liftAuthorized = true)
        assertTrue(complete.allCoreTasksComplete)
        assertEquals(5, complete.completedCount)
    }
}
