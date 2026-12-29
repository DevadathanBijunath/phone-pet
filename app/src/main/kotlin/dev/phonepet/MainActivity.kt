package dev.phonepet

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.phonepet.data.Choices
import dev.phonepet.data.PhoneUsage
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.health.Unknown
import dev.phonepet.ui.AboutPage
import dev.phonepet.ui.AccessPage
import dev.phonepet.ui.AppChoice
import dev.phonepet.ui.AppsPage
import dev.phonepet.ui.HomePage
import dev.phonepet.ui.LimitPage
import dev.phonepet.ui.WelcomePage
import dev.phonepet.ui.mood
import dev.phonepet.widget.PetWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PhonePetApp(::openUsageAccess) }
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
}

private enum class Screen { WELCOME, ACCESS, APPS, LIMIT, HOME, ABOUT }

@Composable
private fun PhonePetApp(openUsageAccess: () -> Unit) {
    val context = LocalContext.current
    val choices = remember { Choices(context) }
    val usage = remember { PhoneUsage(context.applicationContext) }

    var setUp by remember { mutableStateOf(choices.setUp) }
    var screen by rememberSaveable { mutableStateOf(if (setUp) Screen.HOME else Screen.WELCOME) }
    var picked by remember { mutableStateOf(choices.apps) }
    var limit by remember { mutableIntStateOf(choices.limitMinutes) }
    var reading by remember { mutableStateOf<Reading?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var apps by remember { mutableStateOf<List<AppChoice>?>(null) }

    // Read again whenever the app comes to the front or a choice changes, then once a minute.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, picked, limit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val time = System.currentTimeMillis()
                reading = withContext(Dispatchers.IO) { usage.readPet(choices, time) }
                now = time
                if (screen == Screen.ACCESS && withContext(Dispatchers.IO) { usage.hasAccess() }) {
                    screen = if (setUp) Screen.HOME else Screen.APPS
                }
                PetWidget.refreshSoon(context)
                delay(PetHealth.MINUTE)
            }
        }
    }

    if (screen == Screen.APPS) {
        LaunchedEffect(Unit) {
            apps = withContext(Dispatchers.IO) { usage.installedApps().map { AppChoice(it.id, it.name) } }
        }
    }
    val icons = remember { mutableMapOf<String, ImageBitmap?>() }
    val iconPixels = with(LocalDensity.current) { 40.dp.roundToPx() }

    // The pet starts from the mood it had last time, so getting better overnight is something you see.
    val lastMood = remember { choices.lastMood }
    if (screen == Screen.HOME) {
        LaunchedEffect(reading) { (reading as? Reading.Known)?.let { choices.lastMood = mood(it) } }
    }

    BackHandler(enabled = screen != Screen.HOME && screen != Screen.WELCOME) {
        screen = when {
            setUp -> Screen.HOME
            screen == Screen.LIMIT -> Screen.APPS
            screen == Screen.APPS && reading.lacksAccess() -> Screen.ACCESS
            else -> Screen.WELCOME
        }
    }

    val clockFormat = remember(now) { DateFormat.getTimeFormat(context) }
    val buttonText = stringResource(if (setUp) R.string.done else R.string.next)

    when (screen) {
        Screen.WELCOME -> WelcomePage(onStart = { screen = if (usage.hasAccess()) Screen.APPS else Screen.ACCESS })
        Screen.ACCESS -> AccessPage(openUsageAccess, onLater = { screen = if (setUp) Screen.HOME else Screen.APPS })
        Screen.APPS -> AppsPage(
            apps, picked, buttonText,
            icon = { id ->
                icons.getOrPut(id) { withContext(Dispatchers.IO) { usage.icon(id, iconPixels)?.asImageBitmap() } }
            },
            onPick = { id, on ->
                picked = if (on) picked + id else picked - id
                choices.apps = picked
            },
            onDone = { screen = if (setUp) Screen.HOME else Screen.LIMIT },
        )
        Screen.LIMIT -> LimitPage(
            limit, stringResource(R.string.done),
            onChange = {
                limit = it
                choices.limitMinutes = it
            },
            onDone = {
                choices.setUp = true
                setUp = true
                screen = Screen.HOME
            },
        )
        Screen.HOME -> HomePage(
            reading, lastMood, now, { clockFormat.format(Date(it)) }, picked.size, limit,
            onAccess = { screen = Screen.ACCESS },
            onApps = { screen = Screen.APPS },
            onLimit = { screen = Screen.LIMIT },
            onAbout = { screen = Screen.ABOUT },
        )
        Screen.ABOUT -> AboutPage(onBack = { screen = Screen.HOME })
    }
}

private fun Reading?.lacksAccess() =
    this is Reading.NotSure && why == Unknown.NO_ACCESS
