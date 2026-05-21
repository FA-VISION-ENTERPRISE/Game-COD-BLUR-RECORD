package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AiLogRecord
import com.example.game.GalaxyAiViewModel
import com.example.game.GameViewModel
import com.example.game.SketchLine
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

// Styling Color Palettes inspired by Samsung Galaxy S26 Ultra's "Titanium Violet" and "Cosmic Black"
val SamsungTitaniumDark = Color(0xFF0F0E17)
val SamsungTitaniumBezel = Color(0xFF1E1C27)
val SamsungGlassSurface = Color(0x33100E1C)
val GalaxySparklePrimary = Color(0xFF8B5CF6) // Royal Violet
val GalaxySparkleSecondary = Color(0xFF3B82F6) // Electric Blue
val GalaxyGold = Color(0xFFFBBF24)

@Composable
fun GalaxyAiHubScreen(viewModel: GalaxyAiViewModel) {
    val sPenExtracted by viewModel.sPenExtracted.collectAsState()
    val activeTab by viewModel.activeAppTab.collectAsState()
    val bannerMsg by viewModel.systemBannerMessage.collectAsState()
    val batteryLeveByState by viewModel.systemBattery.collectAsState()
    val isOfflineMode by viewModel.offlineModeActive.collectAsState()

    // Screen height responsive scale
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040308))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val availableWidth = constraints.maxWidth
        val availableHeight = constraints.maxHeight

        // Setup phone frame on expanded screens, or take up full width logically on compact phones
        val isTablet = availableWidth > 1800

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 680.dp)
                .padding(if (isTablet) 16.dp else 0.dp)
                .shadow(
                    elevation = if (isTablet) 24.dp else 0.dp,
                    shape = RoundedCornerShape(if (isTablet) 36.dp else 0.dp)
                )
                .background(SamsungTitaniumDark)
                .border(
                    BorderStroke(
                        width = if (isTablet) 12.dp else 0.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF3B384D),
                                Color(0xFF1F1D2C),
                                Color(0xFF53506B)
                            )
                        )
                    ),
                    shape = RoundedCornerShape(if (isTablet) 36.dp else 0.dp)
                )
                .clip(RoundedCornerShape(if (isTablet) 24.dp else 0.dp))
        ) {
            // Immersive Device screen
            Column(modifier = Modifier.fillMaxSize()) {
                
                // 1. OneUI Top Bar Frame (System Status Bar with Punch hole in center!)
                OneUiStatusBar(
                    batteryPercent = batteryLeveByState,
                    sPenActive = sPenExtracted,
                    offlineMode = isOfflineMode,
                    onToggleSPen = { viewModel.toggleSPen() }
                )

                // 2. Beautiful Galaxy Banner notification push animations
                AnimatedVisibility(
                    visible = bannerMsg != null,
                    enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    bannerMsg?.let { msg ->
                        OneUiNotificationPill(message = msg)
                    }
                }

                // 3. Main Workspace Area: home portal or specific AI applications
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (activeTab) {
                        "home" -> LauncherHomeScreen(viewModel = viewModel)
                        "translate" -> LiveTranslationApp(viewModel = viewModel)
                        "digest" -> NotesAssistApp(viewModel = viewModel)
                        "search" -> CircleSearchApp(viewModel = viewModel)
                        "sketch" -> SketchToImageApp(viewModel = viewModel)
                        "game" -> {
                            val gameViewModel: GameViewModel = viewModel()
                            MainHubScreen(viewModel = gameViewModel, onExit = { viewModel.setAppTab("home") })
                        }
                    }
                }

                // 4. OneUI Signature Soft Touch Bottom Navigation Bar
                if (activeTab != "game") {
                    OneUiBottomNavigation(
                        activeTab = activeTab,
                        onTabSelected = { viewModel.setAppTab(it) }
                    )

                    // 5. virtual S-Pen Stylus docking bay (shows at very bottom of screen as S26 Ultra physical drawer)
                    SPenDockerFooter(
                        sPenExtracted = sPenExtracted,
                        onToggle = { viewModel.toggleSPen() }
                    )
                }
            }
        }
    }
}

// --- SUBORDINATE COMPLEX COMPONENT WINDING PARTS ---

@Composable
fun OneUiStatusBar(
    batteryPercent: Int,
    sPenActive: Boolean,
    offlineMode: Boolean,
    onToggleSPen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Color(0xFF0C0B12))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side: Logo & clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Galaxy AI Star logo",
                tint = GalaxySparklePrimary,
                modifier = Modifier
                    .size(16.dp)
                    .animateGalaxyStars() // cool spinning shine
            )
            Text(
                text = "Galaxy AI",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Center: Dynamic camera circular lens cutout
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.Black)
                .border(BorderStroke(1.5.dp, Color(0xFF1E1D28)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0F121C))
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Right side: S-Pen / Wifi / Battery states
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (offlineMode) {
                Box(
                    modifier = Modifier
                        .background(Color(0x33EF4444), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text("LOCAL ENG", color = Color(0xFFEF4444), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Box(
                    modifier = Modifier
                        .background(Color(0x2210B981), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text("GEMINI v3.5", color = Color(0xFF10B981), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (sPenActive) {
                IconButton(
                    onClick = onToggleSPen,
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Create,
                        contentDescription = "S-Pen active icon",
                        tint = Color(0xFF00FFCC),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Text(
                text = "📶 5G",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "$batteryPercent% ⚡",
                color = if (batteryPercent < 20) Color.Red else Color(0xFF10B981),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun OneUiNotificationPill(message: String) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xE61F1D2C)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(24.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(GalaxySparklePrimary, GalaxySparkleSecondary)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "AI Sparkle Notify",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = message,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SPenDockerFooter(sPenExtracted: Boolean, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF09080F))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.04f)))
            .padding(vertical = 8.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (sPenExtracted) "📐 stylus Active" else "🔒 stylus Inside Slot",
                color = if (sPenExtracted) Color(0xFF00FFCC) else Color.Gray,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )

            // Clickable S-Pen Cap plunger
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (sPenExtracted) Color(0xFFEA580C) else Color(0xFF334155)
                    )
                    .clickable { onToggle() }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("s_pen_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (sPenExtracted) "PUSH S-PEN IN" else "PULL S-PEN OUT",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun OneUiBottomNavigation(
    activeTab: String,
    onTabSelected: (String) -> Unit
) {
    NavigationBar(
        containerColor = Color(0xFF0B0A11),
        tonalElevation = 8.dp,
        modifier = Modifier.height(64.dp)
    ) {
        val tabs = listOf(
            Triple("home", "Launcher", Icons.Default.Home),
            Triple("translate", "Interpreter", Icons.Default.Face),
            Triple("digest", "Note Assist", Icons.Default.Check),
            Triple("search", "Circle Search", Icons.Default.Search),
            Triple("sketch", "Sketch to Image", Icons.Default.Create)
        )

        tabs.forEach { (route, label, icon) ->
            val isSelected = activeTab == route
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(route) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = {
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = GalaxySparklePrimary,
                    unselectedIconColor = Color.Gray,
                    selectedTextColor = GalaxySparklePrimary,
                    unselectedTextColor = Color.Gray,
                    indicatorColor = GalaxySparklePrimary.copy(alpha = 0.15f)
                ),
                modifier = Modifier.testTag("nav_tab_$route")
            )
        }
    }
}

// --- LAUNCHER HOME PORTAL SCREEN ---

@Composable
fun LauncherHomeScreen(viewModel: GalaxyAiViewModel) {
    val logs by viewModel.allLogs.collectAsState(initial = emptyList())
    val sPenExtracted by viewModel.sPenExtracted.collectAsState()
    val batteryLeveByState by viewModel.systemBattery.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        // Hero visual greeting card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF331C58), Color(0xFF0C0913)),
                                center = Offset(size.width * 0.8f, size.height * 0.2f),
                                radius = size.minDimension * 1.5f
                            )
                        )
                    }
                    .border(
                        BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Column(modifier = Modifier.align(Alignment.CenterStart)) {
                        Text(
                            text = "Welcome to Galaxy S26 Ultra",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Galaxy AI Workspace",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Sparkles",
                                tint = GalaxyGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Unleash multi-modal Gemini generative speed.",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp
                            )
                        }
                    }

                    // stylized circular glow
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .align(Alignment.BottomEnd)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            GalaxySparkleSecondary.copy(alpha = 0.6f),
                                            Color.Transparent
                                        )
                                    )
                                )
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(28.dp)
                        )
                    }
                }
            }
        }

        // Widget row (S-Pen & battery status widget cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // S-Pen widget card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161521)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(
                            imageVector = Icons.Default.Create,
                            contentDescription = "S-Pen Widget",
                            tint = if (sPenExtracted) Color(0xFF10B981) else Color.Gray,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Galaxy S-Pen Stance",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (sPenExtracted) "Extracted / Click Hover" else "Inserted for Charging",
                            color = if (sPenExtracted) Color(0xFF10B981) else Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }

                // Battery thermal status card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161521)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "$batteryLeveByState%",
                            color = Color(0xFF10B981),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Snapdragon Thermals",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "34.5°C • Optimal Stasis",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Feature Application Launcher Buttons grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "GALAXY AI SYSTEM APPLICATIONS",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )

                AppLauncherRow(
                    label1 = "Interpreter Language Sync",
                    desc1 = "Translates speak / texts dual-screen",
                    icon1 = Icons.Default.Face,
                    onClick1 = { viewModel.setAppTab("translate") },
                    label2 = "Notes Summarize Assist",
                    desc2 = "Renders structured executive sheets",
                    icon2 = Icons.Default.Check,
                    onClick2 = { viewModel.setAppTab("digest") }
                )

                AppLauncherRow(
                    label1 = "Circle to Search Lens",
                    desc1 = "Circle screen area to Google item",
                    icon1 = Icons.Default.Search,
                    onClick1 = { viewModel.setAppTab("search") },
                    label2 = "S-Pen Creative Sketchpad",
                    desc2 = "S-Pen drawings generate works",
                    icon2 = Icons.Default.Create,
                    onClick2 = { viewModel.setAppTab("sketch") }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Card(
                    onClick = { viewModel.setAppTab("game") },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF130E22)),
                    border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(Color(0xFF00FFCC), GalaxySparklePrimary))),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .testTag("snapdragon_game_launcher")
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFFFF0055), GalaxySparklePrimary)
                                        ),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Raytracing Game",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Snapdragon 8 Elite Gen 5 Gaming",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xFFFF0055), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text("RAYTRACING", color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = "Launch FPS Bodycam Stream benchmark. Test S26 ultra physics engine & graphics.",
                                    color = Color.LightGray,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Historical interaction Room Persisted logs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GALAXY ON-DEVICE DATABASE CACHE",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.clearDatabaseHistory() },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                    ) {
                        Text("PURGE LOGS", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0x331E1C27)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No on-device AI logs recorded yet.\nActivate the translation, note digest, search, or sketch apps to cache records locally in the Room DB.",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(logs) { log ->
                HistoryRecordCard(log)
            }
        }
    }
}

@Composable
fun AppLauncherRow(
    label1: String,
    desc1: String,
    icon1: @Composable () -> Unit,
    onClick1: () -> Unit,
    label2: String,
    desc2: String,
    icon2: @Composable () -> Unit,
    onClick2: () -> Unit
) {
    // Overload that takes Composable icons
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            onClick = onClick1,
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1C27)),
            modifier = Modifier
                .weight(1f)
                .height(100.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(GalaxySparklePrimary.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        icon1()
                    }
                }
                Column {
                    Text(text = label1, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = desc1, color = Color.Gray, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Card(
            onClick = onClick2,
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1C27)),
            modifier = Modifier
                .weight(1f)
                .height(100.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(GalaxySparkleSecondary.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        icon2()
                    }
                }
                Column {
                    Text(text = label2, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = desc2, color = Color.Gray, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun AppLauncherRow(
    label1: String,
    desc1: String,
    icon1: androidx.compose.ui.graphics.vector.ImageVector,
    onClick1: () -> Unit,
    label2: String,
    desc2: String,
    icon2: androidx.compose.ui.graphics.vector.ImageVector,
    onClick2: () -> Unit
) {
    AppLauncherRow(
        label1 = label1,
        desc1 = desc1,
        icon1 = { Icon(imageVector = icon1, contentDescription = null, tint = GalaxySparklePrimary, modifier = Modifier.size(16.dp)) },
        onClick1 = onClick1,
        label2 = label2,
        desc2 = desc2,
        icon2 = { Icon(imageVector = icon2, contentDescription = null, tint = GalaxySparkleSecondary, modifier = Modifier.size(16.dp)) },
        onClick2 = onClick2
    )
}

@Composable
fun HistoryRecordCard(log: AiLogRecord) {
    val dateString = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF100F17)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(
                            when (log.toolType) {
                                "Interpreter" -> Color(0xFF0369A1)
                                "Note Summarize" -> Color(0xFF047857)
                                "Circle to Search" -> Color(0xFF7C3AED)
                                else -> Color(0xFFCA8A04)
                            }.copy(alpha = 0.15f),
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = log.toolType.uppercase(),
                        color = when (log.toolType) {
                            "Interpreter" -> Color(0xFF0EA5E9)
                            "Note Summarize" -> Color(0xFF10B981)
                            "Circle to Search" -> Color(0xFFA78BFA)
                            else -> Color(0xFFFBBF24)
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = log.extras,
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = dateString,
                    color = Color.DarkGray,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "IN: ${log.inputData}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "OUT: ${log.outputData}",
                color = Color.LightGray.copy(alpha = 0.8f),
                fontSize = 11.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// --- 1. LIVE TRANSLATE INTERPRETER APPLICATION ---

@Composable
fun LiveTranslationApp(viewModel: GalaxyAiViewModel) {
    val input by viewModel.translateInput.collectAsState()
    val output by viewModel.translateOutput.collectAsState()
    val isTranslating by viewModel.isTranslating.collectAsState()
    val srcLang by viewModel.translateSrcLang.collectAsState()
    val dstLang by viewModel.translateDstLang.collectAsState()

    val copyManager = LocalClipboardManager.current

    val languages = listOf("English", "Korean", "Spanish", "Japanese", "French", "German", "Chinese")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AppHeader(
            title = "Live Interpreter",
            desc = "Interactive dual-screen speech/text translate"
        )

        // Languages row dropdown simulators
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LanguageBox(
                langName = srcLang,
                label = "SOURCE",
                modifier = Modifier.weight(1f),
                onSelect = { viewModel.translateSrcLang.value = it },
                languages = languages
            )

            IconButton(
                onClick = {
                    val tmp = viewModel.translateSrcLang.value
                    viewModel.translateSrcLang.value = viewModel.translateDstLang.value
                    viewModel.translateDstLang.value = tmp
                },
                modifier = Modifier
                    .background(Color(0xFF1E1C27), CircleShape)
                    .size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Swap Languages",
                    tint = GalaxySparklePrimary,
                    modifier = Modifier.size(16.dp)
                )
            }

            LanguageBox(
                langName = dstLang,
                label = "TRANSLATION",
                modifier = Modifier.weight(1f),
                onSelect = { viewModel.translateDstLang.value = it },
                languages = languages
            )
        }

        // Top Person Display card (mirrored if facing each other in real interpreter mode!)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF171622)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row {
                    Text(
                        text = "$dstLang Screen (Translator Outlet)",
                        color = GalaxySparklePrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (output.isNotEmpty()) {
                        IconButton(
                            onClick = { copyManager.setText(AnnotatedString(output)) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Menu, "Copy", tint = Color.Gray, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (isTranslating) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LoadingSpinner()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Processing Galaxy AI Speech translation...", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                } else {
                    Text(
                        text = output.ifEmpty { "Speech text will translate and appear here dynamically." },
                        color = if (output.isEmpty()) Color.DarkGray else Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bottom User typing input/output pane
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.2f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1C2E)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "$srcLang Input (Your Speech Panel)",
                    color = GalaxySparkleSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(8.dp))

                BasicTextFieldCompactStyle(
                    value = input,
                    onValueChange = { viewModel.translateInput.value = it },
                    placeholder = "Type your statement or speech preset..."
                )

                Spacer(modifier = Modifier.weight(1f))

                // Quick presets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    PresetBadge("Hello! Where can I rent a galactic stylus?") {
                        viewModel.translateInput.value = it
                    }
                    PresetBadge("Does the S26 Ultra support offline AI translation?") {
                        viewModel.translateInput.value = it
                    }
                    PresetBadge("Can you assist me with scheduling a cosmic tour?") {
                        viewModel.translateInput.value = it
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.performLiveTranslate() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GalaxySparklePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("translate_button")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Send, contentDescription = "Spark", modifier = Modifier.size(16.dp))
                        Text("GALAXY LIVE TRANSLATE", fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageBox(
    langName: String,
    label: String,
    modifier: Modifier,
    onSelect: (String) -> Unit,
    languages: List<String>
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Column {
            Text(label, color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1C27), RoundedCornerShape(8.dp))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)), RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(langName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(Color(0xFF1E1C27))
        ) {
            languages.forEach { l ->
                DropdownMenuItem(
                    text = { Text(l, color = Color.White, fontSize = 12.sp) },
                    onClick = {
                        onSelect(l)
                        expanded = false
                    }
                )
            }
        }
    }
}

// --- 2. NOTE SUMMARIZE NOTE ASSIST APPLICATION ---

@Composable
fun NotesAssistApp(viewModel: GalaxyAiViewModel) {
    val input by viewModel.digestInput.collectAsState()
    val output by viewModel.digestOutput.collectAsState()
    val isSummarizing by viewModel.isSummarizingText.collectAsState()

    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AppHeader(
            title = "Notes Assist",
            desc = "Galaxy Summarizer formats transcripts into executive sheets"
        )

        // Web URL / Paragraph Inputs Pad
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.2f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF171622)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Samsung Notebook Editor",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    PresetBadge("Specs Sheet Press Release") {
                        viewModel.digestInput.value = "Samsung's epic Galaxy S26 Ultra pushes mobile gaming to its absolute pinnacle. By integrating the revolutionary Snapdragon 8 Elite Gen 5 silicon core, graphic throughput soars a staggering 88% higher than previous architectures. S26 Ultra houses a highly efficient internal titanium liquid-thermal shield structure to combat heat. It introduces on-device Google Gemini Nano multi-modal translation logic, so translating incoming web feeds and interpreting physical speech happens locally synchronously with zero cloud routing required."
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                BasicTextFieldCompactStyle(
                    value = input,
                    onValueChange = { viewModel.digestInput.value = it },
                    placeholder = "Paste notes paragraphs or launch specs sheet release..."
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { viewModel.performWebDigest() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp).testTag("digest_button")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = "Summary", tint = GalaxyGold, modifier = Modifier.size(16.dp))
                        Text("GALAXY AI SUMMARIZE NOTE", fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.5.sp)
                    }
                }
            }
        }

        // Summary result panel
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.3f),
            colors = CardDefaults.cardColors(containerColor = Color(0x661E1C2D)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                if (isSummarizing) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LoadingSpinner()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Executive Note summary compiling...", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                } else if (output.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Summarized notes will render here with header takeaways, highlights, and bullet indexes.",
                            color = Color.DarkGray,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "✨ EXECUTIVE DIGEST REPORT",
                                color = Color(0xFF10B981),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = { clipboard.setText(AnnotatedString(output)) }) {
                                Icon(Icons.Default.Menu, "Copy", tint = Color.LightGray, modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Beautiful scrollable display context
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = output,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.SansSerif,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- 3. CIRCLE TO SEARCH APPLICATION (HIGH INTERACTIVE FIDELITY) ---

@Composable
fun CircleSearchApp(viewModel: GalaxyAiViewModel) {
    val currentItemIndex by viewModel.currentSearchItemIndex.collectAsState()
    val isSearching by viewModel.isSearchingCircle.collectAsState()
    val searchVerdict by viewModel.searchVerdict.collectAsState()
    val sPenExtracted by viewModel.sPenExtracted.collectAsState()

    // Mock cosmic/cyber products user can circle search in S26 Ultra interface
    val feedProducts = listOf(
        Triple("Quantum Chronometer Smart Watch", "A wrist wear styled watch rendering dynamic holographic solar charts.", "galaxy_spectre_chrono.png"),
        Triple("Void Walker Anti-Gravity Hoverboard", "An high-gravity anti-magnetic levitating sports board crafted for space sport arenas.", "hover_deck_alpha.png"),
        Triple("Cygnus Robotic Sentinel Cat", "An autonomous electronic metallic cat capable of S-Pen communication grids.", "cyber_cat_sentinel.png")
    )

    val item = feedProducts[currentItemIndex]

    // Capture circular sweep gesture tracking on the target product image canvas
    var centerOffset by remember { mutableStateOf<Offset?>(null) }
    var userCircleRadius by remember { mutableStateOf(0f) }
    var localIsDrawing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppHeader(
            title = "Circle to Search",
            desc = "S-Pen Lasso or touch circle identifies on-screen items"
        )

        // S-Pen check warning banner
        if (!sPenExtracted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x1AEA580C), RoundedCornerShape(8.dp))
                    .border(BorderStroke(1.dp, Color(0xFFEA580C).copy(alpha = 0.3f)), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Info, null, tint = Color(0xFFEA580C), modifier = Modifier.size(16.dp))
                    Text(
                        text = "S26 Ultra S-Pen is docked. Pull out the S-Pen via the bottom cap plunger to activate high-precision Search selector!",
                        color = Color(0xFFFF8A5C),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Image interactive board
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.3f)
                .shadow(6.dp, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            border = BorderStroke(2.dp, if (sPenExtracted) GalaxySparklePrimary else Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(sPenExtracted) {
                        // Let user draw a circle only if S-Pen is extracted OR they just want to simulate drawing
                        detectDragGestures(
                            onDragStart = { offset ->
                                centerOffset = offset
                                userCircleRadius = 10f
                                localIsDrawing = true
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val cx = centerOffset?.x ?: 0f
                                val cy = centerOffset?.y ?: 0f
                                val px = change.position.x
                                val py = change.position.y
                                userCircleRadius = sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
                            },
                            onDragEnd = {
                                localIsDrawing = false
                                viewModel.performCircleToSearch(item.first)
                            }
                        )
                    }
                    .drawBehind {
                        // Drawing retro specs matrix
                        val cols = 15
                        val rows = 15
                        for (c in 0..cols) {
                            val x = size.width * (c.toFloat() / cols)
                            drawLine(Color.White.copy(alpha = 0.03f), Offset(x, 0f), Offset(x, size.height), 1f)
                        }
                        for (r in 0..rows) {
                            val y = size.height * (r.toFloat() / rows)
                            drawLine(Color.White.copy(alpha = 0.03f), Offset(0f, y), Offset(size.width, y), 1f)
                        }

                        // Draw user's lasso circle lasso coordinates
                        val center = centerOffset
                        if (center != null && userCircleRadius > 10f) {
                            val fillAlpha = if (localIsDrawing) 0.15f else 0.05f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        GalaxySparklePrimary.copy(alpha = fillAlpha),
                                        GalaxySparkleSecondary.copy(alpha = fillAlpha * 0.5f)
                                    ),
                                    center = center,
                                    radius = userCircleRadius
                                ),
                                center = center,
                                radius = userCircleRadius
                            )

                            drawCircle(
                                color = if (localIsDrawing) Color(0xFF00FFCC) else GalaxySparklePrimary,
                                radius = userCircleRadius,
                                center = center,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(15f, 10f),
                                        0f
                                    )
                                )
                            )

                            // Star points coordinate indicators
                            drawCircle(Color.White, 6f, center)
                        }
                    }
            ) {
                // Product central card styling
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0x338B5CF6), Color(0x333B82F6))
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (currentItemIndex) {
                                0 -> Icons.Default.Refresh // watch representation
                                1 -> Icons.Default.PlayArrow // hover representation
                                else -> Icons.Default.Face // cat representation
                            },
                            contentDescription = null,
                            tint = GalaxySparklePrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Text(
                        text = item.first,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = item.second,
                        color = Color.Gray,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.widthIn(max = 280.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (sPenExtracted) "✍️ Draw a S-Pen circle lasso around this card in S26 screen!" else "👆 Circle over card to identify search lookup",
                        color = if (sPenExtracted) Color(0xFF00FFCC) else Color.Gray,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                            .padding(6.dp)
                    )
                }

                // Next Item switcher
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                ) {
                    IconButton(
                        onClick = {
                            viewModel.currentSearchItemIndex.value = (currentItemIndex + 1) % feedProducts.size
                            centerOffset = null
                            userCircleRadius = 0f
                        },
                        modifier = Modifier.background(Color(0xFF1E1C27), CircleShape).size(32.dp)
                    ) {
                        Icon(Icons.Default.ArrowForward, "Next product", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        // Search verdicts output card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF13111C)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                if (isSearching) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LoadingSpinner()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Google Circle Search scanning item via Gemini AI...", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                } else if (searchVerdict.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Lasso items above using S-Pen to run Google Circle Search.",
                            color = Color.DarkGray,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "🔍 GOOGLE LENS AI SEARCH RESULT",
                            color = Color(0xFFA78BFA),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = searchVerdict,
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- 4. S-PEN SKETCH TO IMAGE APPLICATION ---

@Composable
fun SketchToImageApp(viewModel: GalaxyAiViewModel) {
    val prompt by viewModel.sketchPrompt.collectAsState()
    val style by viewModel.sketchArtStyle.collectAsState()
    val isGenerating by viewModel.isGeneratingSketch.collectAsState()
    val result by viewModel.generatedSketchResult.collectAsState()
    val lines by viewModel.sketchLines.collectAsState()
    val sPenExtracted by viewModel.sPenExtracted.collectAsState()

    val styles = listOf("Cinematic 3D Render", "Watercolor Illustration", "Cyberpunk Matte Paint", "Vincent Van Gogh Oil", "Tech line Art Blueprint")

    var currentLinePoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppHeader(
            title = "Sketch to Image",
            desc = "S-Pen stylus sketch coordinates generated into works"
        )

        // Draw Board Canvas Frame
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.3f),
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            border = BorderStroke(2.dp, if (sPenExtracted) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.05f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(sPenExtracted) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentLinePoints.clear()
                                currentLinePoints.add(offset.x to offset.y)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                currentLinePoints.add(change.position.x to change.position.y)
                            },
                            onDragEnd = {
                                if (currentLinePoints.isNotEmpty()) {
                                    viewModel.addSketchLine(
                                        SketchLine(points = currentLinePoints.toList())
                                    )
                                    currentLinePoints.clear()
                                }
                            }
                        )
                    }
                    .drawBehind {
                        // Draw established stable sketch lines
                        lines.forEach { line ->
                            val path = Path()
                            line.points.forEachIndexed { idx, pt ->
                                if (idx == 0) path.moveTo(pt.first, pt.second)
                                else path.lineTo(pt.first, pt.second)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF8B5CF6),
                                style = Stroke(width = line.strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            )
                        }

                        // Draw ongoing live line drawing coordinates right now
                        if (currentLinePoints.isNotEmpty()) {
                            val path = Path()
                            currentLinePoints.forEachIndexed { idx, pt ->
                                if (idx == 0) path.moveTo(pt.first, pt.second)
                                else path.lineTo(pt.first, pt.second)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF00FFCC),
                                style = Stroke(width = 8f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            )
                        }
                    }
            ) {
                // S-Pen coordinate status or clear controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xE61E1C27), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (sPenExtracted) "🖊️ Stylus Input Mode" else "👆 Finger Touch Mode",
                            color = if (sPenExtracted) Color(0xFF00FFCC) else Color.Gray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    if (lines.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearSketchCanvas() },
                            modifier = Modifier
                                .background(Color(0xFFEF4444).copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .size(28.dp)
                        ) {
                            Icon(Icons.Default.Delete, "Clear", tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                        }
                    }
                }

                if (lines.isEmpty() && currentLinePoints.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "✍️ Use S-Pen or finger to sketch a simple outline here...",
                            color = Color.DarkGray,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Generator details panel
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.3f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF100F17)),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "🎨 CREATIVE ART STUDIO BUILDER",
                        color = Color(0xFFFBBF24),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Art design config row
                item {
                    StyleChooser(
                        activeStyle = style,
                        styles = styles,
                        onSelectStyle = { viewModel.sketchArtStyle.value = it }
                    )
                }

                // Label prompt
                item {
                    BasicTextFieldCompactStyle(
                        value = prompt,
                        onValueChange = { viewModel.sketchPrompt.value = it },
                        placeholder = "Art Prompt: e.g. Astronaut fishing over galactic stream"
                    )
                }

                // Call generator trigger
                item {
                    Button(
                        onClick = { viewModel.performSketchToImage() },
                        colors = ButtonDefaults.buttonColors(containerColor = GalaxySparklePrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("sketch_generate_button")
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, null, tint = GalaxyGold, modifier = Modifier.size(16.dp))
                            Text("SKETCH TO IMAGE GENERATOR", fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }

                // Display result outputs
                item {
                    if (isGenerating) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                LoadingSpinner()
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Galaxy Creative AI imagining artwork render...", color = Color.Gray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    } else if (result.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0x331F1D2C)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "🌌 GENERATIVE GALLERY RENDERING",
                                    color = Color(0xFF10B981),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = result,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StyleChooser(
    activeStyle: String,
    styles: List<String>,
    onSelectStyle: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text("TARGET ARTWORK GRAPHIC STYLE", color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1C27), RoundedCornerShape(8.dp))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.05f)), RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(activeStyle, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(Color(0xFF1E1C27))
        ) {
            styles.forEach { style ->
                DropdownMenuItem(
                    text = { Text(style, color = Color.White, fontSize = 11.sp) },
                    onClick = {
                        onSelectStyle(style)
                        expanded = false
                    }
                )
            }
        }
    }
}

// --- CORE UTILITIES SUPPORT REPAIRS ---

@Composable
fun AppHeader(title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(GalaxySparklePrimary, GalaxySparkleSecondary)
                    ),
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Star, "Star", tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text(desc, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PresetBadge(label: String, onClick: (String) -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1E1C27))
            .clickable { onClick(label) }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = Color.LightGray,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LoadingSpinner() {
    CircularProgressIndicator(
        color = GalaxySparklePrimary,
        strokeWidth = 3.dp,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
fun BasicTextFieldCompactStyle(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    BasicTextFieldCompactStyle(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .background(Color(0xFF0F0E14), RoundedCornerShape(8.dp))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.04f)), RoundedCornerShape(8.dp))
            .padding(8.dp)
    )
}

@Composable
fun BasicTextFieldCompactStyle(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier
) {
    Box(modifier = modifier) {
        if (value.isEmpty()) {
            Text(placeholder, color = Color.DarkGray, fontSize = 12.sp)
        }
        // Minimal basic text field
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = Color.White,
                fontSize = 12.sp
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
            modifier = Modifier.fillMaxSize()
        )
    }
}

// Custom spinning graphics modifiers
fun Modifier.animateGalaxyStars(): Modifier = this.composed {
    val infiniteTransition = rememberInfiniteTransition()
    val rotAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    this.drawWithContent {
        rotate(rotAngle) {
            this@drawWithContent.drawContent()
        }
    }
}
