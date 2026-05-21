package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.MatchRecord
import com.example.data.MatchRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.*
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: MatchRepository

    init {
        val database = AppDatabase.getDatabase(application)
        repository = MatchRepository(database.matchDao())
    }

    // Exposed DB records for stats page
    val allRecords = repository.allRecords
    val highScoreFlow = repository.highScore
    val totalKillsFlow = repository.totalKills
    val maxViewersFlow = repository.maxPeakViewers

    // Gameplay States
    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> get() = _playerState

    private val _enemies = MutableStateFlow<List<Enemy>>(emptyList())
    val enemies: StateFlow<List<Enemy>> get() = _enemies

    private val _comments = MutableStateFlow<List<SocialComment>>(emptyList())
    val comments: StateFlow<List<SocialComment>> get() = _comments

    private val _hearts = MutableStateFlow<List<FloatingHeart>>(emptyList())
    val hearts: StateFlow<List<FloatingHeart>> get() = _hearts

    // Stats HUD HUD
    val score = MutableStateFlow(0)            // Shares / Total Score Points
    val viewers = MutableStateFlow(120)        // Active viewer count
    val maxViewersReached = MutableStateFlow(120)
    val kills = MutableStateFlow(0)
    val slideKills = MutableStateFlow(0)
    val headshots = MutableStateFlow(0)
    val isRecording = MutableStateFlow(true)   // "Recording State" toggled on by default
    val ammoClipped = MutableStateFlow(30)
    val ammoCarried = MutableStateFlow(120)

    val isAds = MutableStateFlow(false)        // Aim down Sights Zoom Mode
    val isReloading = MutableStateFlow(false)
    val isGameOver = MutableStateFlow(false)
    val showHitmarker = MutableStateFlow(false) // Trigger red cross hitmarker
    val damageFlash = MutableStateFlow(false)  // Red damage border state
    val playerHp = MutableStateFlow(100)

    // Match configurations
    private var gameLoopJob: Job? = null
    private var commentSpawningJob: Job? = null
    private var matchStartTime = System.currentTimeMillis()
    private var recTimeSeconds = 0
    private var currentMatchTimer = 0

    init {
        resetMatch()
    }

    fun resetMatch() {
        _playerState.value = PlayerState()
        playerHp.value = 100
        score.value = 0
        viewers.value = 180
        maxViewersReached.value = 180
        kills.value = 0
        slideKills.value = 0
        headshots.value = 0
        isRecording.value = true
        ammoClipped.value = 30
        ammoCarried.value = 120
        isGameOver.value = false
        isReloading.value = false
        matchStartTime = System.currentTimeMillis()
        recTimeSeconds = 0
        currentMatchTimer = 0

        // Build some default cyberpunk enemies
        _enemies.value = listOf(
            Enemy(id = 101, x = 2.5, y = 14.5),
            Enemy(id = 102, x = 11.5, y = 13.5),
            Enemy(id = 103, x = 14.5, y = 3.5),
            Enemy(id = 104, x = 8.5, y = 7.5),
            Enemy(id = 105, x = 13.5, y = 10.5)
        )

        _comments.value = listOf(
            SocialComment(username = "GameMod_Alex", text = "MATCH CONNECTED on DVR Body-Cam Feed!"),
            SocialComment(username = "TechSlinger", text = "Stream quality: 4K 60FPS. Multiplying scores.")
        )

        _hearts.value = emptyList()

        startLoop()
    }

    private fun startLoop() {
        gameLoopJob?.cancel()
        commentSpawningJob?.cancel()

        // 60FPS tick update loop (~16ms per frame)
        gameLoopJob = viewModelScope.launch(Dispatchers.Default) {
            val tickRate = 16L
            var nextTimerSec = 1000L
            while (isActive && !isGameOver.value) {
                val start = System.currentTimeMillis()
                
                updatePhysics(0.016f)
                updateEnemies(0.016f)
                decayStates(0.016f)

                // Match clocks increments
                nextTimerSec -= tickRate
                if (nextTimerSec <= 0) {
                    currentMatchTimer++
                    if (isRecording.value) recTimeSeconds++
                    // Gradual viewership simulation
                    val multiplier = if (isRecording.value) 3 else 1
                    viewers.value = (viewers.value + Random.nextInt(-4, 8) * multiplier).coerceAtLeast(10)
                    if (viewers.value > maxViewersReached.value) {
                        maxViewersReached.value = viewers.value
                    }
                    nextTimerSec = 1000L
                }

                val elapsed = System.currentTimeMillis() - start
                val sleepTime = (tickRate - elapsed).coerceAtLeast(5L)
                delay(sleepTime)
            }
        }

        // Live Chat Generator stream mimicking busy stream viewers commenting reactively
        commentSpawningJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive && !isGameOver.value) {
                // Slower or faster according to viewer count
                val streamSpeed = if (viewers.value > 500) 2500L else 5000L
                delay(Random.nextLong(streamSpeed, streamSpeed * 2))
                
                val type = when (Random.nextInt(3)) {
                    0 -> "hype"
                    1 -> "combat"
                    else -> "info"
                }
                addComment(CommentsPool.getRandomComment(type))
            }
        }
    }

    private fun addComment(comment: SocialComment) {
        val currentList = _comments.value.toMutableList()
        currentList.add(comment)
        if (currentList.size > 25) {
            currentList.removeAt(0) // keep it lightweight!
        }
        _comments.value = currentList
    }

    fun addHeartReaction() {
        val randomX = Random.nextFloat() * 0.35f + 0.55f // Drift right side
        val randomHue = Random.nextInt(0, 5)
        val sizeVal = Random.nextFloat() * 15f + 15f
        val speedVal = Random.nextFloat() * 200f + 100f
        
        val newHeart = FloatingHeart(
            startXFraction = randomX,
            colorAccent = randomHue,
            size = sizeVal,
            speed = speedVal
        )
        val list = _hearts.value.toMutableList()
        list.add(newHeart)
        _hearts.value = list
    }

    private fun dpToFloat(): Float = 24f

    fun toggleRecording() {
        isRecording.value = !isRecording.value
        val stateText = if (isRecording.value) "RECORDING ON (3x Multipier Active!)" else "RECORDING CUT"
        addComment(SocialComment(username = "SYSTEM", text = stateText, category = "info"))
    }

    // Call of Duty Style Controls Mapping to States
    fun movePlayer(moveX: Double, moveY: Double) {
        val state = _playerState.value
        
        // Disable walking while active high speed slide (slide decay cannot be steered fully)
        if (state.movementState == MovementState.SLIDING) return

        // Speed settings matching crouching, aiming down sights, or tactical sprinting
        var currentSpeedBase = 3.6
        if (isAds.value) {
            currentSpeedBase = 1.6 // ADS slow strafe
        } else if (state.movementState == MovementState.SPRINTING) {
            currentSpeedBase = 5.2 // sprinting boost
        } else if (state.movementState == MovementState.CROUCHING) {
            currentSpeedBase = 2.0 // silent slow crawl
        }

        val stepX = (state.dirX * moveY + state.planeX * moveX) * currentSpeedBase * 0.016
        val stepY = (state.dirY * moveY + state.planeY * moveX) * currentSpeedBase * 0.016

        // Collision detection on Map Blocks
        val newX = state.posX + stepX
        if (GameMap.getCell(newX, state.posY) == 0) {
            state.posX = newX
        }
        val newY = state.posY + stepY
        if (GameMap.getCell(state.posX, newY) == 0) {
            state.posY = newY
        }
    }

    fun lookAround(yawOffset: Double, pitchOffset: Double) {
        val state = _playerState.value
        var lookSpeed = 0.03
        
        // CoD Zoom sensitivity decay
        if (isAds.value) lookSpeed = 0.012

        // Rotate camera vectors on yaw
        val angleX = -yawOffset * lookSpeed
        val oldDirX = state.dirX
        state.dirX = state.dirX * cos(angleX) - state.dirY * sin(angleX)
        state.dirY = oldDirX * sin(angleX) + state.dirY * cos(angleX)

        val oldPlaneX = state.planeX
        state.planeX = state.planeX * cos(angleX) - state.planeY * sin(angleX)
        state.planeY = oldPlaneX * sin(angleX) + state.planeY * cos(angleX)

        // Pitch recoil adjustments (for vertical shake / lookup limits)
        state.cameraRecoilYaw = (state.cameraRecoilYaw + (pitchOffset * 0.005).toFloat()).coerceIn(-0.3f, 0.3f)
    }

    // CoD Tactical Sprint Toggles
    fun setSprinting(sprint: Boolean) {
        val state = _playerState.value
        if (sprint) {
            // Cancel slide/crouch stance
            state.movementState = MovementState.SPRINTING
            state.eyeHeight = 0f
            state.slideTimer = 0f
        } else {
            if (state.movementState == MovementState.SPRINTING) {
                state.movementState = MovementState.WALKING
            }
        }
    }

    // Stance Adjustments: Slide or Crouch Stance
    fun toggleCrouchOrSlide() {
        val state = _playerState.value
        
        // CoD Slide: If player is sprinting, pressing crouch triggers a slide!
        if (state.movementState == MovementState.SPRINTING) {
            state.movementState = MovementState.SLIDING
            state.slideTimer = state.slideDuration
            state.eyeHeight = -0.45f
            
            // Set sliding direction based on direction angles
            state.slideDirX = state.dirX
            state.slideDirY = state.dirY
            
            viewModelScope.launch {
                addComment(SocialComment(username = "CAM_FEED", text = "*SLIDE INITIATED*", category = "hype"))
            }
        } else if (state.movementState == MovementState.SLIDING) {
            // Slide Cancel! Press crouch while sliding cancels it to normal walking Stance
            slideCancel()
        } else if (state.movementState == MovementState.CROUCHING) {
            // Stand back up
            state.movementState = MovementState.WALKING
            state.eyeHeight = 0f
        } else {
            // Crouch down
            state.movementState = MovementState.CROUCHING
            state.eyeHeight = -0.3f
        }
    }

    // CoD Slide Cancel (instant recovery)
    fun slideCancel() {
        val state = _playerState.value
        if (state.movementState == MovementState.SLIDING) {
            state.movementState = MovementState.WALKING
            state.slideTimer = 0f
            state.eyeHeight = 0f
            addComment(SocialComment(username = "PRO_MOVE", text = "SLIDE CANCELLED!", category = "hype"))
        }
    }

    // Jump Logic
    fun triggerJump() {
        val state = _playerState.value
        if (state.movementState == MovementState.SLIDING) {
            // Jump during slide to perform slide jump cancel
            slideCancel()
        }
        if (!state.isJumping) {
            state.isJumping = true
            state.jumpTime = 0f
            state.verticalHeight = 0f
        }
    }

    // Hitscan Fire Mechanics
    fun fireWeapon() {
        if (isGameOver.value || isReloading.value) return
        if (ammoClipped.value <= 0) {
            // Auto reload
            reloadWeapon()
            return
        }

        // Fire bullet
        ammoClipped.value--
        
        val state = _playerState.value
        
        // Apply responsive punch recoil
        state.cameraRecoilPitch = (state.cameraRecoilPitch + 0.08f).coerceAtMost(0.4f)
        state.cameraRecoilYaw = (state.cameraRecoilYaw + (Random.nextFloat() - 0.5f) * 0.04f).coerceIn(-0.2f, 0.2f)

        // Generate float hearts on firing stream
        addHeartReaction()

        // Calculate Ray direction
        val dirX = state.dirX
        val dirY = state.dirY

        // Direct hitscan query against 3D Enemy Billboards within sight angle
        val activeEnemies = _enemies.value.toMutableList()
        var hitAny = false

        for (i in activeEnemies.indices) {
            val enemy = activeEnemies[i]
            if (enemy.isDead) continue

            // Angle alignment math
            val dx = enemy.x - state.posX
            val dy = enemy.y - state.posY
            val distance = sqrt(dx * dx + dy * dy)
            
            if (distance > 15.0) continue // out of range for hitscan weapon

            val toEnemyX = dx / distance
            val toEnemyY = dy / distance

            // Dot-product yields the look alignment similarity
            val dot = toEnemyX * dirX + toEnemyY * dirY
            
            // Allow larger hit target boundary based on target proximity
            val hitThreshold = if (isAds.value) 0.995 else 0.985 // ADS has cleaner alignment tolerance

            if (dot > hitThreshold) {
                // Hit scored!
                hitAny = true
                
                // Damage calculation
                val isHeadshot = dot > 0.998 && isAds.value // Precision aim ADS
                val dmg = if (isHeadshot) 100 else 40
                
                enemy.hp = (enemy.hp - dmg).coerceIn(0, 100)
                enemy.isSearching = false // alert them!
                
                // Trigger score multipliers
                val mult = if (isRecording.value) 3 else 1
                val sharesAwarded = (if (isHeadshot) 1000 else 300) * mult
                score.value += sharesAwarded

                // Haptic stream triggers
                showHitmarker.value = true
                viewModelScope.launch {
                    delay(120)
                    showHitmarker.value = false
                }

                if (enemy.isDead || enemy.hp <= 0) {
                    enemy.isDead = true
                    kills.value++
                    
                    if (isHeadshot) headshots.value++
                    val isSlideKill = state.movementState == MovementState.SLIDING
                    if (isSlideKill) {
                        slideKills.value++
                        score.value += 1500 * mult
                    }

                    // Feed commentary alert! High impact events
                    val killerText = when {
                        isHeadshot -> "CRITICAL HEADSHOT! +${sharesAwarded} SHARES!"
                        isSlideKill -> "DIRTY SLIDE-KILL OUT OF CROUCH! +${sharesAwarded + (1500*mult)} SHARES!"
                        else -> "ELIMINATION CONFIRMED! +${sharesAwarded} SHARES"
                    }
                    val itemType = if (isSlideKill || isHeadshot) "hype" else "combat"
                    addComment(SocialComment(username = "ALERT", text = killerText, category = itemType))
                    
                    // Boost view counts
                    viewers.value += Random.nextInt(15, 40) * mult
                } else {
                    addComment(SocialComment(username = "DAMAGE_LOG", text = "HIT Drone_${enemy.id} [${enemy.hp}/100 hp]", category = "combat"))
                }
                break // Limit to hitting nearest enemy per single trigger
            }
        }

        if (!hitAny) {
            // Spark feedback
        }

        _enemies.value = activeEnemies
    }

    // CoD Fast Reload Stance Mechanics
    fun reloadWeapon() {
        if (isReloading.value || ammoCarried.value <= 0 || ammoClipped.value == 30) return
        
        isReloading.value = true
        addComment(SocialComment(username = "CAM", text = "RELOADING MAG [30Rnd]...", category = "info"))

        viewModelScope.launch {
            delay(1200) // Fast reload time
            val spaceInClip = 30 - ammoClipped.value
            val fill = min(spaceInClip, ammoCarried.value)
            ammoClipped.value += fill
            ammoCarried.value -= fill
            isReloading.value = false
            addComment(SocialComment(username = "CAM", text = "WEAPON CLEAR.", category = "info"))
        }
    }

    // Subcontract physics loops
    private fun updatePhysics(dt: Float) {
        val state = _playerState.value

        // Slide momentum physics update
        if (state.movementState == MovementState.SLIDING) {
            state.slideTimer -= dt
            if (state.slideTimer <= 0) {
                // Slide naturally finished, return to slow crouch stance
                state.movementState = MovementState.CROUCHING
                state.eyeHeight = -0.3f
                viewModelScope.launch {
                    addComment(SocialComment(username = "CAM_FEED", text = "*SLIDE COOLDOWN*", category = "info"))
                }
            } else {
                // Apply sliding velocity boost along slide direction (CoD movement speed decaying)
                val decayPercent = (state.slideTimer / state.slideDuration)
                val slideSpeedScale = 7.0 * decayPercent // quick speed decay
                
                val stepX = state.slideDirX * slideSpeedScale * dt
                val stepY = state.slideDirY * slideSpeedScale * dt

                val nX = state.posX + stepX
                if (GameMap.getCell(nX, state.posY) == 0) state.posX = nX
                val nY = state.posY + stepY
                if (GameMap.getCell(state.posX, nY) == 0) state.posY = nY
            }
        }

        // Jump sin-wave physics loop simulation
        if (state.isJumping) {
            state.jumpTime += dt * 3.5f // speed factor
            if (state.jumpTime >= Math.PI.toFloat()) {
                state.isJumping = false
                state.verticalHeight = 0f
                // Landing screen shake feedback!
                state.activeShake = 0.15f
            } else {
                // Jump arc
                state.verticalHeight = sin(state.jumpTime) * 0.45f
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val currentEnemies = _enemies.value
        val player = _playerState.value
        val now = System.currentTimeMillis()

        var hasAlerted = false
        for (enemy in currentEnemies) {
            if (enemy.isDead) continue

            enemy.stateTimer += dt

            // Calculate distance to player
            val dx = player.posX - enemy.x
            val dy = player.posY - enemy.y
            val dist = sqrt(dx * dx + dy * dy)

            if (dist < 8.0) {
                // Enemy alerts and tracks player!
                enemy.isSearching = false
                hasAlerted = true

                // Walk toward player slowly
                val angle = atan2(dy, dx)
                val exStepX = cos(angle) * 1.5 * dt
                val exStepY = sin(angle) * 1.5 * dt

                val nextEnemyX = enemy.x + exStepX
                val nextEnemyY = enemy.y + exStepY

                // Check wall bounds for enemy pathing
                if (GameMap.getCell(nextEnemyX, enemy.y) == 0) enemy.x = nextEnemyX
                if (GameMap.getCell(enemy.x, nextEnemyY) == 0) enemy.y = nextEnemyY

                // Combat attack trigger
                if (dist < 4.5 && now - enemy.shootCooldown > 2000L) {
                    enemy.shootCooldown = now
                    triggerPlayerDamage()
                }
            } else {
                // Idle patrol circles
                enemy.isSearching = true
                enemy.patrolAngle += dt * 0.5
                val patrolSpeed = 0.8
                val patX = enemy.x + cos(enemy.patrolAngle) * patrolSpeed * dt
                val patY = enemy.y + sin(enemy.patrolAngle) * patrolSpeed * dt
                if (GameMap.getCell(patX, patY) == 0) {
                    enemy.x = patX
                    enemy.y = patY
                }
            }
        }
        _enemies.value = currentEnemies
    }

    private fun triggerPlayerDamage() {
        if (isGameOver.value) return

        // Take damage
        val damage = 20
        playerHp.value = (playerHp.value - damage).coerceAtLeast(0)
        
        val state = _playerState.value
        state.activeShake = 0.35f // high view shake feedback

        // Glitch damage triggered
        damageFlash.value = true
        viewModelScope.launch {
            delay(150)
            damageFlash.value = false
        }

        addComment(SocialComment(username = "THREAT", text = "DVR FEED GLITCH: DAMAGE DETECTED -20HP", category = "fail"))

        // Lose views on damage
        viewers.value = (viewers.value - Random.nextInt(10, 30)).coerceAtLeast(10)

        if (playerHp.value <= 0) {
            triggerGameOver()
        }
    }

    private fun triggerGameOver() {
        isGameOver.value = true
        gameLoopJob?.cancel()
        commentSpawningJob?.cancel()
        
        addComment(SocialComment(username = "CAM", text = "STREAM SHUTTING DOWN: OFFLINE", category = "fail"))

        // Save records to Room Database!
        viewModelScope.launch(Dispatchers.IO) {
            val record = MatchRecord(
                score = score.value,
                kills = kills.value,
                slideKills = slideKills.value,
                headshots = headshots.value,
                peakViewers = maxViewersReached.value,
                survivalTime = currentMatchTimer,
                recTime = recTimeSeconds
            )
            repository.insert(record)
        }
    }

    fun finishAndSaveMatchManually() {
        if (isGameOver.value) return
        triggerGameOver()
    }

    private fun decayStates(dt: Float) {
        val state = _playerState.value
        
        // Decay visual camera recoil smoothly towards centered stability
        if (state.cameraRecoilPitch > 0) {
            state.cameraRecoilPitch = (state.cameraRecoilPitch - dt * 1.5f).coerceAtLeast(0f)
        }
        if (abs(state.cameraRecoilYaw) > 0) {
            val sign = if (state.cameraRecoilYaw > 0) 1f else -1f
            state.cameraRecoilYaw = (state.cameraRecoilYaw - sign * dt * 1.0f)
            if (sign == 1f && state.cameraRecoilYaw < 0f) state.cameraRecoilYaw = 0f
            if (sign == -1f && state.cameraRecoilYaw > 0f) state.cameraRecoilYaw = 0f
        }

        // Decay screen wobble shake
        if (state.activeShake > 0) {
            state.activeShake = (state.activeShake - dt * 2.0f).coerceAtLeast(0f)
        }

        // Drifting comments/hearts tick animations
        val hList = _hearts.value.map { h ->
            h.copy(
                yOffset = h.yOffset - h.speed * dt
            )
        }.filter { h ->
            h.yOffset > -800f // hide offscreen
        }
        _hearts.value = hList
    }

    // Force database purging for settings/career resetting
    fun purgeDatabaseHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
        }
        addComment(SocialComment(username = "SYSTEM", text = "Career database stats cleared safely.", category = "info"))
    }
}
