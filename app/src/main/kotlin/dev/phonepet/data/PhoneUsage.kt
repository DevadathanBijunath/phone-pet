package dev.phonepet.data

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Process
import androidx.core.graphics.drawable.toBitmap
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.health.UsageEvent
import java.time.ZoneId

data class InstalledApp(val id: String, val name: String, val icon: Bitmap?)

/** Everything the app reads from Android. Slow calls: keep them off the main thread. */
class PhoneUsage(private val context: Context) {
    private val stats = context.getSystemService(UsageStatsManager::class.java)

    fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun readPet(choices: Choices, now: Long = System.currentTimeMillis()): Reading {
        val zone = ZoneId.systemDefault()
        val access = hasAccess()
        val apps = choices.apps
        val events = if (access && apps.isNotEmpty()) events(PetHealth.historyStart(now, zone), now) else emptyList()
        return PetHealth.read(access, apps, events, choices.limitMinutes * PetHealth.MINUTE, now, zone)
    }

    // The newer event types are plain numbers. Older phones simply never send them.
    @SuppressLint("InlinedApi")
    private fun events(from: Long, until: Long): List<UsageEvent> {
        val raw: UsageEvents = stats.queryEvents(from, until) ?: return emptyList()
        val event = UsageEvents.Event()
        return buildList {
            while (raw.getNextEvent(event)) {
                val kind = when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> UsageEvent.Kind.OPENED
                    UsageEvents.Event.ACTIVITY_PAUSED -> UsageEvent.Kind.PAUSED
                    UsageEvents.Event.ACTIVITY_STOPPED -> UsageEvent.Kind.CLOSED
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEvent.Kind.SCREEN_OFF
                    UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEvent.Kind.SHUTDOWN
                    UsageEvents.Event.DEVICE_STARTUP -> UsageEvent.Kind.STARTUP
                    else -> continue
                }
                add(UsageEvent(event.timeStamp, kind, event.packageName.orEmpty(), event.className.orEmpty()))
            }
        }
    }

    /** Apps in the launcher, the most used in the last week first when we are allowed to know. */
    fun installedApps(iconPixels: Int): List<InstalledApp> {
        val packages = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
        } else {
            packages.queryIntentActivities(launcher, 0)
        }
        val used = weekUse()
        return found
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                InstalledApp(
                    id = it.activityInfo.packageName,
                    name = it.loadLabel(packages).toString(),
                    icon = runCatching { it.loadIcon(packages).toBitmap(iconPixels, iconPixels) }.getOrNull(),
                )
            }
            .sortedWith(compareByDescending<InstalledApp> { used[it.id] ?: 0 }.thenBy { it.name.lowercase() })
    }

    private fun weekUse(): Map<String, Long> {
        if (!hasAccess()) return emptyMap()
        val now = System.currentTimeMillis()
        return stats.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, now - 7 * 24 * PetHealth.HOUR, now)
            .orEmpty()
            .groupBy { it.packageName }
            .mapValues { (_, all) -> all.sumOf { it.totalTimeInForeground } }
    }
}
