package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.*

class RaycasterEngine {

    companion object {
        // High visibility cyberpunk palette for a beautiful prototype aesthetic
        val COLOR_CEILING = Color(0xFF0F0A1A)
        val COLOR_FLOOR = Color(0xFF131722)
        
        // Neon-styled walls
        val WALL_1_LIGHT = Color(0xFF1E3A8A) // Dark blue steel
        val WALL_1_DARK = Color(0xFF172554)
        
        val WALL_2_LIGHT = Color(0xFFDB2777) // Magenta pink neon
        val WALL_2_DARK = Color(0xFF9D174D)
        
        val WALL_3_LIGHT = Color(0xFFD97706) // Warning Orange
        val WALL_3_DARK = Color(0xFF92400E)
        
        val WALL_4_LIGHT = Color(0xFF059669) // Electric Green
        val WALL_4_DARK = Color(0xFF065F46)
        
        val COLOR_GRID_LINE = Color(0x3300FFFF) // Cyberpunk scan grids
    }

    // Call of Duty Style Head Bobbing and ADS (Aim Down Sights) zoom offsets
    fun render3DWorld(
        scope: DrawScope,
        player: PlayerState,
        enemies: List<Enemy>,
        isAds: Boolean,
        activeGlitch: Boolean
    ) {
        val width = scope.size.width
        val height = scope.size.height
        
        // Zoom factor in ADS mode (narrower FOV, walls look taller / closer)
        val adsMultiplier = if (isAds) 1.5f else 1.0f
        
        // Draw deep atmosphere gradient for ceiling & floor
        scope.drawRect(
            color = COLOR_CEILING,
            topLeft = Offset(0f, 0f),
            size = Size(width, height / 2)
        )
        // Cyberpunk Ceiling Tech Scanlines
        for (y in 0..(height / 2).toInt() step 24) {
            val alpha = (1.0f - (y.toFloat() / (height / 2f))).coerceIn(0f, 1f) * 0.15f
            scope.drawLine(
                color = Color.Cyan.copy(alpha = alpha),
                start = Offset(0f, y.toFloat()),
                end = Offset(width, y.toFloat()),
                strokeWidth = 1f
            )
        }

        scope.drawRect(
            color = COLOR_FLOOR,
            topLeft = Offset(0f, height / 2),
            size = Size(width, height / 2)
        )
        // Floor perspective grid lines
        for (y in (height / 2).toInt()..height.toInt() step 20) {
            val alpha = ((y.toFloat() - (height / 2f)) / (height / 2f)).coerceIn(0f, 1f) * 0.18f
            scope.drawLine(
                color = Color(0xFF00FFCC).copy(alpha = alpha),
                start = Offset(0f, y.toFloat()),
                end = Offset(width, y.toFloat()),
                strokeWidth = 1f
            )
        }

        // Raycasting execution. We use a column count of 120 for outstanding Android performance
        val numCols = 120
        val colWidth = width / numCols
        val depthBuffer = DoubleArray(numCols)

        // Calculate pitch (cameraRecoilPitch tilts the look vertically)
        val eyeOffset = player.verticalHeight * 300f // jump/crouch visual camera height change
        val vertScreenCenter = height / 2f + eyeOffset + (player.cameraRecoilPitch * 500f)

        for (i in 0 until numCols) {
            val cameraX = 2.0 * i / numCols - 1.0
            
            // Adjust Ray dir. ADS tightens camera plane (lower FOV)
            val rayDirX = player.dirX + (player.planeX * cameraX) / adsMultiplier
            val rayDirY = player.dirY + (player.planeY * cameraX) / adsMultiplier

            var mapX = player.posX.toInt()
            var mapY = player.posY.toInt()

            var sideDistX: Double
            var sideDistY: Double

            // Length of ray from one x or y-side to next x or y-side
            val deltaDistX = if (rayDirX == 0.0) Double.MAX_VALUE else abs(1.0 / rayDirX)
            val deltaDistY = if (rayDirY == 0.0) Double.MAX_VALUE else abs(1.0 / rayDirY)
            var perpWallDist: Double

            var stepX: Int
            var stepY: Int

            var hit = 0
            var side = 0 // 0 for vertical side, 1 for horizontal side

            if (rayDirX < 0) {
                stepX = -1
                sideDistX = (player.posX - mapX) * deltaDistX
            } else {
                stepX = 1
                sideDistX = (mapX + 1.0 - player.posX) * deltaDistX
            }
            if (rayDirY < 0) {
                stepY = -1
                sideDistY = (player.posY - mapY) * deltaDistY
            } else {
                stepY = 1
                sideDistY = (mapY + 1.0 - player.posY) * deltaDistY
            }

            // Perform DDA
            var iterationCount = 0
            while (hit == 0 && iterationCount < 40) {
                iterationCount++
                if (sideDistX < sideDistY) {
                    sideDistX += deltaDistX
                    mapX += stepX
                    side = 0
                } else {
                    sideDistY += deltaDistY
                    mapY += stepY
                    side = 1
                }
                
                // Bounds check
                if (mapX < 0 || mapX >= GameMap.width || mapY < 0 || mapY >= GameMap.height) {
                    break
                }
                
                val cell = GameMap.GRID[mapY][mapX]
                if (cell > 0) {
                    hit = cell
                }
            }

            if (side == 0) {
                perpWallDist = (mapX - player.posX + (1 - stepX) / 2.0) / rayDirX
            } else {
                perpWallDist = (mapY - player.posY + (1 - stepY) / 2.0) / rayDirY
            }

            // Protect against zero distance division
            if (perpWallDist <= 0.05) perpWallDist = 0.05
            depthBuffer[i] = perpWallDist

            // Calculate wall segment bounds (height and screen coords)
            val lineHeight = ((height / perpWallDist) * adsMultiplier).toFloat()
            var drawStart = vertScreenCenter - lineHeight / 2
            var drawEnd = vertScreenCenter + lineHeight / 2

            // Grab the corresponding base wall color
            val wallColor = when (hit) {
                2 -> if (side == 0) WALL_2_LIGHT else WALL_2_DARK
                3 -> if (side == 0) WALL_3_LIGHT else WALL_3_DARK
                4 -> if (side == 0) WALL_4_LIGHT else WALL_4_DARK
                else -> if (side == 0) WALL_1_LIGHT else WALL_1_DARK
            }

            // Adjust colors on active damage/glitch status
            val finalWallColor = if (activeGlitch) {
                // High contrast color swaps for simulated DVR interference
                if (i % 6 == 0) Color.White else wallColor.copy(alpha = 0.3f)
            } else {
                wallColor
            }

            // Draw wall column rect slice
            scope.drawRect(
                color = finalWallColor,
                topLeft = Offset(i * colWidth, drawStart),
                size = Size(colWidth + 1f, drawEnd - drawStart)
            )

            // Neon horizontal trim overlays details!
            if (perpWallDist < 9.0 && !activeGlitch) {
                val trimHeight = lineHeight * 0.06f
                val trimColor = when (hit) {
                    2 -> Color(0xFF00FFFF) // cyan glow on magenta
                    3 -> Color.White
                    4 -> Color(0xFFFFFF00) // yellow neon glow
                    else -> Color(0xFF00FFCC)
                }
                
                // Draw decorative borders on top/bottom of panels
                scope.drawRect(
                    color = trimColor.copy(alpha = (1.0f - (perpWallDist.toFloat() / 9f)).coerceIn(0f, 1f)),
                    topLeft = Offset(i * colWidth, drawStart),
                    size = Size(colWidth + 1f, trimHeight.coerceAtLeast(1f))
                )
                scope.drawRect(
                    color = trimColor.copy(alpha = (1.0f - (perpWallDist.toFloat() / 9f)).coerceIn(0f, 1f)),
                    topLeft = Offset(i * colWidth, drawEnd - trimHeight),
                    size = Size(colWidth + 1f, trimHeight.coerceAtLeast(1f))
                )
            }
        }

        // Draw 3D enemies! Billboarding technique from game dev
        // To prevent drawing through solid walls, sort enemies distance-wise (painter's algorithm)
        val sortedEnemies = enemies
            .filter { !it.isDead }
            .map { enemy ->
                val dx = enemy.x - player.posX
                val dy = enemy.y - player.posY
                val distance = dx * dx + dy * dy
                enemy to distance
            }
            .sortedByDescending { it.second }

        for (pair in sortedEnemies) {
            val enemy = pair.first
            val distance = pair.second
            if (distance < 0.05) continue

            // Distance calculations
            val spriteX = enemy.x - player.posX
            val spriteY = enemy.y - player.posY

            // Transform position with player inverse camera matrix
            val invDet = 1.0 / (player.planeY * player.dirX - player.dirY * player.planeX)
            val transformX = invDet * (player.dirY * spriteX - player.dirX * spriteY)
            val transformY = invDet * (-player.planeY * spriteX + player.planeX * spriteY) // actual Z depth

            if (transformY <= 0.1) continue // Screen clip check

            // Screen X projection index
            val spriteScreenX = ((width / 2) * (1 + transformX / transformY)).toFloat()
            
            // Adjust screen sprite height with zoom and jump stances
            val spriteHeight = abs((height / transformY) * adsMultiplier).toFloat()
            val spriteWidth = spriteHeight * 0.8f // narrow robot model
            
            val spriteDrawY = vertScreenCenter - spriteHeight / 2f
            
            // Wall occlusion sorting check
            val colIndex = (spriteScreenX / colWidth).toInt()
            if (colIndex >= 0 && colIndex < numCols) {
                if (transformY > depthBuffer[colIndex] + 0.1) {
                    continue // Occluded by closer solid block!
                }
            }

            // Draw enemy: Cyber Sentinel Patrol Drone or Cyborg model
            val bodyColor = if (enemy.hp < enemy.maxHp) Color(0xFFFF5555) else Color(0xFFFF0055)
            
            // Outer warning alert indicator ring (CoD Aggro state)
            val alertRingAlpha = (0.5f + 0.5f * sin(enemy.stateTimer * 8f)).coerceIn(0f, 1f)
            val alertRingColor = if (enemy.isSearching) Color.Yellow else Color.Red
            
            // Calculate proportional sizes
            val chestSizeVal = (spriteWidth * 0.45f).coerceAtLeast(4f)
            val headSizeVal = (spriteWidth * 0.25f).coerceAtLeast(3f)

            // Dynamic Damage Glitch response on enemies
            val drawAlpha = if (activeGlitch && System.currentTimeMillis() % 4 == 0L) 0.3f else 1.0f

            // Draw core chassis (body shield)
            scope.drawCircle(
                color = alertRingColor.copy(alpha = alertRingAlpha * drawAlpha),
                radius = chestSizeVal * 1.3f,
                center = Offset(spriteScreenX, spriteDrawY + spriteHeight * 0.5f)
            )

            scope.drawCircle(
                color = bodyColor.copy(alpha = drawAlpha),
                radius = chestSizeVal,
                center = Offset(spriteScreenX, spriteDrawY + spriteHeight * 0.5f)
            )

            // Draw core targeting sensor (cyber eyeball glowing)
            scope.drawCircle(
                color = Color.White.copy(alpha = drawAlpha),
                radius = headSizeVal,
                center = Offset(spriteScreenX, spriteDrawY + spriteHeight * 0.25f)
            )
            scope.drawCircle(
                color = if (enemy.isSearching) Color.Yellow else Color.Red,
                radius = headSizeVal * 0.5f,
                center = Offset(spriteScreenX, spriteDrawY + spriteHeight * 0.25f)
            )

            // Draw Threat Alert Line and Threat distance text tag (bodycam tactical filter)
            if (transformY < 12.0) {
                val distanceText = "DRONE_ID:${enemy.id} [DIST: ${String.format("%.1f", sqrt(distance))}M]"
                // Laser scope sight threat pointers
                if (!enemy.isSearching) {
                    scope.drawLine(
                        color = Color.Red.copy(alpha = 0.5f * drawAlpha),
                        start = Offset(spriteScreenX, spriteDrawY + spriteHeight * 0.3f),
                        end = Offset(player.posX.toFloat(), player.posY.toFloat()), // directional aesthetic
                        strokeWidth = 2f
                    )
                }
            }

            // Draw Mini floating Health Bar above the threat!
            val barW = spriteWidth * 0.8f
            val barH = (spriteHeight * 0.05f).coerceAtLeast(3f)
            val barX = spriteScreenX - barW / 2
            val barY = spriteDrawY - barH * 2.5f
            
            // Draw health border and fill
            scope.drawRect(
                color = Color.Black.copy(alpha = 0.6f * drawAlpha),
                topLeft = Offset(barX - 1, barY - 1),
                size = Size(barW + 2, barH + 2)
            )
            // Fill based on HP
            val hpFraction = (enemy.hp.toFloat() / enemy.maxHp.toFloat()).coerceIn(0f, 1f)
            scope.drawRect(
                color = Color(0xFF00FF00).copy(alpha = drawAlpha),
                topLeft = Offset(barX, barY),
                size = Size(barW * hpFraction, barH)
            )
        }
    }
}
