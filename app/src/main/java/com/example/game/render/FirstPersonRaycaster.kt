package com.example.game.render

import android.graphics.Bitmap
import com.example.game.map.RedlineFacilityMap
import com.example.game.model.CctvChannel
import com.example.game.model.LampMode
import com.example.game.model.SpriteKind
import com.example.game.model.StalkerState
import com.example.game.model.TileType
import com.example.game.model.WorldSprite
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

class FirstPersonRaycaster(
    val width: Int = 240,
    val height: Int = 144
) {
    private val pixels = IntArray(width * height)
    private val zBuffer = DoubleArray(width)
    val bitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    private val cctvWidth = 160
    private val cctvHeight = 96
    private val cctvPixels = IntArray(cctvWidth * cctvHeight)
    private val cctvZBuffer = DoubleArray(cctvWidth)
    val cctvBitmap: Bitmap = Bitmap.createBitmap(cctvWidth, cctvHeight, Bitmap.Config.ARGB_8888)

    // 3x5 bitmap font patterns for rendering actual UV chalk digits onto walls!
    private val digitPatterns: Map<Char, IntArray> = mapOf(
        '0' to intArrayOf(0b111, 0b101, 0b101, 0b101, 0b111),
        '1' to intArrayOf(0b010, 0b110, 0b010, 0b010, 0b111),
        '2' to intArrayOf(0b111, 0b001, 0b111, 0b100, 0b111),
        '3' to intArrayOf(0b111, 0b001, 0b111, 0b001, 0b111),
        '4' to intArrayOf(0b101, 0b101, 0b111, 0b001, 0b001),
        '5' to intArrayOf(0b111, 0b100, 0b111, 0b001, 0b111),
        '6' to intArrayOf(0b111, 0b100, 0b111, 0b101, 0b111),
        '7' to intArrayOf(0b111, 0b001, 0b001, 0b010, 0b010),
        '8' to intArrayOf(0b111, 0b101, 0b111, 0b101, 0b111),
        '9' to intArrayOf(0b111, 0b101, 0b111, 0b001, 0b111)
    )

    fun renderFrame(
        map: RedlineFacilityMap,
        sprites: List<WorldSprite>,
        camX: Double,
        camY: Double,
        camAngle: Double,
        bobOffsetPx: Double,
        lampMode: LampMode,
        batteryPercent: Float,
        flashIntensity: Float,
        corridorLightsOn: Boolean,
        controlDoorPowered: Boolean,
        liftPowered: Boolean,
        liftAuthorized: Boolean,
        generatorRunning: Boolean,
        stalkerState: StalkerState,
        proximityDanger: Float,
        stareExposure: Float,
        eyelidCloseProgress: Float,
        isHidingInLocker: Boolean,
        controlCode: String,
        frameTick: Long
    ) {
        renderSceneInternal(
            targetPixels = pixels,
            targetZ = zBuffer,
            w = width,
            h = height,
            map = map,
            sprites = sprites,
            camX = camX,
            camY = camY,
            camAngle = camAngle,
            bobOffsetPx = bobOffsetPx,
            lampMode = lampMode,
            batteryPercent = batteryPercent,
            flashIntensity = flashIntensity,
            corridorLightsOn = corridorLightsOn,
            controlDoorPowered = controlDoorPowered,
            liftPowered = liftPowered,
            liftAuthorized = liftAuthorized,
            generatorRunning = generatorRunning,
            stalkerState = stalkerState,
            proximityDanger = proximityDanger,
            stareExposure = stareExposure,
            eyelidCloseProgress = eyelidCloseProgress,
            isHidingInLocker = isHidingInLocker,
            controlCode = controlCode,
            frameTick = frameTick,
            isCctv = false
        )
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    fun renderCctvFeed(
        channel: CctvChannel,
        map: RedlineFacilityMap,
        sprites: List<WorldSprite>,
        corridorLightsOn: Boolean,
        generatorRunning: Boolean,
        stalkerState: StalkerState,
        controlCode: String,
        frameTick: Long
    ) {
        val subtlePan = sin(frameTick * 0.025) * 0.14
        renderSceneInternal(
            targetPixels = cctvPixels,
            targetZ = cctvZBuffer,
            w = cctvWidth,
            h = cctvHeight,
            map = map,
            sprites = sprites,
            camX = channel.camX,
            camY = channel.camY,
            camAngle = channel.camAngle + subtlePan,
            bobOffsetPx = 0.0,
            lampMode = LampMode.OFF,
            batteryPercent = 100f,
            flashIntensity = 0f,
            corridorLightsOn = corridorLightsOn,
            controlDoorPowered = true,
            liftPowered = false,
            liftAuthorized = false,
            generatorRunning = generatorRunning,
            stalkerState = stalkerState,
            proximityDanger = 0.25f,
            stareExposure = 0f,
            eyelidCloseProgress = 0f,
            isHidingInLocker = false,
            controlCode = controlCode,
            frameTick = frameTick,
            isCctv = true
        )
        cctvBitmap.setPixels(cctvPixels, 0, cctvWidth, 0, 0, cctvWidth, cctvHeight)
    }

    private fun renderSceneInternal(
        targetPixels: IntArray,
        targetZ: DoubleArray,
        w: Int,
        h: Int,
        map: RedlineFacilityMap,
        sprites: List<WorldSprite>,
        camX: Double,
        camY: Double,
        camAngle: Double,
        bobOffsetPx: Double,
        lampMode: LampMode,
        batteryPercent: Float,
        flashIntensity: Float,
        corridorLightsOn: Boolean,
        controlDoorPowered: Boolean,
        liftPowered: Boolean,
        liftAuthorized: Boolean,
        generatorRunning: Boolean,
        stalkerState: StalkerState,
        proximityDanger: Float,
        stareExposure: Float,
        eyelidCloseProgress: Float,
        isHidingInLocker: Boolean,
        controlCode: String,
        frameTick: Long,
        isCctv: Boolean
    ) {
        val dirX = cos(camAngle)
        val dirY = sin(camAngle)
        val fov = 0.66
        val planeX = -dirY * fov
        val planeY = dirX * fov

        val lampEffective = if (batteryPercent > 0.5f) lampMode else LampMode.OFF
        val flickerVal = if (corridorLightsOn) {
            val hash = ((frameTick * 1103515245L + 12345L) ushr 16) and 0xFF
            if (hash < 18) 0.32f else if (hash < 32) 0.65f else 1.0f
        } else {
            0.0f
        }

        val horizonShift = bobOffsetPx.toInt()
        val halfH = h / 2 + horizonShift

        // 1. Floor & Ceiling gradient pass with Grate & Fluorescent Strip patterns
        for (y in 0 until h) {
            val isCeiling = y < halfH
            val p = if (isCeiling) (halfH - y).coerceAtLeast(1) else (y - halfH).coerceAtLeast(1)
            val rowDist = (0.5 * h) / p.toDouble()
            val stepX = rowDist * (2.0 * planeX) / w
            val stepY = rowDist * (2.0 * planeY) / w
            var floorX = camX + rowDist * (dirX - planeX)
            var floorY = camY + rowDist * (dirY - planeY)

            val rowDarkness = (1.0 / (1.0 + rowDist * rowDist * 0.14)).toFloat()

            for (x in 0 until w) {
                val gx = floor(floorX).toInt()
                val gy = floor(floorY).toInt()
                val tx = floorX - gx
                val ty = floorY - gy
                val tile = map.getTile(gx, gy)

                val screenRatioX = (x.toFloat() / w - 0.5f) * 2f
                val screenRatioY = (y.toFloat() / h - 0.5f) * 2f
                val beamDist = sqrt(screenRatioX * screenRatioX + screenRatioY * screenRatioY)

                val (baseR, baseG, baseB) = if (isCeiling) {
                    // Ceiling concrete + powered fluorescent strip in center of corridors
                    val inTube = tx in 0.42..0.58 && ty in 0.2..0.8 && (gx + gy) % 2 == 0
                    if (inTube && corridorLightsOn && !isCctv) {
                        val f = (210 * flickerVal).toInt()
                        Triple(f, (f * 1.05f).toInt().coerceAtMost(255), (f * 1.1f).toInt().coerceAtMost(255))
                    } else if (inTube && isCctv) {
                        Triple(165, 195, 165)
                    } else {
                        Triple(26, 30, 34)
                    }
                } else {
                    // Floor: metal grates vs wet concrete + subtle UV residue trail near South Crack
                    if (tile.isGrate) {
                        val grateBar = ((tx * 10).toInt() % 2 == 0) || ((ty * 10).toInt() % 2 == 0)
                        if (grateBar) Triple(54, 62, 68) else Triple(14, 17, 20)
                    } else {
                        val puddle = ((tx - 0.5) * (tx - 0.5) + (ty - 0.5) * (ty - 0.5)) < 0.08
                        val isUvTrail = (gx == 8 && gy in 13..15) || (gx in 14..17 && gy == 8)
                        if (isUvTrail && lampEffective == LampMode.UV && ((tx * 6).toInt() + (ty * 6).toInt()) % 2 == 0) {
                            Triple(95, 220, 255)
                        } else if (puddle) {
                            Triple(30, 38, 44)
                        } else {
                            Triple(38, 42, 46)
                        }
                    }
                }

                val litColor = applyLighting(
                    r = baseR,
                    g = baseG,
                    b = baseB,
                    dist = rowDist.toFloat(),
                    beamDist = beamDist,
                    lampMode = lampEffective,
                    flashIntensity = flashIntensity,
                    corridorLightsOn = corridorLightsOn,
                    flickerVal = flickerVal,
                    isSelfLit = isCeiling && corridorLightsOn && tx in 0.42..0.58 && ty in 0.2..0.8,
                    isCctv = isCctv,
                    proximityDanger = proximityDanger,
                    rowDarkness = rowDarkness
                )

                targetPixels[y * w + x] = litColor
                floorX += stepX
                floorY += stepY
            }
        }

        // 2. Wall DDA Raycasting pass
        for (x in 0 until w) {
            val cameraX = 2.0 * x / w - 1.0
            val rayDirX = dirX + planeX * cameraX
            val rayDirY = dirY + planeY * cameraX

            var mapX = floor(camX).toInt()
            var mapY = floor(camY).toInt()

            val deltaDistX = if (rayDirX == 0.0) 1e30 else abs(1.0 / rayDirX)
            val deltaDistY = if (rayDirY == 0.0) 1e30 else abs(1.0 / rayDirY)

            val stepX: Int
            val stepY: Int
            var sideDistX: Double
            var sideDistY: Double

            if (rayDirX < 0) {
                stepX = -1
                sideDistX = (camX - mapX) * deltaDistX
            } else {
                stepX = 1
                sideDistX = (mapX + 1.0 - camX) * deltaDistX
            }

            if (rayDirY < 0) {
                stepY = -1
                sideDistY = (camY - mapY) * deltaDistY
            } else {
                stepY = 1
                sideDistY = (mapY + 1.0 - camY) * deltaDistY
            }

            var hit = false
            var side = 0
            var hitTile = TileType.WALL_CONCRETE
            var steps = 0

            while (!hit && steps < 48) {
                steps++
                if (sideDistX < sideDistY) {
                    sideDistX += deltaDistX
                    mapX += stepX
                    side = 0
                } else {
                    sideDistY += deltaDistY
                    mapY += stepY
                    side = 1
                }
                val t = map.getTile(mapX, mapY)
                if (t.isSolid) {
                    hit = true
                    hitTile = t
                }
            }

            val perpWallDist = if (side == 0) {
                (sideDistX - deltaDistX).coerceAtLeast(0.1)
            } else {
                (sideDistY - deltaDistY).coerceAtLeast(0.1)
            }

            targetZ[x] = perpWallDist

            val lineHeight = (h / perpWallDist).toInt().coerceAtLeast(1)
            val drawStart = (-lineHeight / 2 + halfH).coerceIn(0, h - 1)
            val drawEnd = (lineHeight / 2 + halfH).coerceIn(0, h - 1)

            var wallX = if (side == 0) {
                camY + perpWallDist * rayDirY
            } else {
                camX + perpWallDist * rayDirX
            }
            wallX -= floor(wallX)

            val sideShade = if (side == 1) 0.78f else 1.0f
            val screenRatioX = (x.toFloat() / w - 0.5f) * 2f

            for (y in drawStart..drawEnd) {
                val wallY = ((y - (halfH - lineHeight / 2.0)) / lineHeight).coerceIn(0.0, 0.999)
                val screenRatioY = (y.toFloat() / h - 0.5f) * 2f
                val beamDist = sqrt(screenRatioX * screenRatioX + screenRatioY * screenRatioY)

                val sample = sampleWallTexel(
                    tile = hitTile,
                    u = wallX,
                    v = wallY,
                    lampMode = lampEffective,
                    flashIntensity = flashIntensity,
                    controlDoorPowered = controlDoorPowered,
                    liftPowered = liftPowered,
                    liftAuthorized = liftAuthorized,
                    generatorRunning = generatorRunning,
                    controlCode = controlCode,
                    frameTick = frameTick
                )

                val color = applyLighting(
                    r = (sample.r * sideShade).toInt(),
                    g = (sample.g * sideShade).toInt(),
                    b = (sample.b * sideShade).toInt(),
                    dist = perpWallDist.toFloat(),
                    beamDist = beamDist,
                    lampMode = lampEffective,
                    flashIntensity = flashIntensity,
                    corridorLightsOn = corridorLightsOn,
                    flickerVal = flickerVal,
                    isSelfLit = sample.emissive,
                    isCctv = isCctv,
                    proximityDanger = proximityDanger,
                    rowDarkness = 1f
                )
                targetPixels[y * w + x] = color
            }
        }

        // 3. Depth-sorted 3D Sprite Pass
        val sortedSprites = sprites
            .filter { it.active }
            .map { sprite ->
                val dx = sprite.x - camX
                val dy = sprite.y - camY
                sprite to (dx * dx + dy * dy)
            }
            .sortedByDescending { it.second }

        val invDet = 1.0 / (planeX * dirY - dirX * planeY)

        for ((sprite, distSq) in sortedSprites) {
            if (distSq < 0.04) continue
            val sx = sprite.x - camX
            val sy = sprite.y - camY

            val transformX = invDet * (dirY * sx - dirX * sy)
            val transformY = invDet * (-planeY * sx + planeX * sy)
            if (transformY <= 0.12) continue

            val spriteScreenX = ((w / 2.0) * (1.0 + transformX / transformY)).toInt()
            val spriteScale = when (sprite.kind) {
                SpriteKind.ENTITY_MIMIC -> 0.96
                SpriteKind.TRANSIT_DUMMY -> 0.88
                SpriteKind.BEACON -> 0.45
                SpriteKind.PICKUP_FUEL, SpriteKind.PICKUP_FUSE -> 0.34
            }
            val spriteHeight = abs((h / transformY) * spriteScale).toInt().coerceAtLeast(1)
            val spriteWidth = when (sprite.kind) {
                SpriteKind.ENTITY_MIMIC, SpriteKind.TRANSIT_DUMMY -> (spriteHeight * 0.48).toInt().coerceAtLeast(1)
                else -> (spriteHeight * 0.72).toInt().coerceAtLeast(1)
            }

            val vOffset = when (sprite.kind) {
                SpriteKind.BEACON -> -(h * 0.08 / transformY).toInt()
                SpriteKind.PICKUP_FUEL, SpriteKind.PICKUP_FUSE -> (h * 0.25 / transformY).toInt()
                else -> (h * 0.04 / transformY).toInt()
            }

            val drawStartY = (-spriteHeight / 2 + halfH + vOffset).coerceIn(0, h - 1)
            val drawEndY = (spriteHeight / 2 + halfH + vOffset).coerceIn(0, h - 1)
            val drawStartX = (-spriteWidth / 2 + spriteScreenX).coerceIn(0, w - 1)
            val drawEndX = (spriteWidth / 2 + spriteScreenX).coerceIn(0, w - 1)

            val dist = sqrt(distSq).toFloat()

            for (stripe in drawStartX..drawEndX) {
                if (transformY >= targetZ[stripe]) continue
                val u = (stripe - (-spriteWidth / 2.0 + spriteScreenX)) / spriteWidth
                if (u !in 0.0..1.0) continue

                val screenRatioX = (stripe.toFloat() / w - 0.5f) * 2f

                for (y in drawStartY..drawEndY) {
                    val v = (y - (-spriteHeight / 2.0 + halfH + vOffset)) / spriteHeight
                    if (v !in 0.0..1.0) continue

                    val texel = sampleSpriteTexel(sprite, u, v, stalkerState, frameTick) ?: continue
                    val screenRatioY = (y.toFloat() / h - 0.5f) * 2f
                    val beamDist = sqrt(screenRatioX * screenRatioX + screenRatioY * screenRatioY)

                    targetPixels[y * w + stripe] = applyLighting(
                        r = texel.r,
                        g = texel.g,
                        b = texel.b,
                        dist = dist,
                        beamDist = beamDist,
                        lampMode = lampEffective,
                        flashIntensity = flashIntensity,
                        corridorLightsOn = corridorLightsOn,
                        flickerVal = flickerVal,
                        isSelfLit = texel.emissive,
                        isCctv = isCctv,
                        proximityDanger = proximityDanger,
                        rowDarkness = 1f
                    )
                }
            }
        }

        // 4. Post-process: VHS Scanlines, Tracking Glitch, Locker Slats, & Eyelid Blink
        applyVhsPostProcess(
            targetPixels = targetPixels,
            w = w,
            h = h,
            isCctv = isCctv,
            proximityDanger = proximityDanger,
            stareExposure = stareExposure,
            eyelidCloseProgress = eyelidCloseProgress,
            isHidingInLocker = isHidingInLocker,
            frameTick = frameTick
        )
    }

    private data class Texel(val r: Int, val g: Int, val b: Int, val emissive: Boolean = false)

    private fun sampleWallTexel(
        tile: TileType,
        u: Double,
        v: Double,
        lampMode: LampMode,
        flashIntensity: Float,
        controlDoorPowered: Boolean,
        liftPowered: Boolean,
        liftAuthorized: Boolean,
        generatorRunning: Boolean,
        controlCode: String,
        frameTick: Long
    ): Texel {
        val px = (u * 32).toInt().coerceIn(0, 31)
        val py = (v * 32).toInt().coerceIn(0, 31)
        val noise = (((px * 73856093) xor (py * 19349663)) and 15) - 8

        return when (tile) {
            TileType.WALL_CONCRETE -> {
                val seam = py == 15 || px == 0
                val base = if (seam) 46 else 72 + noise
                Texel(base, base + 4, base + 7)
            }
            TileType.WALL_SUBWAY_TILE -> {
                val grout = (px % 8 == 0) || (py % 4 == 0)
                val grime = if (py > 24) -16 else 0
                val base = (if (grout) 42 else 98 + noise / 2) + grime
                Texel(base.coerceIn(10, 255), (base + 6).coerceIn(10, 255), (base + 8).coerceIn(10, 255))
            }
            TileType.WALL_HAZARD -> {
                if (py in 22..26) {
                    val stripe = ((px + py) / 4) % 2 == 0
                    if (stripe) Texel(185, 130, 25) else Texel(28, 30, 34)
                } else {
                    val base = 66 + noise
                    Texel(base, base + 3, base + 6)
                }
            }
            TileType.WALL_UV_CLUE_A, TileType.WALL_UV_CLUE_B -> {
                val digits = if (tile == TileType.WALL_UV_CLUE_A) controlCode.take(2) else controlCode.drop(2).take(2)
                val isUvRevealed = lampMode == LampMode.UV || flashIntensity > 0.35f
                if (isUvRevealed && isDigitPixel(digits, px, py)) {
                    Texel(170, 235, 255, emissive = true)
                } else if (isUvRevealed && py in 10..20 && px in 6..26 && ((px + py) % 7 == 0)) {
                    Texel(115, 70, 210, emissive = true)
                } else {
                    val base = 70 + noise
                    Texel(base, base + 4, base + 7)
                }
            }
            TileType.WALL_CRACK_SOUTH, TileType.WALL_CRACK_EAST -> {
                val crackCenter = 16 + ((py - 16) * (if (py % 4 < 2) 1 else -1)) / 2
                val isCrack = py in 5..29 && abs(px - crackCenter) <= 1
                if (isCrack) {
                    if (lampMode == LampMode.UV) Texel(160, 95, 255, emissive = true)
                    else Texel(14, 14, 18)
                } else {
                    val base = 76 + noise
                    Texel(base, base + 3, base + 5)
                }
            }
            TileType.WALL_CRT_DESK -> {
                // CRT monitor framed on dark desk wall
                if (px in 8..23 && py in 8..20) {
                    if (px == 8 || px == 23 || py == 8 || py == 20) {
                        Texel(42, 48, 52)
                    } else {
                        val scan = (py + (frameTick / 3).toInt()) % 3 == 0
                        val wave = py == 14 + (sin((px + frameTick * 0.4) * 0.5) * 2.2).toInt()
                        if (wave) Texel(110, 255, 150, emissive = true)
                        else if (scan) Texel(25, 85, 45, emissive = true)
                        else Texel(18, 55, 32, emissive = true)
                    }
                } else if (py > 21) {
                    Texel(58, 48, 40) // Metal desk edge
                } else {
                    Texel(65 + noise, 70 + noise, 74 + noise)
                }
            }
            TileType.WALL_LOCKER -> {
                val frame = px < 3 || px > 28 || py < 2 || py > 30
                val vent = px in 10..21 && py in 5..9 && py % 2 == 0
                val handle = px in 23..25 && py in 14..18
                when {
                    frame -> Texel(35, 40, 44)
                    vent -> Texel(12, 14, 16)
                    handle -> Texel(180, 185, 190)
                    else -> Texel(58 + noise / 2, 68 + noise / 2, 74 + noise / 2)
                }
            }
            TileType.WALL_BREAKER_BOX -> {
                if (px in 7..24 && py in 6..25) {
                    val border = px == 7 || px == 24 || py == 6 || py == 25
                    val led = px in 10..12 && py in 9..11
                    val switchRow = px in 11..20 && (py == 15 || py == 19 || py == 22)
                    when {
                        border -> Texel(180, 140, 35)
                        led -> Texel(90, 245, 130, emissive = true)
                        switchRow -> Texel(210, 60, 50)
                        else -> Texel(40, 46, 52)
                    }
                } else {
                    Texel(70 + noise, 74 + noise, 78 + noise)
                }
            }
            TileType.WALL_GENERATOR -> {
                if (px in 4..27 && py in 8..28) {
                    val piston = (px in 8..23 && py in 12..22 && ((px + (if (generatorRunning) (frameTick / 2).toInt() else 0)) % 4 == 0))
                    val led = px in 22..24 && py in 10..12
                    when {
                        led && generatorRunning -> Texel(85, 255, 125, emissive = true)
                        led -> Texel(235, 55, 55, emissive = true)
                        piston -> Texel(130, 110, 65)
                        else -> Texel(52 + noise, 56 + noise, 60 + noise)
                    }
                } else {
                    Texel(62 + noise, 64 + noise, 68 + noise)
                }
            }
            TileType.DOOR_CONTROL_LOCKED -> {
                val frame = px < 3 || px > 28 || py < 2
                val keypad = px in 22..26 && py in 13..18
                val statusLed = px in 23..25 && py in 10..11
                when {
                    statusLed && controlDoorPowered -> Texel(250, 180, 45, emissive = true)
                    statusLed -> Texel(230, 45, 45, emissive = true)
                    keypad -> Texel(130, 145, 155)
                    frame -> Texel(44, 48, 52)
                    else -> Texel(64 + noise / 2, 72 + noise / 2, 78 + noise / 2)
                }
            }
            TileType.WALL_MASTER_CONSOLE -> {
                if (px in 5..26 && py in 10..26) {
                    val led = px in 8..11 && py in 13..15
                    val bar = px in 14..23 && py in 13..16 && ((px + (frameTick / 4).toInt()) % 3 != 0)
                    when {
                        led -> Texel(240, 65, 55, emissive = true)
                        bar -> Texel(95, 235, 145, emissive = true)
                        else -> Texel(38, 44, 48)
                    }
                } else {
                    Texel(68 + noise, 72 + noise, 76 + noise)
                }
            }
            TileType.DOOR_LIFT_SEALED -> {
                val seam = px == 15 || px == 16
                val gateBar = (px % 4 == 0) && py in 4..28
                val liftLed = px in 14..17 && py in 4..6
                when {
                    liftLed && liftPowered && liftAuthorized -> Texel(85, 255, 140, emissive = true)
                    liftLed -> Texel(245, 50, 50, emissive = true)
                    seam -> Texel(20, 22, 24)
                    gateBar -> Texel(90, 96, 102)
                    else -> Texel(48 + noise / 2, 52 + noise / 2, 58 + noise / 2)
                }
            }
            else -> Texel(70, 74, 78)
        }
    }

    private fun isDigitPixel(twoDigits: String, px: Int, py: Int): Boolean {
        if (twoDigits.length < 2) return false
        // Render 2 digits centered across px=8..23, py=11..20 (each pixel 2x2)
        val d1 = digitPatterns[twoDigits[0]] ?: return false
        val d2 = digitPatterns[twoDigits[1]] ?: return false
        val row = (py - 11) / 2
        if (row !in 0..4 || py < 11) return false

        if (px in 8..13) {
            val col = (px - 8) / 2
            return ((d1[row] shr (2 - col)) and 1) == 1
        }
        if (px in 18..23) {
            val col = (px - 18) / 2
            return ((d2[row] shr (2 - col)) and 1) == 1
        }
        return false
    }

    private fun sampleSpriteTexel(
        sprite: WorldSprite,
        u: Double,
        v: Double,
        stalkerState: StalkerState,
        frameTick: Long
    ): Texel? {
        return when (sprite.kind) {
            SpriteKind.ENTITY_MIMIC -> {
                val twitch = if (stalkerState == StalkerState.STUNNED || stalkerState == StalkerState.HUNTING) {
                    sin(frameTick * 0.9 + v * 12.0) * 0.08
                } else 0.0
                val su = u + twitch
                // Silhouette: elongated gaunt head, thin neck, hunched shoulders, long arms
                val inHead = (su - 0.5) * (su - 0.5) / 0.028 + (v - 0.16) * (v - 0.16) / 0.015 < 1.0
                val inTorso = v in 0.25..0.62 && abs(su - 0.5) < (0.28 - (v - 0.25) * 0.35)
                val inLegs = v in 0.62..0.98 && (abs(su - 0.38) < 0.08 || abs(su - 0.62) < 0.08)
                val inArms = v in 0.28..0.78 && (abs(su - 0.18) < 0.06 || abs(su - 0.82) < 0.06)

                if (!inHead && !inTorso && !inLegs && !inArms) return null

                // Glowing twin eyes on face
                val leftEye = abs(su - 0.43) < 0.035 && abs(v - 0.15) < 0.025
                val rightEye = abs(su - 0.57) < 0.035 && abs(v - 0.15) < 0.025
                if (leftEye || rightEye) {
                    val eyeFlicker = if (stalkerState == StalkerState.STUNNED) 90 else 255
                    return Texel(eyeFlicker, 35, 35, emissive = true)
                }

                // Pale cracked mannequin skull & dark tattered suit
                if (inHead) Texel(168, 162, 152) else Texel(34, 30, 32)
            }
            SpriteKind.TRANSIT_DUMMY -> {
                val inHead = (u - 0.5) * (u - 0.5) / 0.025 + (v - 0.17) * (v - 0.17) / 0.014 < 1.0
                val inTorso = v in 0.26..0.60 && abs(u - 0.5) < 0.22
                val inLegs = v in 0.60..0.98 && (abs(u - 0.40) < 0.07 || abs(u - 0.60) < 0.07)
                if (!inHead && !inTorso && !inLegs) return null
                if (inHead) Texel(130, 126, 120) else if (v in 0.30..0.46) Texel(170, 95, 35) else Texel(58, 62, 66)
            }
            SpriteKind.BEACON -> {
                val inStand = v in 0.45..0.95 && abs(u - 0.5) < 0.16
                val inLamp = v in 0.15..0.45 && abs(u - 0.5) < 0.24
                if (!inStand && !inLamp) return null
                if (inLamp) {
                    if (sprite.activated) {
                        val pulse = (frameTick / 8) % 2 == 0L
                        if (pulse) Texel(90, 255, 145, emissive = true) else Texel(45, 140, 80, emissive = true)
                    } else {
                        val pulse = (frameTick / 16) % 2 == 0L
                        if (pulse) Texel(255, 55, 50, emissive = true) else Texel(130, 25, 25, emissive = true)
                    }
                } else {
                    Texel(95, 100, 108)
                }
            }
            SpriteKind.PICKUP_FUEL -> {
                val inCan = v in 0.25..0.95 && u in 0.20..0.80
                if (!inCan) return null
                val stripe = v in 0.50..0.60
                if (stripe) Texel(235, 185, 45, emissive = true) else Texel(175, 42, 38)
            }
            SpriteKind.PICKUP_FUSE -> {
                val inBox = v in 0.35..0.90 && u in 0.22..0.78
                if (!inBox) return null
                val glow = v in 0.48..0.65 && u in 0.38..0.62
                if (glow) Texel(95, 235, 255, emissive = true) else Texel(115, 122, 130)
            }
        }
    }

    private fun applyLighting(
        r: Int,
        g: Int,
        b: Int,
        dist: Float,
        beamDist: Float,
        lampMode: LampMode,
        flashIntensity: Float,
        corridorLightsOn: Boolean,
        flickerVal: Float,
        isSelfLit: Boolean,
        isCctv: Boolean,
        proximityDanger: Float,
        rowDarkness: Float
    ): Int {
        if (isCctv) {
            val luma = ((r * 0.3f + g * 0.59f + b * 0.11f) * (1.0f / (1.0f + dist * 0.18f))).coerceIn(8f, 255f)
            val cg = (luma * 1.15f).toInt().coerceIn(0, 255)
            val cr = (luma * 0.38f).toInt().coerceIn(0, 255)
            val cb = (luma * 0.42f).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (cr shl 16) or (cg shl 8) or cb
        }

        if (isSelfLit) {
            val glowDist = (1.0f / (1.0f + dist * 0.08f)).coerceIn(0.35f, 1.0f)
            val rr = (r * glowDist).toInt().coerceIn(0, 255)
            val gg = (g * glowDist).toInt().coerceIn(0, 255)
            val bb = (b * glowDist).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
        }

        val ambientBase = if (corridorLightsOn) 0.26f * flickerVal else 0.06f
        val distAtten = (1.0f / (1.0f + dist * dist * 0.11f)) * rowDarkness
        var lightR = ambientBase * distAtten
        var lightG = ambientBase * distAtten
        var lightB = ambientBase * distAtten

        // Emergency red wash when proximity danger spikes or lights are cut
        if (!corridorLightsOn || proximityDanger > 0.35f) {
            lightR += 0.05f * distAtten
        }

        when (lampMode) {
            LampMode.WORK -> {
                val cone = (1.0f - (beamDist / 0.85f)).coerceIn(0f, 1f)
                val spot = cone * cone * (1.0f / (1.0f + dist * dist * 0.055f)) * 1.25f
                lightR += spot * 1.05f
                lightG += spot * 1.00f
                lightB += spot * 0.90f
            }
            LampMode.UV -> {
                val cone = (1.0f - (beamDist / 0.78f)).coerceIn(0f, 1f)
                val spot = cone * cone * (1.0f / (1.0f + dist * dist * 0.07f)) * 1.1f
                lightR += spot * 0.55f
                lightG += spot * 0.28f
                lightB += spot * 1.35f
            }
            LampMode.OFF -> {
                // Faint immediate dark-adaptation glow at <1.4m
                val close = (1.0f - dist / 2.2f).coerceIn(0f, 1f)
                lightR += close * 0.10f
                lightG += close * 0.11f
                lightB += close * 0.13f
            }
        }

        if (flashIntensity > 0.01f) {
            val f = flashIntensity * (1.0f / (1.0f + dist * 0.08f)) * 1.7f
            lightR += f
            lightG += f
            lightB += f
        }

        val outR = (r * lightR).toInt().coerceIn(0, 255)
        val outG = (g * lightG).toInt().coerceIn(0, 255)
        val outB = (b * lightB).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
    }

    private fun applyVhsPostProcess(
        targetPixels: IntArray,
        w: Int,
        h: Int,
        isCctv: Boolean,
        proximityDanger: Float,
        stareExposure: Float,
        eyelidCloseProgress: Float,
        isHidingInLocker: Boolean,
        frameTick: Long
    ) {
        val glitchLevel = (proximityDanger * 0.7f + stareExposure * 0.8f).coerceIn(0f, 1f)
        val tearBandY = ((frameTick * 5) % h).toInt()

        for (y in 0 until h) {
            val isScanline = (y and 1) == 0
            val scanMul = if (isScanline) (if (isCctv) 0.76f else 0.88f) else 1.0f

            // Eyelid close effect (black curtains closing top/bottom)
            val normY = abs(y.toFloat() / h - 0.5f) * 2f
            if (!isCctv && eyelidCloseProgress > 0.02f && normY > (1.0f - eyelidCloseProgress)) {
                val rowStart = y * w
                for (x in 0 until w) {
                    targetPixels[rowStart + x] = 0xFF040507.toInt()
                }
                continue
            }

            // Hiding inside locker slats
            if (!isCctv && isHidingInLocker) {
                val rowStart = y * w
                for (x in 0 until w) {
                    val inSlit = (y in (h / 3)..(2 * h / 3)) && (x in (w / 4)..(3 * w / 4)) && ((x % 14) in 3..9)
                    if (!inSlit) {
                        targetPixels[rowStart + x] = 0xFF060709.toInt()
                    }
                }
                continue
            }

            val tearOffset = if (glitchLevel > 0.15f && abs(y - tearBandY) < 4) {
                ((sin(frameTick * 1.7 + y) * 10f * glitchLevel).toInt())
            } else 0

            val rowStart = y * w
            for (x in 0 until w) {
                val srcX = (x + tearOffset).coerceIn(0, w - 1)
                val c = targetPixels[rowStart + srcX]
                var r = (c ushr 16) and 0xFF
                var g = (c ushr 8) and 0xFF
                var b = c and 0xFF

                if (scanMul < 0.99f) {
                    r = (r * scanMul).toInt()
                    g = (g * scanMul).toInt()
                    b = (b * scanMul).toInt()
                }

                // Subtle VHS grain / static snow when entity is near
                if (glitchLevel > 0.12f || isCctv) {
                    val grainHash = (((x * 374761393) + (y * 668265263) + (frameTick.toInt() * 1442695041)) ushr 24) and 0xFF
                    if (grainHash < (glitchLevel * 48f + (if (isCctv) 14f else 4f)).toInt()) {
                        val snow = (grainHash * 2).coerceIn(20, 180)
                        r = ((r + snow) / 2).coerceAtMost(255)
                        g = ((g + snow) / 2).coerceAtMost(255)
                        b = ((b + snow) / 2).coerceAtMost(255)
                    }
                }

                // Subtle edge vignette
                val edgeDist = abs(x.toFloat() / w - 0.5f) * 1.2f + normY * 0.6f
                if (edgeDist > 0.95f) {
                    val vig = (1.0f - (edgeDist - 0.95f) * 0.55f).coerceIn(0.35f, 1.0f)
                    r = (r * vig).toInt()
                    g = (g * vig).toInt()
                    b = (b * vig).toInt()
                }

                targetPixels[rowStart + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }
}
