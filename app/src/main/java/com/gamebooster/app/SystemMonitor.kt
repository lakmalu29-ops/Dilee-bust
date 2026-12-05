package com.gamebooster.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.net.InetSocketAddress
import java.net.Socket

data class SystemStats(
    val totalRamGb: Float,
    val usedRamGb: Float,
    val availRamMb: Long,
    val ramUsagePercent: Int,
    val freeStorageGb: Float,
    val batteryLevel: Int,
    val batteryTempC: Float,
    val pingMs: Int
)

object SystemMonitor {
    fun getStats(context: Context, pingMs: Int = -1): SystemStats {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val availGb = memInfo.availMem / (1024f * 1024f * 1024f)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedGb = (totalGb - availGb).coerceAtLeast(0f)
        val ramPercent = if (totalGb > 0f) ((usedGb / totalGb) * 100f).toInt().coerceIn(0, 100) else 0

        val statFs = StatFs(Environment.getDataDirectory().path)
        val freeStorageGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        return SystemStats(
            totalRamGb = totalGb,
            usedRamGb = usedGb,
            availRamMb = availMb,
            ramUsagePercent = ramPercent,
            freeStorageGb = freeStorageGb,
            batteryLevel = batteryPercent,
            batteryTempC = tempC,
            pingMs = pingMs
        )
    }

    fun measurePingMs(): Int {
        return try {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 1500)
            }
            (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            -1
        }
    }

    fun safeTrimMemory(context: Context, excludePackage: String? = null): Long {
        val before = getStats(context).availRamMb
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = context.packageManager
        val selfPkg = context.packageName

        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        for (info in installed) {
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!isSystem && info.packageName != selfPkg && info.packageName != excludePackage) {
                runCatching { am.killBackgroundProcesses(info.packageName) }
            }
        }
        runCatching { context.cacheDir.deleteRecursively() }
        System.gc()
        val after = getStats(context).availRamMb
        return (after - before).coerceAtLeast(0L)
    }
}
