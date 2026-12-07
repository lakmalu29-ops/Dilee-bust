package com.dilee.gamebooster

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.dilee.gamebooster.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PerfProfile(val label: String, val brightness: Int, val volume: Int) {
    COOL("Cool Saver", 60, 65),
    BALANCED("Balanced", 75, 75),
    PRO("Pro Turbo", 85, 85)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
            DileeBoosterTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    DileeBoosterScreen(
                        onKeepScreenOnChanged = { keepOn ->
                            if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DileeBoosterScreen(onKeepScreenOnChanged: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stats by remember { mutableStateOf(SystemMonitor.getStats(context)) }
    var profile by remember { mutableStateOf(PerfProfile.PRO) }
    var dndEnabled by remember { mutableStateOf(BoosterController.isDndEnabled(context)) }
    var smartAutoClean by remember { mutableStateOf(true) }
    var hudEnabled by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var games by remember { mutableStateOf(GameRepository.loadApps(context, false)) }
    var isBoosting by remember { mutableStateOf(false) }
    var lastBoostMsg by remember { mutableStateOf("Ready to Boost") }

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
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DILEE BOOSTER",
                        color = NeonCyan,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Pro Gaming Engine v4.0 • Release",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Surface(
                    color = NeonEmerald.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = if (stats.pingMs > 0) "${stats.pingMs} ms" else "ONLINE",
                        color = NeonEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Animated Turbo Gauge Card
        item {
            val freePercent = (100 - stats.ramUsagePercent).coerceIn(5, 100)
            val sweep by animateFloatAsState(
                targetValue = (stats.ramUsagePercent / 100f) * 240f,
                animationSpec = tween(700),
                label = "gauge"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardDark)
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = Color(0xFF1E293B),
                            startAngle = 150f,
                            sweepAngle = 240f,
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = if (stats.ramUsagePercent > 80) NeonRed else NeonCyan,
                            startAngle = 150f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${stats.ramUsagePercent}%",
                            color = TextPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "RAM USED",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$freePercent% Free",
                            color = NeonEmerald,
                            fontSize = 11.sp
                        )
                    }
                }

                Text(
                    text = lastBoostMsg,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))

                Button(
                    enabled = !isBoosting,
                    onClick = {
                        isBoosting = true
                        scope.launch {
                            val freed = withContext(Dispatchers.IO) { SystemMonitor.safeTrimMemory(context) }
                            val ping = withContext(Dispatchers.IO) { SystemMonitor.measurePingMs() }
                            stats = SystemMonitor.getStats(context, ping)
                            lastBoostMsg = "Boosted! +${freed} MB freed • Temp ${String.format("%.1f", stats.batteryTempC)}°C"
                            isBoosting = false
                            Toast.makeText(context, lastBoostMsg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BgDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isBoosting) "OPTIMIZING..." else "TURBO BOOST NOW",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
        }

        // Telemetry Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat("TEMP", String.format("%.1f°C", stats.batteryTempC), if (stats.batteryTempC >= 40f) NeonRed else NeonEmerald, Modifier.weight(1f))
                MiniStat("BATTERY", "${stats.batteryLevel}%", NeonCyan, Modifier.weight(1f))
                MiniStat("STORAGE", String.format("%.0f GB", stats.freeStorageGb), NeonPurple, Modifier.weight(1f))
            }
        }

        // Profile Selector
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PerfProfile.entries.forEach { p ->
                    FilterChip(
                        selected = profile == p,
                        onClick = { profile = p },
                        label = { Text(p.label, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Controls Card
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
                Text("PRO TOOLS & OVERLAYS", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                ToggleRow(Icons.Default.DoNotDisturbOn, "Do Not Disturb", dndEnabled) { enable ->
                    if (!BoosterController.hasDndPermission(context)) {
                        BoosterController.requestDndPermission(context)
                    } else {
                        BoosterController.setDndEnabled(context, enable)
                        dndEnabled = enable
                    }
                }

                ToggleRow(Icons.Default.Bolt, "Smart Auto-Clean (RAM ≥80%)", smartAutoClean) { enable ->
                    smartAutoClean = enable
                }

                ToggleRow(Icons.Default.Speed, "Pull-Out Gaming Sidebar", hudEnabled) { enable ->
                    if (enable && !BoosterController.hasOverlayPermission(context)) {
                        BoosterController.requestOverlayPermission(context)
                    } else {
                        val svc = Intent(context, FloatingHudService::class.java).apply { putExtra("smart_clean", smartAutoClean) }
                        if (enable) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(svc)
                            else context.startService(svc)
                        } else {
                            context.stopService(svc)
                        }
                        hudEnabled = enable
                    }
                }
            }
        }

        // Games List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GAMES (${games.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showAllApps = !showAllApps }) {
                    Text(if (showAllApps) "Games Only" else "Show All Apps", color = NeonCyan, fontSize = 12.sp)
                }
            }
        }

        items(games, key = { it.packageName }) { game ->
            GameRow(game = game) {
                scope.launch {
                    withContext(Dispatchers.IO) { SystemMonitor.safeTrimMemory(context, game.packageName) }
                    if (dndEnabled && BoosterController.hasDndPermission(context)) BoosterController.setDndEnabled(context, true)
                    if (BoosterController.hasOverlayPermission(context)) {
                        val svc = Intent(context, FloatingHudService::class.java).apply { putExtra("smart_clean", smartAutoClean) }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(svc)
                        else context.startService(svc)
                        hudEnabled = true
                    }
                    BoosterController.launchGame(context, game.packageName)
                }
            }
        }
    }
}

@Composable
fun MiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardDark)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(value, color = color, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun ToggleRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
            Text(title, color = TextPrimary, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun GameRow(game: GameApp, onLaunch: () -> Unit) {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            val bmp = remember(game.packageName) { game.icon?.toBitmap(96, 96)?.asImageBitmap() }
            if (bmp != null) {
                Image(bmp, contentDescription = game.name, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
            }
            Column {
                Text(game.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(if (game.isTaggedGame) "Game" else "App", color = TextSecondary, fontSize = 11.sp)
            }
        }
        Button(
            onClick = onLaunch,
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BgDark),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Play", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
