package com.example.game

import kotlin.math.cos
import kotlin.math.sin

// Representation of grid: 0 is space, 1..4 are wall types (neon cyberpunk, warned stripe, metal sheet, dark grid)
object GameMap {
    val GRID = arrayOf(
        intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
        intArrayOf(1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1),
        intArrayOf(1, 0, 2, 0, 1, 0, 3, 3, 3, 3, 3, 0, 4, 4, 0, 1),
        intArrayOf(1, 0, 2, 0, 0, 0, 3, 0, 0, 0, 3, 0, 4, 4, 0, 1),
        intArrayOf(1, 0, 2, 2, 2, 0, 3, 0, 0, 0, 3, 0, 0, 0, 0, 1),
        intArrayOf(1, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 2, 2, 0, 1),
        intArrayOf(1, 1, 1, 0, 2, 2, 2, 2, 0, 2, 2, 2, 2, 1, 0, 1),
        intArrayOf(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1),
        intArrayOf(1, 0, 3, 3, 3, 0, 4, 4, 4, 4, 4, 4, 0, 1, 0, 1),
        intArrayOf(1, 0, 3, 0, 3, 0, 4, 0, 0, 0, 0, 4, 0, 0, 0, 1),
        intArrayOf(1, 0, 3, 0, 3, 0, 4, 0, 1, 1, 0, 4, 0, 3, 3, 1),
        intArrayOf(1, 0, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0, 0, 3, 3, 1),
        intArrayOf(1, 4, 4, 0, 4, 4, 4, 0, 0, 0, 0, 2, 0, 0, 0, 1),
        intArrayOf(1, 4, 0, 0, 0, 0, 4, 0, 2, 2, 2, 2, 2, 2, 0, 1),
        intArrayOf(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1),
        intArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1)
    )
    
    val width = GRID[0].size
    val height = GRID.size

    fun getCell(x: Double, y: Double): Int {
        val ix = x.toInt()
        val iy = y.toInt()
        if (ix < 0 || ix >= width || iy < 0 || iy >= height) return 1
        return GRID[iy][ix]
    }
}

// 3D Sprited Enemy with HP, Alert state, walking and firing behavior
data class Enemy(
    val id: Int,
    var x: Double,
    var y: Double,
    var hp: Int = 100,
    var maxHp: Int = 100,
    var isDead: Boolean = false,
    var isSearching: Boolean = true,
    var stateTimer: Float = 0f,
    var shootCooldown: Long = 0,
    var patrolAngle: Double = 0.0
)

// Impact visual markers for shots
data class BulletImpact(
    val x: Double,
    val y: Double,
    val z: Double,
    val birthTime: Long = System.currentTimeMillis(),
    val size: Float = 10f
)

// Floating comments resembling dynamic Social comments flowing up the screen recording
data class SocialComment(
    val id: Long = System.nanoTime(),
    val username: String,
    val text: String,
    val category: String = "info" // "info", "kill", "fail", "hype"
)

// Simulated Floating Hearts drifting up the screen
data class FloatingHeart(
    val id: Long = System.nanoTime(),
    val startXFraction: Float, // 0.6..0.9
    val yOffset: Float = 0f,
    val colorAccent: Int, // custom hue index
    val size: Float,
    val speed: Float
)

// Core physics states for reactive player movement
enum class MovementState {
    IDLE, WALKING, SPRINTING, SLIDING, CROUCHING
}

class PlayerState {
    var posX = 3.5
    var posY = 3.5
    
    // Direction vectors
    var dirX = 1.0
    var dirY = 0.0
    
    // Camera plane for Wide Screen FOV projection
    var planeX = 0.0
    var planeY = 0.66

    // Movement speeds and multipliers (CoD settings)
    var movementState: MovementState = MovementState.IDLE
    var speedMultiplier = 1.0
    
    // Slide canceling mechanics variables
    var slideTimer = 0f // slides decay over 800ms
    val slideDuration = 0.8f
    var slideDirX = 0.0
    var slideDirY = 0.0
    
    // Jump mechanics (Vertical state)
    var isJumping = false
    var jumpTime = 0f
    var verticalHeight = 0f // adjusts eyeheight
    
    // Height variables for dynamic stance height
    var eyeHeight = 0f // 0 is stand, -0.4f is crouch/slide

    // Recoil state vectors (decay back to center)
    var cameraRecoilPitch = 0f // vertical pitch recoil
    var cameraRecoilYaw = 0f   // horizontal kick recoil
    var activeShake = 0f       // view wobble on damage
}

// Comments pool to simulate lively social viewers
object CommentsPool {
    private val USER_NAMES = listOf(
        "SlayerPro_99", "TonicRush", "FaZe_Android", "BlurSniper2026", "RetroVibe",
        "W_Movement", "PingMaster", "GamerInstinct", "NeonGlitch", "CoD_God_X",
        "NoobMaster69", "Spike_O", "SlideCancelKing", "X_HyperActive_X"
    )

    private val HYPE_COMMENTS = listOf(
        "SHEESH! That slide was clean!",
        "Bro slide cancelled into the future 🤯",
        "W CLIP! POST THIS!",
        "OMG the movement speed is broken! 🔥",
        "Recording bonus active! GET THE MULTIPLIER!",
        "HE'S POPPING OFF!!",
        "No recoil build? Class setup?",
        "Subscribed. Best stream today!",
        "Triple score active? SHEEEEEESH!",
        "3x combination multiplier goes crazy!"
    )

    private val ENGAGED_COMMENTS = listOf(
        "Is this full-body cam or recording?",
        "Love the camera effects and blur atmosphere",
        "Glitch screen looks like a real broken DVR",
        "How is he moving that fast?",
        "This is literally Call of Duty on adrenaline lol",
        "Where can i download this prototype?",
        "Optic sign this guy!",
        "Can we get a weapon inspection?",
        "Chat is going so fast",
        "That REC filter look style is so immersive"
    )

    private val COMBAT__COMMENTS = listOf(
        "HITMARKER! Let's go!",
        "Nice ADS snap! Clean flick shot!",
        "Reload speed with fast-hands is crazy",
        "RUSH THEM RUSH THEM!",
        "Aim down sights feels so responsive",
        "Headshot! +3000 Shares!",
        "W weapon sway, looks so heavy and real",
        "Slide cancel double tap, this guy knows basic CoD"
    )

    fun getRandomComment(type: String): SocialComment {
        val userName = USER_NAMES.random()
        val text = when (type) {
            "hype" -> HYPE_COMMENTS.random()
            "combat" -> COMBAT__COMMENTS.random()
            else -> ENGAGED_COMMENTS.random()
        }
        return SocialComment(username = userName, text = text, category = type)
    }
}
