package com.gamebooster.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.gamebooster.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PerfProfile { BALANCED, PRO_PERFORMANCE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            window.setSustainedPerformanceMode(true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bestMode = display?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }

        setContent {
            GameBoosterTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BgDark
                ) {
                    GameBoosterScreen(
                        onKeepScreenOnChanged = { keepOn ->
                            if (keepOn) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun GameBoosterScreen(onKeepScreenOnChanged: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stats by remember { mutableStateOf(SystemMonitor.getStats(context)) }
    var profile by remember { mutableStateOf(PerfProfile.PRO_PERFORMANCE) }
    var dndEnabled by remember { mutableStateOf(BoosterController.isDndEnabled(context)) }
    var brightnessBoost by remember { mutableStateOf(false) }
    var hudEnabled by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var games by remember { mutableStateOf(GameRepository.loadApps(context, false)) }
    var isBoosting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onKeepScreenOnChanged(true)
        while (true) {
            val ping = withContext(Dispatchers.IO) { SystemMonitor.measurePingMs() }
            stats = SystemMonitor.getStats(context, ping)
            delay(2500L)
        }
    }

    LaunchedEffect(showAllApps) {
        games = GameRepository.loadApps(context, showAllApps)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PERFORMANCE MODE",
                        color = NeonCyan,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Zero-Risk Gaming Optimizer",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
                Icon(
                    imageVector = Icons.Default.RocketLaunch,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // System Telemetry (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = "RAM USAGE",
                        value = "${stats.ramUsagePercent}%",
                        subtitle = "${stats.availRamMb} MB Free",
                        accent = if (stats.ramUsagePercent > 80) NeonRed else NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "NETWORK PING",
                        value = if (stats.pingMs > 0) "${stats.pingMs} ms" else "--",
                        subtitle = if (stats.pingMs in 1..60) "Low Latency" else if (stats.pingMs > 60) "Moderate" else "Checking...",
                        accent = if (stats.pingMs in 1..60) NeonEmerald else NeonAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = "THERMAL / TEMP",
                        value = String.format("%.1f°C", stats.batteryTempC),
                        subtitle = if (stats.batteryTempC >= 40f) "Warm - Watch Heat" else "Optimal (${stats.batteryLevel}%)",
                        accent = if (stats.batteryTempC >= 40f) NeonRed else NeonEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "STORAGE FREE",
                        value = String.format("%.0f GB", stats.freeStorageGb),
                        subtitle = "Internal",
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Performance Profile + Quick Boost
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PERFORMANCE PROFILE",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (profile == PerfProfile.PRO_PERFORMANCE) "Pro Performance" else "Balanced",
                            color = NeonCyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        enabled = !isBoosting,
                        onClick = {
                            isBoosting = true
                            scope.launch {
                                val freedMb = withContext(Dispatchers.IO) {
                                    SystemMonitor.safeTrimMemory(context)
                                }
                                stats = SystemMonitor.getStats(context, stats.pingMs)
                                isBoosting = false
                                Toast.makeText(
                                    context,
                                    "Memory trimmed! +$freedMb MB freed",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = BgDark),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBoosting) "..." else "Quick Boost", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = profile == PerfProfile.BALANCED,
                        onClick = { profile = PerfProfile.BALANCED },
                        label = { Text("Balanced") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = profile == PerfProfile.PRO_PERFORMANCE,
                        onClick = { profile = PerfProfile.PRO_PERFORMANCE },
                        label = { Text("Pro Performance") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Gaming Presets
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "GAMING PRESETS",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                ToggleRow(
                    icon = Icons.Default.DoNotDisturbOn,
                    title = "Do Not Disturb (Block Notifications)",
                    checked = dndEnabled,
                    onCheckedChange = { enable ->
                        if (!BoosterController.hasDndPermission(context)) {
                            BoosterController.requestDndPermission(context)
                            Toast.makeText(context, "Grant Do Not Disturb access first", Toast.LENGTH_SHORT).show()
                        } else {
                            BoosterController.setDndEnabled(context, enable)
                            dndEnabled = enable
                        }
                    }
                )

                ToggleRow(
                    icon = Icons.Default.BrightnessHigh,
                    title = "Brightness Lock (${if (profile == PerfProfile.PRO_PERFORMANCE) "85%" else "65%"})",
                    checked = brightnessBoost,
                    onCheckedChange = { enable ->
                        if (!BoosterController.hasWriteSettingsPermission(context)) {
                            BoosterController.requestWriteSettingsPermission(context)
                            Toast.makeText(context, "Allow Modify System Settings first", Toast.LENGTH_SHORT).show()
                        } else {
                            val target = if (profile == PerfProfile.PRO_PERFORMANCE) 85 else 65
                            BoosterController.setBrightnessPercent(context, if (enable) target else 50)
                            brightnessBoost = enable
                        }
                    }
                )

                ToggleRow(
                    icon = Icons.Default.Speed,
                    title = "Floating FPS, Ping & Temp HUD",
                    checked = hudEnabled,
                    onCheckedChange = { enable ->
                        if (enable && !BoosterController.hasOverlayPermission(context)) {
                            BoosterController.requestOverlayPermission(context)
                            Toast.makeText(context, "Allow Display Over Other Apps first", Toast.LENGTH_SHORT).show()
                        } else {
                            val svc = Intent(context, FloatingHudService::class.java)
                            if (enable) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startForegroundService(svc)
                                } else {
                                    context.startService(svc)
                                }
                            } else {
                                context.stopService(svc)
                            }
                            hudEnabled = enable
                        }
                    }
                )
            }
        }

        // Games Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "INSTALLED GAMES (${games.size})",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                TextButton(onClick = { showAllApps = !showAllApps }) {
                    Text(
                        text = if (showAllApps) "Games Only" else "Show All Apps",
                        color = NeonCyan,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (games.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardDark)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tagged games found. Tap 'Show All Apps' to launch any app in Performance Mode.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(games, key = { it.packageName }) { game ->
                GameRow(
                    game = game,
                    onBoostAndLaunch = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                SystemMonitor.safeTrimMemory(context, game.packageName)
                            }
                            if (dndEnabled && BoosterController.hasDndPermission(context)) {
                                BoosterController.setDndEnabled(context, true)
                            }
                            if (brightnessBoost && BoosterController.hasWriteSettingsPermission(context)) {
                                val target = if (profile == PerfProfile.PRO_PERFORMANCE) 85 else 65
                                BoosterController.setBrightnessPercent(context, target)
                            }
                            BoosterController.setMediaVolumePercent(
                                context,
                                if (profile == PerfProfile.PRO_PERFORMANCE) 85 else 70
                            )
                            BoosterController.launchGame(context, game.packageName)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardDark)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(text = title, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, color = accent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = subtitle, color = TextSecondary, fontSize = 11.sp)
    }
}

@Composable
fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
            Text(text = title, color = TextPrimary, fontSize = 14.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun GameRow(game: GameApp, onBoostAndLaunch: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardDark)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            val bmp = remember(game.packageName) {
                game.icon?.toBitmap(width = 96, height = 96)?.asImageBitmap()
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = game.name,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            Column {
                Text(text = game.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (game.isTaggedGame) "Game" else "App",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
        Button(
            onClick = onBoostAndLaunch,
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BgDark),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "Boost", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
