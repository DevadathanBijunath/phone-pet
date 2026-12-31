package dev.phonepet

import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.net.toUri
import dev.phonepet.peek.PeekService

/**
 * The app starts here. This shows [PhonePetApp] and opens the two pages in Android's own settings where
 * the person allows things.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PhonePetApp(::openUsageAccess, ::openOverlaySwitch) }
        PeekService.update(this)
    }

    private fun openUsageAccess() {
        val settings = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        try {
            // Most phones jump straight to this app's switch.
            startActivity(Intent(settings).setData("package:$packageName".toUri()))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(settings)
            } catch (_: ActivityNotFoundException) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    private fun openOverlaySwitch() {
        watchSwitch()
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private var switchWatcher: AppOpsManager.OnOpChangedListener? = null

    /** Starts the timer and comes back here in the moment the switch is turned on. */
    private fun watchSwitch() {
        stopWatchingSwitch()
        val app = applicationContext
        val watcher = AppOpsManager.OnOpChangedListener { _, _ ->
            runOnUiThread {
                if (switchWatcher != null && PeekService.allowed(app)) {
                    stopWatchingSwitch()
                    PeekService.update(app)
                    val back = Intent(app, MainActivity::class.java)
                    startActivity(back.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                }
            }
        }
        switchWatcher = watcher
        getSystemService(AppOpsManager::class.java)
            .startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, watcher)
    }

    private fun stopWatchingSwitch() {
        switchWatcher?.let(getSystemService(AppOpsManager::class.java)::stopWatchingMode)
        switchWatcher = null
    }

    override fun onDestroy() {
        stopWatchingSwitch()
        super.onDestroy()
    }
}

/** Hands the page to the phone's browser. The app itself never goes online. */
internal fun openCoffee(context: Context) {
    val link = context.getString(R.string.coffee_link)
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.coffee_no_browser, link), Toast.LENGTH_LONG).show()
    }
}
