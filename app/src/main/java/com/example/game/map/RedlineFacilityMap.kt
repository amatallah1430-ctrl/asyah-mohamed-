package com.example.game.map

import com.example.game.model.SpriteKind
import com.example.game.model.TileType
import com.example.game.model.WorldSprite

class RedlineFacilityMap {
    val width: Int = 20
    val height: Int = 18

    private val grid: Array<Array<TileType>> = Array(height) { Array(width) { TileType.WALL_CONCRETE } }

    // Patrol loop waypoints for Specimen-04
    val patrolWaypoints: List<Pair<Double, Double>> = listOf(
        10.5 to 2.5,   // North corridor
        15.5 to 7.5,   // East maintenance
        15.5 to 14.5,  // Generator bay
        8.5 to 14.5,   // South tunnel
        3.5 to 13.5,   // South-west grate
        3.5 to 7.5,    // West loop grate
        7.5 to 3.0     // North-west junction
    )

    val lockerReturnSpots: Map<Pair<Int, Int>, Triple<Double, Double, Double>> = mapOf(
        (1 to 4) to Triple(2.5, 4.5, 0.0),
        (1 to 12) to Triple(2.5, 12.5, 0.0),
        (18 to 6) to Triple(17.5, 6.5, Math.PI)
    )

    init {
        buildBaseLayout()
    }

    fun resetDynamicTiles() {
        buildBaseLayout()
    }

    private fun buildBaseLayout() {
        for (y in 0 until height) {
            for (x in 0 until width) {
                grid[y][x] = TileType.WALL_CONCRETE
            }
        }

        // Carve Security Booth & North Lift Vestibule (x=2..4, y=1..4)
        carveRect(2, 1, 4, 4, TileType.EMPTY)
        // North corridor (x=5..12, y=2..3)
        carveRect(5, 2, 12, 3, TileType.EMPTY)
        // Metal grates in North corridor
        setTile(7, 2, TileType.GRATE)
        setTile(8, 2, TileType.GRATE)
        setTile(7, 3, TileType.GRATE)
        setTile(8, 3, TileType.GRATE)

        // West Corridor Loop (x=2..4, y=5..15)
        carveRect(2, 5, 4, 15, TileType.EMPTY)
        for (y in 7..12) {
            setTile(3, y, TileType.GRATE)
        }

        // South Tunnel (x=5..12, y=13..15)
        carveRect(5, 13, 12, 15, TileType.EMPTY)
        setTile(8, 14, TileType.GRATE)
        setTile(9, 14, TileType.GRATE)

        // Central cross-passage for looping / breaking line of sight (x=5..12, y=8..9)
        carveRect(5, 8, 13, 9, TileType.EMPTY)
        // Mid-pillar room feel: carve x=8..9, y=4..12
        carveRect(8, 4, 9, 12, TileType.EMPTY)

        // East Maintenance Corridor (x=14..17, y=5..10)
        carveRect(14, 5, 17, 10, TileType.EMPTY)
        setTile(15, 7, TileType.GRATE)
        setTile(15, 8, TileType.GRATE)

        // Generator Room (x=13..17, y=11..15)
        carveRect(13, 11, 17, 15, TileType.EMPTY)
        setTile(15, 13, TileType.GRATE)
        setTile(16, 13, TileType.GRATE)

        // Control Room Interior (x=14..17, y=1..4)
        carveRect(14, 1, 17, 4, TileType.EMPTY)

        // Walls & Architectural Texture Variation
        for (x in 1 until 19) {
            if (grid[0][x].isSolid) grid[0][x] = TileType.WALL_SUBWAY_TILE
            if (grid[16][x].isSolid) grid[16][x] = TileType.WALL_SUBWAY_TILE
        }
        // Central island hazard trim
        for (y in 4..12) {
            if (grid[y][5].isSolid) grid[y][5] = TileType.WALL_HAZARD
            if (grid[y][13].isSolid) grid[y][13] = TileType.WALL_HAZARD
        }

        // Functional Interactive Walls & Doors
        setTile(2, 0, TileType.DOOR_LIFT_SEALED)      // Extraction Lift Gate
        setTile(1, 2, TileType.WALL_CRT_DESK)         // Security Booth CRT Monitor
        setTile(1, 4, TileType.WALL_LOCKER)           // Security Booth Locker
        setTile(1, 12, TileType.WALL_LOCKER)          // West Loop Locker
        setTile(18, 6, TileType.WALL_LOCKER)          // East Maintenance Locker

        setTile(5, 11, TileType.WALL_UV_CLUE_A)       // UV Clue 1 (digits 1-2)
        setTile(13, 7, TileType.WALL_UV_CLUE_B)       // UV Clue 2 (digits 3-4)

        setTile(8, 16, TileType.WALL_CRACK_SOUTH)     // Structural Crack #1
        setTile(18, 8, TileType.WALL_CRACK_EAST)      // Structural Crack #2

        setTile(11, 12, TileType.WALL_BREAKER_BOX)    // Junction Breaker Panel
        setTile(18, 14, TileType.WALL_GENERATOR)      // Diesel Generator

        setTile(13, 2, TileType.DOOR_CONTROL_LOCKED)  // Control Room Keypad Door
        setTile(13, 3, TileType.WALL_HAZARD)          // Seal second tile of control wall
        setTile(18, 2, TileType.WALL_MASTER_CONSOLE)  // Master Safety Interlock Console
    }

    private fun carveRect(x1: Int, y1: Int, x2: Int, y2: Int, tile: TileType) {
        for (y in y1..y2) {
            for (x in x1..x2) {
                if (x in 1 until width - 1 && y in 1 until height - 1) {
                    grid[y][x] = tile
                }
            }
        }
    }

    fun getTile(x: Int, y: Int): TileType {
        if (x !in 0 until width || y !in 0 until height) return TileType.WALL_CONCRETE
        return grid[y][x]
    }

    fun setTile(x: Int, y: Int, type: TileType) {
        if (x in 0 until width && y in 0 until height) {
            grid[y][x] = type
        }
    }

    fun isWalkable(x: Double, y: Double, radius: Double = 0.24): Boolean {
        val offsets = listOf(
            -radius to -radius,
            radius to -radius,
            -radius to radius,
            radius to radius
        )
        for ((ox, oy) in offsets) {
            val gx = (x + ox).toInt()
            val gy = (y + oy).toInt()
            if (getTile(gx, gy).isSolid) return false
        }
        return true
    }

    fun hasLineOfSight(x1: Double, y1: Double, x2: Double, y2: Double): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val dist = kotlin.math.hypot(dx, dy)
        if (dist < 0.05) return true
        val steps = (dist / 0.15).toInt().coerceAtLeast(1)
        val sx = dx / steps
        val sy = dy / steps
        for (i in 1 until steps) {
            val cx = x1 + sx * i
            val cy = y1 + sy * i
            if (getTile(cx.toInt(), cy.toInt()).isSolid) return false
        }
        return true
    }

    fun createInitialSprites(): MutableList<WorldSprite> {
        return mutableListOf(
            // Specimen-04 ("The Witness / Mimic") starts far in South-East / East Loop
            WorldSprite(
                id = "specimen_04",
                kind = SpriteKind.ENTITY_MIMIC,
                x = 15.5,
                y = 14.5,
                active = true,
                label = "SPECIMEN-04"
            ),
            // Two eerie Transit Safety Dummies that subtly reposition when out of sight
            WorldSprite(
                id = "dummy_north",
                kind = SpriteKind.TRANSIT_DUMMY,
                x = 9.5,
                y = 3.5,
                active = true,
                label = "SAFETY TEST MANNEQUIN"
            ),
            WorldSprite(
                id = "dummy_west",
                kind = SpriteKind.TRANSIT_DUMMY,
                x = 2.4,
                y = 11.5,
                active = true,
                label = "SAFETY TEST MANNEQUIN"
            ),
            // Emergency Beacons
            WorldSprite(
                id = "beacon_west",
                kind = SpriteKind.BEACON,
                x = 2.4,
                y = 8.5,
                active = true,
                activated = false,
                label = "WEST LOOP BEACON"
            ),
            WorldSprite(
                id = "beacon_gen",
                kind = SpriteKind.BEACON,
                x = 14.0,
                y = 15.2,
                active = true,
                activated = false,
                label = "GENERATOR BAY BEACON"
            ),
            // Pickups
            WorldSprite(
                id = "pickup_fuse",
                kind = SpriteKind.PICKUP_FUSE,
                x = 4.2,
                y = 15.2,
                active = true,
                label = "80A CERAMIC FUSE"
            ),
            WorldSprite(
                id = "pickup_fuel",
                kind = SpriteKind.PICKUP_FUEL,
                x = 16.5,
                y = 6.5,
                active = true,
                label = "DIESEL CANISTER"
            )
        )
    }
}
