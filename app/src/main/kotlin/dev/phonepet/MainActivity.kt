package dev.phonepet

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.core.view.WindowCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.phonepet.data.Choices
import dev.phonepet.data.DayNotes
import dev.phonepet.data.Echo
import dev.phonepet.data.MotionSensor
import dev.phonepet.data.PetSounds
import dev.phonepet.data.PhoneUsage
import dev.phonepet.health.DayNote
import dev.phonepet.health.PetHealth
import dev.phonepet.health.Reading
import dev.phonepet.health.Unknown
import dev.phonepet.peek.PeekService
import dev.phonepet.pets.Outfit
import dev.phonepet.pets.Wear
import dev.phonepet.ui.AboutPage
import dev.phonepet.ui.AccessPage
import dev.phonepet.ui.AppChoice
import dev.phonepet.ui.AppsPage
import dev.phonepet.ui.HomePage
import dev.phonepet.ui.LimitPage
import dev.phonepet.ui.Motion
import dev.phonepet.ui.PeekPage
import dev.phonepet.ui.isNight
import dev.phonepet.ui.PetPage
import dev.phonepet.ui.Talk
import dev.phonepet.ui.WeekPage
import dev.phonepet.ui.WelcomePage
import dev.phonepet.ui.duration
import dev.phonepet.ui.mood
import dev.phonepet.ui.text
import dev.phonepet.week.WeekDay
import dev.phonepet.week.shareIntent
import dev.phonepet.week.weekPicture
import dev.phonepet.widget.PetWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date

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
                    startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                }
            }
        }
        switchWatcher = watcher
        getSystemService(AppOpsManager::class.java).startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, watcher)
    }

    private fun stopWatchingSwitch() {
        switchWatcher?.let(getSystemService(AppOpsManager::class.java)::stopWatchingMode)
        switchWatcher = null
    }

    override fun onDestroy() {
        stopWatchingSwitch()
        super.onDestroy()
    }

    private fun openOverlaySwitch() {
        watchSwitch()
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}

private enum class Screen { WELCOME, ACCESS, APPS, LIMIT, HOME, PET, WEEK, PEEK, ABOUT }

@Composable
private fun PhonePetApp(openUsageAccess: () -> Unit, openOverlaySwitch: () -> Unit) {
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
    var outfit by remember { mutableStateOf(choices.outfit) }
    var notes by remember { mutableStateOf<List<DayNote>?>(null) }
    var presentsSeen by remember { mutableIntStateOf(choices.presentsSeen) }
    var peek by remember { mutableStateOf(choices.peek && PeekService.allowed(context)) }
    val goodDays = notes.orEmpty().count { it.good }

    // Read again whenever the app comes to the front or a choice changes, then once a minute.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, picked, limit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            peek = choices.peek && PeekService.allowed(context)
            PeekService.update(context)
            while (true) {
                val time = System.currentTimeMillis()
                reading = withContext(Dispatchers.IO) { usage.readPet(choices, time) }
                now = time
                notes = withContext(Dispatchers.IO) { DayNotes(context).update() }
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

    val motion = remember { Motion() }
    val talk = remember { Talk() }
    val echo = remember { Echo(talk) }
    val petSounds = remember { PetSounds(context) }
    var sounds by remember { mutableStateOf(choices.sounds) }
    var noPeek by remember { mutableStateOf(choices.noPeek) }
    val askForEars = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes -> if (yes) echo.toggle() }
    DisposableEffect(Unit) { onDispose { petSounds.close() } }
    LifecycleResumeEffect(screen) { onPauseOrDispose { echo.stop() } }
    val hour = remember(now) { LocalTime.now().let { it.hour + it.minute / 60f } }
    if (screen == Screen.HOME) {
        LaunchedEffect(lifecycle) {
            val sensor = MotionSensor(context, motion)
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                sensor.start()
                try {
                    awaitCancellation()
                } finally {
                    sensor.stop()
                }
            }
        }
    }
    // The clock at the top must be readable on the sky of the hour.
    val window = LocalActivity.current?.window
    val darkTheme = isSystemInDarkTheme()
    val darkTop = if (screen == Screen.HOME && reading != null) isNight(hour) else darkTheme
    LaunchedEffect(window, darkTop) {
        window?.let { WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = !darkTop }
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
            reading, lastMood, outfit, Wear.earned(goodDays).size > presentsSeen, peek, motion, talk, sounds, !peek && !noPeek, hour, now, { clockFormat.format(Date(it)) }, picked.size, limit,
            onSound = { if (sounds && talk.mode == Talk.Mode.QUIET) petSounds.play(it) },
            onTalk = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) echo.toggle()
                else askForEars.launch(Manifest.permission.RECORD_AUDIO)
            },
            onSounds = {
                sounds = !sounds
                choices.sounds = sounds
            },
            onNoPeek = {
                noPeek = true
                choices.noPeek = true
            },
            onAccess = { screen = Screen.ACCESS },
            onApps = { screen = Screen.APPS },
            onLimit = { screen = Screen.LIMIT },
            onPet = { screen = Screen.PET },
            onWeek = { screen = Screen.WEEK },
            onPeek = { screen = Screen.PEEK },
            onAbout = { screen = Screen.ABOUT },
        )
        Screen.PET -> {
            LaunchedEffect(goodDays) {
                presentsSeen = maxOf(presentsSeen, Wear.earned(goodDays).size)
                choices.presentsSeen = presentsSeen
            }
            PetPage(
                outfit, goodDays,
                onChange = {
                    outfit = it
                    choices.outfit = it
                    PetWidget.refreshSoon(context)
                },
                onDone = { screen = Screen.HOME },
            )
        }
        Screen.WEEK -> Week(outfit, notes, reading, onBack = { screen = Screen.HOME })
        Screen.PEEK -> PeekPage(
            peek,
            onTurnOn = {
                // Remembered now, so it starts whenever the switch in Android is turned on.
                choices.peek = true
                if (PeekService.allowed(context)) {
                    peek = true
                    PeekService.update(context)
                } else {
                    openOverlaySwitch()
                }
            },
            onTurnOff = {
                choices.peek = false
                peek = false
                PeekService.update(context)
            },
            onBack = { screen = Screen.HOME },
        )
        Screen.ABOUT -> AboutPage(onCoffee = { openCoffee(context) }, onBack = { screen = Screen.HOME })
    }
}

/** Hands the page to the phone's browser. The app itself never goes online. */
private fun openCoffee(context: Context) {
    val link = context.getString(R.string.coffee_link)
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.coffee_no_browser, link), Toast.LENGTH_LONG).show()
    }
}

/** The last seven days, today included. */
@Composable
private fun Week(outfit: Outfit, notes: List<DayNote>?, reading: Reading?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now()
    val dates = (6L downTo 0L).map(today::minusDays)
    val byDate = notes.orEmpty().associateBy { it.date }
    val known = reading as? Reading.Known
    val days = dates.map { date ->
        val name = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
        val note = byDate[date]
        when {
            date == today && known != null ->
                WeekDay(name, stringResource(R.string.week_so_far, duration(known.usedToday / PetHealth.MINUTE).text()), mood(known.condition))
            note != null -> WeekDay(name, duration(note.usedMinutes.toLong()).text(), mood(note.mood))
            else -> WeekDay(name, stringResource(R.string.week_empty), null)
        }
    }
    val good = dates.count { byDate[it]?.good == true }
    val summary = pluralStringResource(R.plurals.week_good, good, good)
    val title = stringResource(R.string.week_picture_title)
    val name = stringResource(R.string.app_name)
    val range = remember(today, locale) {
        val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
        "${dates.first().format(format)} – ${dates.last().format(format)}"
    }
    val picture by produceState<Bitmap?>(null, outfit, days.map { it.time to it.mood }) {
        if (notes != null) value = withContext(Dispatchers.Default) { weekPicture(outfit, title, range, days, summary, name) }
    }
    WeekPage(
        picture?.asImageBitmap(),
        days.joinToString { "${it.name}: ${it.time}" },
        onShare = {
            picture?.let { scope.launch { context.startActivity(withContext(Dispatchers.IO) { shareIntent(context, it) }) } }
        },
        onBack,
    )
}

private fun Reading?.lacksAccess() =
    this is Reading.NotSure && why == Unknown.NO_ACCESS
