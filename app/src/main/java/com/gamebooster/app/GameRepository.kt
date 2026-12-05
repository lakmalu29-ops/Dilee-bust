package com.gamebooster.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build

data class GameApp(
    val name: String,
    val packageName: String,
    val icon: Drawable?,
    val isTaggedGame: Boolean
)

object GameRepository {
    fun loadApps(context: Context, includeNonGames: Boolean = false): List<GameApp> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        return installed.mapNotNull { appInfo ->
            if (appInfo.packageName == selfPkg) return@mapNotNull null
            val launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName) ?: return@mapNotNull null

            val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            } else {
                @Suppress("DEPRECATION")
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }

            if (!includeNonGames && !isGame) return@mapNotNull null

            val label = pm.getApplicationLabel(appInfo).toString()
            val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()
            GameApp(
                name = label,
                packageName = appInfo.packageName,
                icon = icon,
                isTaggedGame = isGame
            )
        }.sortedWith(compareByDescending<GameApp> { it.isTaggedGame }.thenBy { it.name.lowercase() })
    }
}
