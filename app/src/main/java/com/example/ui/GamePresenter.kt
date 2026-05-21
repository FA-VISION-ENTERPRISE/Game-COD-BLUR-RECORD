package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MatchRecord
import com.example.game.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

@Composable
fun MainHubScreen(viewModel: GameViewModel, onExit: () -> Unit = {}) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Gameplay, 1: Career, 2: SDK Scripts

    val navBarColor = Color(0xFF0A0A0A)
    val indicatorColorHex = Color(0xFF00FFCC)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = navBarColor,
                contentColor = Color.White,
                tonalElevation = 8.dp,
                modifier = Modifier.border(BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)))
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Play Match") },
                    label = { Text("PLAY PROTO", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = indicatorColorHex,
                        unselectedIconColor = Color.Gray,
                        selectedTextColor = indicatorColorHex,
                        unselectedTextColor = Color.Gray,
                        indicatorColor = indicatorColorHex.copy(alpha = 0.15f)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Star, contentDescription = "Career Stats") },
                    label = { Text("CAREER", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFFF0055),
                        unselectedIconColor = Color.Gray,
                        selectedTextColor = Color(0xFFFF0055),
                        unselectedTextColor = Color.Gray,
                        indicatorColor = Color(0xFFFF0055).copy(alpha = 0.15f)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Build, contentDescription = "Unity Architecture") },
                    label = { Text("SDK CODE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFF00E5FF),
                        unselectedIconColor = Color.Gray,
                        selectedTextColor = Color(0xFF00E5FF),
                        unselectedTextColor = Color.Gray,
                        indicatorColor = Color(0xFF00E5FF).copy(alpha = 0.15f)
                    )
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onExit,
                    icon = { Icon(Icons.Default.ExitToApp, contentDescription = "Exit to Launcher") },
                    label = { Text("EXIT", color = Color.Red, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Red,
                        unselectedIconColor = Color.Red,
                        selectedTextColor = Color.Red,
                        unselectedTextColor = Color.Red,
                        indicatorColor = Color.Red.copy(alpha = 0.15f)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF050505), Color(0xFF131518))
                    )
                )
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> GameplayTab(viewModel)
                1 -> CareerTab(viewModel)
                2 -> UnityScriptsTab()
            }
        }
    }
}

// 1. GAMEPLAY VIEW SCREEN
@Composable
fun GameplayTab(viewModel: GameViewModel) {
    val playerState by viewModel.playerState.collectAsState()
    val enemies by viewModel.enemies.collectAsState()
    val comments by viewModel.comments.collectAsState()
    val hearts by viewModel.hearts.collectAsState()

    val scoreVal by viewModel.score.collectAsState()
    val viewersVal by viewModel.viewers.collectAsState()
    val killsVal by viewModel.kills.collectAsState()
    val isRecordingVal by viewModel.isRecording.collectAsState()
    val ammoClippedVal by viewModel.ammoClipped.collectAsState()
    val ammoCarriedVal by viewModel.ammoCarried.collectAsState()
    val isAdsVal by viewModel.isAds.collectAsState()
    val isReloadingVal by viewModel.isReloading.collectAsState()
    val isGameOverVal by viewModel.isGameOver.collectAsState()
    val showHitmarkerVal by viewModel.showHitmarker.collectAsState()
    val damageFlashVal by viewModel.damageFlash.collectAsState()
    val playerHpVal by viewModel.playerHp.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val rayEngine = remember { RaycasterEngine() }

    // Blinking recording LED states
    var recBlink by remember { mutableStateOf(true) }
    LaunchedEffect(isRecordingVal) {
        while (isRecordingVal) {
            recBlink = !recBlink
            delay(500)
        }
    }

    // Capture look drag positions
    var activeTouchOffset by remember { mutableStateOf(Offset.Zero) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // 3D Viewport window frame (16:9 vertical scale context)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.0f)
                    .background(Color.Black)
            ) {
                // Raycasting canvas renderer
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        // Right-hand screen side acting as a precise panning Touchpad tracking mouse drags
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    // Scale lookOffset
                                    viewModel.lookAround(
                                        yawOffset = dragAmount.x.toDouble() * 0.15,
                                        pitchOffset = dragAmount.y.toDouble() * 0.15
                                    )
                                }
                            )
                        }
                ) {
                    val activeDamageGlitch = damageFlashVal && isRecordingVal
                    rayEngine.render3DWorld(
                        scope = this,
                        player = playerState,
                        enemies = enemies,
                        isAds = isAdsVal,
                        activeGlitch = activeDamageGlitch
                    )
                }

                // High fidelity dark HUD overlays: scanlines, heavy vignette and subtle distortion boundaries
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(3.dp, Color(0xFFFF0055).copy(alpha = 0.04f))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Dense immersive vignette representing lens capture
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                                center = center,
                                radius = size.minDimension * 0.9f
                            )
                        )
                        // Digital horizontal scanning lines
                        val densityOffset = 4f
                        val scanCount = (size.height / densityOffset).toInt()
                        for (i in 0 until scanCount step 2) {
                            val y = i * densityOffset
                            drawLine(
                                color = Color.White.copy(alpha = 0.02f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                        }
                    }
                }

                // Standard hitmarker indicator drawn center viewport
                if (showHitmarkerVal) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(24.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineLen = 8.dp.toPx()
                            val spacing = 4.dp.toPx()
                            val color = Color(0xFFFF0055)
                            val strokeW = 2.dp.toPx()
                            
                            // Top-left diagonal indicator
                            drawLine(color, Offset(-spacing, -spacing), Offset(-spacing-lineLen, -spacing-lineLen), strokeW)
                            // Top-right indicator
                            drawLine(color, Offset(spacing, -spacing), Offset(spacing+lineLen, -spacing-lineLen), strokeW)
                            // Bottom-left indicator
                            drawLine(color, Offset(-spacing, spacing), Offset(-spacing-lineLen, spacing+lineLen), strokeW)
                            // Bottom-right indicator
                            drawLine(color, Offset(spacing, spacing), Offset(spacing+lineLen, spacing+lineLen), strokeW)
                        }
                    }
                }

                // Call of Duty Reticle Crosshair details if not zoomed in ADS
                if (!isAdsVal) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Top line
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(2.dp)
                                .height(10.dp)
                                .background(Color.White.copy(alpha = 0.8f))
                        )
                        // Bottom line
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .width(2.dp)
                                .height(10.dp)
                                .background(Color.White.copy(alpha = 0.8f))
                        )
                        // Left line
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(10.dp)
                                .height(2.dp)
                                .background(Color.White.copy(alpha = 0.8f))
                        )
                        // Right line
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(10.dp)
                                .height(2.dp)
                                .background(Color.White.copy(alpha = 0.8f))
                        )
                        // Center dot
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .background(Color(0xFFFF0055), CircleShape)
                        )
                    }
                } else {
                    // Zoom ADS reticle: Precision laser scope ring!
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(120.dp)
                            .border(1.dp, Color(0xFFFF0055).copy(alpha = 0.6f), CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(4.dp)
                                .background(Color(0xFFFF0055), CircleShape)
                        )
                    }
                }

                // Standard bodycam visual glitch flashing upon taking damage
                if (damageFlashVal) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(6.dp, Color(0xFFFF0055).copy(alpha = 0.85f))
                    )
                }

                // 2D Social Floating Hearts layout overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    hearts.forEach { heart ->
                        val startX = size.width * heart.startXFraction
                        val currentY = size.height * 0.85f + heart.yOffset
                        
                        // Select dynamic reaction color
                        val tint = when (heart.colorAccent % 3) {
                            0 -> Color(0xFFFF0055) // Cyber Red
                            1 -> Color(0xFF00FFCC) // Neon teal
                            else -> Color(0xFFFFCC00) // Gold
                        }
                        
                        drawCircle(
                            color = tint.copy(alpha = (1.0f - abs(heart.yOffset / 600f)).coerceIn(0f, 1f)),
                            radius = heart.size / 2,
                            center = Offset(startX, currentY)
                        )
                    }
                }

                // BLUR GAME permanent screen recording body-cam overlay hud
                RecordingHudOverlay(
                    isRec = isRecordingVal,
                    blink = recBlink,
                    score = scoreVal,
                    viewers = viewersVal,
                    hp = playerHpVal,
                    ammo = ammoClippedVal,
                    ammoTotal = ammoCarriedVal,
                    sprinting = playerState.movementState == MovementState.SPRINTING,
                    sliding = playerState.movementState == MovementState.SLIDING,
                    isAds = isAdsVal,
                    isReloading = isReloadingVal,
                    kills = killsVal,
                    onToggleRec = { viewModel.toggleRecording() }
                )

                // High density scrolling social comment/reaction cards matching ghost_ops
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 14.dp, vertical = 60.dp)
                        .width(220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(115.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            reverseLayout = true
                        ) {
                            items(comments.asReversed()) { comment ->
                                Row(
                                    modifier = Modifier
                                        .padding(vertical = 3.dp)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(8.dp))
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val rSeed = comment.username.hashCode().absoluteValue
                                    val avatarBg = when (rSeed % 4) {
                                        0 -> Color(0xFF00FFCC)
                                        1 -> Color(0xFFFF0055)
                                        2 -> Color(0xFFFFD700)
                                        else -> Color(0xFF00E5FF)
                                    }
                                    
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(avatarBg, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = comment.username.take(1).uppercase(),
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.width(6.dp))
                                    
                                    Column {
                                        Text(
                                            text = "@${comment.username}",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = comment.text,
                                            color = Color.LightGray,
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.SansSerif,
                                            lineHeight = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                    
                    // High-density engagement indicators
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Likes",
                                tint = Color(0xFFFF0055),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "42.8K",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Views",
                                tint = Color.LightGray.copy(alpha = 0.5f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "1.2M",
                                color = Color.LightGray.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Weapon hands silhouette asset layer (Procedurally drawn canvas to represent recoil and bob)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.5f)
                        .height(130.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Position variables influenced by ADS stance, sprinting, recoils, and walk head-bobs
                        val isSprinting = playerState.movementState == MovementState.SPRINTING
                        val tiltRecoilY = playerState.cameraRecoilPitch * 100f
                        val shakeFactor = playerState.activeShake * 40f
                        
                        val zoomShift = if (isAdsVal) 0f else size.width * 0.15f
                        val sprintTilt = if (isSprinting) -25f else 0f
                        
                        val xCenter = size.width / 2f + zoomShift + (playerState.cameraRecoilYaw * 200f) + (kotlin.random.Random.nextFloat() - 0.5f)*shakeFactor
                        var yPos = size.height - (if (isAdsVal) 30.dp.toPx() else 0f) + tiltRecoilY + (kotlin.random.Random.nextFloat() - 0.5f)*shakeFactor
                        
                        // Body bounce head bob model simulation
                        if (playerState.movementState == MovementState.WALKING) {
                            val timeSec = System.currentTimeMillis() / 1000.0
                            yPos += sin(timeSec * 12.0).toFloat() * 6f
                        }

                        // Drawing modular Gun Barrel (3D gun visual styling block)
                        val brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF222531), Color(0xFF0F111A))
                        )
                        
                        // Draw heavy tactical rifle base
                        drawRect(
                            brush = brush,
                            topLeft = Offset(xCenter - 25.dp.toPx(), yPos),
                            size = Size(50.dp.toPx(), 150.dp.toPx())
                        )
                        
                        // Carbon fiber scopes block details
                        drawRect(
                            color = Color(0xFF0C0E14),
                            topLeft = Offset(xCenter - 14.dp.toPx(), yPos - 12.dp.toPx()),
                            size = Size(28.dp.toPx(), 14.dp.toPx())
                        )
                        
                        // Laser scope red dot emitter
                        drawCircle(
                            color = if (isAdsVal) Color.Red else Color.Cyan,
                            radius = 6f,
                            center = Offset(xCenter, yPos - 8.dp.toPx())
                        )

                        // Tactical long barrel
                        drawRect(
                            color = Color(0xFF13151F),
                            topLeft = Offset(xCenter - 8.dp.toPx(), yPos - 40.dp.toPx()),
                            size = Size(16.dp.toPx(), 40.dp.toPx())
                        )

                        // Flashy muzzle flash effect upon fire triggers
                        if (tileMuzzleFlash(playerState.cameraRecoilPitch)) {
                            drawCircle(
                                color = Color(0xFFFFDD44),
                                radius = 24.dp.toPx(),
                                center = Offset(xCenter, yPos - 44.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 12.dp.toPx(),
                                center = Offset(xCenter, yPos - 44.dp.toPx())
                            )
                        }
                    }
                }

                // If GameOver display screen
                if (isGameOverVal) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "Dead", tint = Color.Red, modifier = Modifier.size(60.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "DVR CAMERA CONNECTION OFFLINE",
                                color = Color.Red,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "MATCH COMPLETED - SHUTDOWN",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF130E22)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("COMBAT RECORD", color = Color(0xFF00FFCC), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("SHARED MULTIPLIER CORE: $scoreVal", color = Color.White, fontSize = 16.sp)
                                    Text("TOTAL ELIMINATIONS: $killsVal", color = Color.White, fontSize = 13.sp)
                                    Text("SLIDE DOUBLE-TAP KILLS: ${viewModel.slideKills.value}", color = Color.White, fontSize = 13.sp)
                                    Text("HEADSHOT CRITICALS: ${viewModel.headshots.value}", color = Color.White, fontSize = 13.sp)
                                    Text("MAX STREAM VIEWERS: ${viewModel.maxViewersReached.value}", color = Color(0xFFDB2777), fontSize = 13.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { viewModel.resetMatch() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("reset_match_button")
                            ) {
                                Text("RE-DEPLOY PROTO", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // CONTROLS INTERACTIVE PANEL (Duo Pad layouts containing Joy Stick and Actions buttons)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Color(0xFF0D0A1B))
                    .padding(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    
                    // Left Side: Virtual Movement joystick and status switches
                    Column(
                        modifier = Modifier
                            .weight(1.0f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "TACTICAL NAVIGATION",
                            color = Color.Gray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Joystick Pad directions
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .background(Color(0xFF1A152E), CircleShape)
                                .border(1.dp, Color(0xFF00FFCC).copy(alpha=0.3f), CircleShape)
                        ) {
                            // Up Nav arrow
                            IconButton(
                                onClick = { viewModel.movePlayer(0.0, 1.2) },
                                modifier = Modifier.align(Alignment.TopCenter).testTag("js_up")
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Walk Forward", tint = Color.White)
                            }
                            // Left Nav arrow
                            IconButton(
                                onClick = { viewModel.movePlayer(-1.2, 0.0) },
                                modifier = Modifier.align(Alignment.CenterStart).testTag("js_left")
                            ) {
                                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Strafe Left", tint = Color.White)
                            }
                            // Right Nav arrow
                            IconButton(
                                onClick = { viewModel.movePlayer(1.2, 0.0) },
                                modifier = Modifier.align(Alignment.CenterEnd).testTag("js_right")
                            ) {
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Strafe Right", tint = Color.White)
                            }
                            // Down Nav arrow
                            IconButton(
                                onClick = { viewModel.movePlayer(0.0, -1.2) },
                                modifier = Modifier.align(Alignment.BottomCenter).testTag("js_down")
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Walk Backward", tint = Color.White)
                            }
                            
                            // Central core active button doing tactical sprint toggle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (playerState.movementState == MovementState.SPRINTING) Color(0xFF00FFCC) else Color(0xFF262042)
                                    )
                                    .clickable {
                                        val nowSprint = playerState.movementState != MovementState.SPRINTING
                                        viewModel.setSprinting(nowSprint)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share, // sprint symbol mock
                                    contentDescription = "Sprint Speed Lock",
                                    tint = if (playerState.movementState == MovementState.SPRINTING) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        
                        // Status indicator
                        Text(
                            text = "STANCE: ${playerState.movementState.name}",
                            color = Color(0xFF00FFCC),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    // Divider segment
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Gray.copy(alpha=0.15f)))

                    // Right Side: Heavy Action keys: Slide cancel, Jump, Shoot triggers, Sight Zoom (ADS), Reload core
                    Column(
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxHeight()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.SpaceAround
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            // TACTICAL SLIDE/CROUCH DOUBLE CLICK
                            ActionTapButton(
                                label = "CROUCH / SLIDE",
                                icon = Icons.Default.KeyboardArrowDown,
                                tint = Color(0xFF00FFCC),
                                modifier = Modifier.testTag("btn_slide_crouch"),
                                onClick = { viewModel.toggleCrouchOrSlide() }
                            )

                            // JUMP BUTTON
                            ActionTapButton(
                                label = "JUMP STANCE",
                                icon = Icons.Default.KeyboardArrowUp,
                                tint = Color(0xFF00FFCC),
                                modifier = Modifier.testTag("btn_jump"),
                                onClick = { viewModel.triggerJump() }
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            // RE-LOAD SIGHT MAGS
                            ActionTapButton(
                                label = "RELOAD MAG",
                                icon = Icons.Default.Refresh,
                                tint = Color.Cyan,
                                modifier = Modifier.testTag("btn_reload"),
                                onClick = { viewModel.reloadWeapon() }
                            )

                            // ADS TOGGLE (AIM DOWN SIGHTS FOCUS ZOOM)
                            ActionTapButton(
                                label = "ADS (ZOOM)",
                                icon = Icons.Default.Search,
                                tint = if (isAdsVal) Color.White else Color(0xFFDB2777),
                                highlight = isAdsVal,
                                modifier = Modifier.testTag("btn_ads"),
                                onClick = { viewModel.isAds.value = !isAdsVal }
                            )
                        }

                        // HUGE FPS FIRE GUN BUTTON (HITSCAN ACTION DETECTOR)
                        Button(
                            onClick = { viewModel.fireWeapon() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF0055),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .testTag("btn_fire")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "FIRE", tint = Color.White, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "LASER HITSCAN FIRE",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Subordinate helper layouts: Draw the BLUR recording style body-cam overlay hud
@Composable
fun RecordingHudOverlay(
    isRec: Boolean,
    blink: Boolean,
    score: Int,
    viewers: Int,
    hp: Int,
    ammo: Int,
    ammoTotal: Int,
    sprinting: Boolean,
    sliding: Boolean,
    isAds: Boolean,
    isReloading: Boolean,
    kills: Int,
    onToggleRec: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        
        // TOP Row: High density recording parameters + Glassmorphic Record Box + battery charging badge
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    // Pulsing LED Red light
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(if (isRec && blink) Color(0xFFFF0055) else Color.DarkGray, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "REC",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "00:14:28:44",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = "ISO 800 • 60FPS • 4K",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }

            // Central interactive high stakes Active recording mode settings toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isRec) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.1f))
                    .border(1.dp, if (isRec) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .clickable { onToggleRec() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isRec) "RECORDING: 3X MULTI" else "DVR OFF: 1X MULTI",
                    color = if (isRec) Color.Black else Color.White,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black
                )
            }

            // Premium battery & cellular signal network grid status
            Row(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📶 84% [🔌]",
                    color = Color(0xFF00FFCC),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Mid-Center-Right: High density social metric feed, real-time views & total shares
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Face,
                    contentDescription = null,
                    tint = Color(0xFFFF0055),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$viewers LIVE VIEWERS",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            
            Text(
                text = "$score MULTIPLIER",
                color = Color(0xFF00FFCC),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            
            Text(
                text = "KILLS: $kills",
                color = Color.LightGray,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        // Bottom HUD: Chassis Vitality indicator bar + Score Multiplier capsule + Ammo physical bars
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            
            // Health indicator
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "VITALITY",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hpColor = when {
                        hp > 60 -> Color(0xFF00FFCC)
                        hp > 30 -> Color.Yellow
                        else -> Color(0xFFFF0055)
                    }
                    Text(
                        text = "$hp%",
                        color = hpColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    // Minimal progress bar drawing with gradient
                    Box(
                        modifier = Modifier
                            .width(100.dp)
                            .height(8.dp)
                            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(50))
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(50))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(hp / 100f)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF3B82F6), Color(0xFF22D3EE))
                                    ),
                                    RoundedCornerShape(50)
                                )
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Score Multiplier glass widget
                Column(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Score Multiplier",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (isRec) "x4.5" else "x1.5",
                        color = Color(0xFFFACC15),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Weapon Magazine & Ammo Status
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Thermal Overdrive",
                    color = Color(0xFF22D3EE),
                    fontSize = 11.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$ammo",
                        color = if (ammo <= 5) Color(0xFFFF0055) else Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = " / $ammoTotal",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Physical Ammo pill ticks row indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    val activeSegments = (ammo.toFloat() / 24.0f * 4.0f).roundToInt().coerceIn(0, 4)
                    for (i in 0 until 4) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(14.dp)
                                .background(
                                    if (i < activeSegments) Color(0xFF22D3EE) else Color(0xFF22D3EE).copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(50)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActionTapButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (highlight) tint else Color(0xFF0C0E14),
            contentColor = if (highlight) Color.Black else Color.White
        ),
        border = BorderStroke(1.dp, if (highlight) tint else Color.White.copy(alpha = 0.08f)),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .width(130.dp)
            .height(50.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, size = 16.dp, tint = if (highlight) Color.Black else tint)
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

// Helper to determine muzzle flashes based on transient decay values
fun tileMuzzleFlash(punch: Float): Boolean {
    // If recoil was just punched up, trigger a visual muzzle burst inside the viewport
    return punch > 0.32f
}

@Composable
private fun Icon(icon: ImageVector, contentDescription: String?, size: androidx.compose.ui.unit.Dp, tint: Color) {
    Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(size), tint = tint)
}

// 2. CAREER STATS PANEL (Room Persistence History details)
@Composable
fun CareerTab(viewModel: GameViewModel) {
    val records by viewModel.allRecords.collectAsState(initial = emptyList())
    val totalKills by viewModel.totalKillsFlow.collectAsState(initial = 0)
    val maxViewersReached by viewModel.maxViewersFlow.collectAsState(initial = 120)
    val careerHighScore by viewModel.highScoreFlow.collectAsState(initial = 0)

    val recordsToDisplay = records ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "SOCIAL COMBAT CAREER",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            "PERSISTENT ROOM DB PERFORMANCE LOGS",
            color = Color.Gray,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(16.dp))

        // High summary Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                label = "HIGH SCORE SHARES",
                value = "${careerHighScore ?: 0}",
                tint = Color(0xFF00FFCC),
                modifier = Modifier.weight(1.0f)
            )
            StatCard(
                label = "TOTAL DRONE ELIMS",
                value = "${totalKills ?: 0}",
                tint = Color(0xFFFF0055),
                modifier = Modifier.weight(1.0f)
            )
            StatCard(
                label = "PEAK STREAM VIEWERS",
                value = "${maxViewersReached ?: 120}",
                tint = Color(0xFFDB2777),
                modifier = Modifier.weight(1.0f)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MATCH ENTRANCE HISTORIC ARCHIVES",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            // Clear Database histories
            Button(
                onClick = { viewModel.purgeDatabaseHistory() },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha=0.25f)),
                shape = RoundedCornerShape(4.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(28.dp).testTag("clear_history_btn")
            ) {
                Text("PURGE LOGS", color = Color.Red, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (recordsToDisplay.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.0f)
                    .background(Color(0xFF130E22), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Star, contentDescription = null, size = 40.dp, tint = Color.Gray)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "No records found! Deploy a match and fight.",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.0f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(recordsToDisplay) { record ->
                    MatchHistoryRow(record = record)
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF130E22)),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = Color.Gray,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = tint,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun MatchHistoryRow(record: MatchRecord) {
    val formatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
    val dateText = formatter.format(Date(record.timestamp))

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1535)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MATCH_ID #${record.id} [COMPLETED]",
                    color = Color(0xFF00FFCC),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Date: $dateText",
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Elims: *${record.kills}*", color = Color.White, fontSize = 11.sp)
                    Text("SlideKills: *${record.slideKills}*", color = Color.LightGray, fontSize = 11.sp)
                    Text("Headshots: *${record.headshots}*", color = Color.LightGray, fontSize = 11.sp)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${record.score} SHARES",
                    color = Color(0xFFDB2777),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Peak: ${record.peakViewers}v",
                    color = Color.LightGray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// 3. UNITY SCRIPTS SCREEN (Collapsible components code blocks display requested by user)
@Composable
fun UnityScriptsTab() {
    var expandedIndex by remember { mutableStateOf(0) } // 0: Guide, 1: PlayerController, 2: WeaponManager, 3: CameraEffects, 4: UIManager

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "SDK / UNITY ARCHITECTURE REFERENCE",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            "COMPLETE PROTOTYPE INTERPRETER CODE BASES",
            color = Color.Gray,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Segment selection tab choices
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScriptCard(
                    title = "1. UNITY HIERARCHY ATTACHMENT GUIDE",
                    content = UnityReference.ATTACHMENT_GUIDE_TEXT,
                    expanded = expandedIndex == 0,
                    tint = Color(0xFFD97706),
                    onToggle = { expandedIndex = 0 }
                )
            }
            item {
                ScriptCard(
                    title = "2. PlayerController.cs (CoD Slide Cancel)",
                    content = UnityReference.SCRIPT_PLAYER_CONTROLLER,
                    expanded = expandedIndex == 1,
                    tint = Color(0xFF00FFCC),
                    onToggle = { expandedIndex = 1 }
                )
            }
            item {
                ScriptCard(
                    title = "3. WeaponManager.cs (ADS recoil springs)",
                    content = UnityReference.SCRIPT_WEAPON_MANAGER,
                    expanded = expandedIndex == 2,
                    tint = Color(0xFFDB2777),
                    onToggle = { expandedIndex = 2 }
                )
            }
            item {
                ScriptCard(
                    title = "4. CameraEffects.cs (Head bobs, Glitch ticks)",
                    content = UnityReference.SCRIPT_CAMERA_EFFECTS,
                    expanded = expandedIndex == 3,
                    tint = Color.Cyan,
                    onToggle = { expandedIndex = 3 }
                )
            }
            item {
                ScriptCard(
                    title = "5. SocialUIManager.cs (Live heart feeds overlay)",
                    content = UnityReference.SCRIPT_SOCIAL_UI_MANAGER,
                    expanded = expandedIndex == 4,
                    tint = Color(0xFF059669),
                    onToggle = { expandedIndex = 4 }
                )
            }
        }
    }
}

@Composable
fun ScriptCard(
    title: String,
    content: String,
    expanded: Boolean,
    tint: Color,
    onToggle: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF130E22)),
        border = BorderStroke(1.dp, if (expanded) tint else Color.Gray.copy(alpha=0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = if (expanded) tint else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (expanded) tint else Color.Gray
                )
            }
            
            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha=0.5f), RoundedCornerShape(4.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = content,
                        color = Color(0xFFE2E8F0),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
