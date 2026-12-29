package dev.phonepet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit

/** One page: content that scrolls, with its buttons always in reach at the bottom. */
@Composable
fun Page(buttons: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Look.background).safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().padding(horizontal = 24.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 24.dp), content = content)
            Column(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = buttons,
            )
        }
    }
}

@Composable
fun WelcomePage(onStart: () -> Unit) = Page(
    buttons = { BigButton(stringResource(R.string.start), onStart) },
) {
    Pet(rememberPet(Mood.HEALTHY, Outfit()), stringResource(R.string.app_name), Modifier.fillMaxWidth().height(300.dp))
    Spacer(Modifier.height(16.dp))
    Title(stringResource(R.string.welcome_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.welcome_body), Look.body)
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.welcome_promise), Look.body, color = Look.inkSoft)
}

@Composable
fun AccessPage(onOpenSettings: () -> Unit, onLater: () -> Unit) = Page(
    buttons = {
        BigButton(stringResource(R.string.access_open), onOpenSettings)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.access_later), onLater)
    },
) {
    Title(stringResource(R.string.access_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.access_body), Look.body)
    Spacer(Modifier.height(24.dp))
    Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp), Arrangement.spacedBy(16.dp)) {
        Fact(R.string.access_can_title, R.string.access_can)
        Fact(R.string.access_cannot_title, R.string.access_cannot)
        Fact(R.string.access_offline_title, R.string.access_offline)
    }
    Spacer(Modifier.height(20.dp))
    Say(stringResource(R.string.access_help), Look.small, color = Look.inkSoft)
}

@Composable
internal fun Fact(title: Int, body: Int) = Column {
    Say(stringResource(title), Look.label.copy(fontWeight = FontWeight.Bold))
    Spacer(Modifier.height(2.dp))
    Say(stringResource(body), Look.body)
}

class AppChoice(val id: String, val name: String)

@Composable
fun AppsPage(apps: List<AppChoice>?, picked: Set<String>, buttonText: String, icon: suspend (String) -> ImageBitmap?, onPick: (String, Boolean) -> Unit, onDone: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val shown = apps?.filter { it.name.contains(search.trim(), ignoreCase = true) }
    Box(Modifier.fillMaxSize().background(Look.background).safeDrawingPadding().imePadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 24.dp).padding(top = 24.dp, bottom = 16.dp)) {
                Title(stringResource(R.string.apps_title))
                Spacer(Modifier.height(8.dp))
                Say(stringResource(R.string.apps_body), Look.body)
                Spacer(Modifier.height(16.dp))
                SearchBox(search) { search = it }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp)).background(Look.ground),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (shown.isNullOrEmpty()) {
                    item {
                        val text = if (shown == null) R.string.apps_loading else R.string.apps_none_found
                        Say(stringResource(text), Look.body, Modifier.padding(20.dp), Look.inkSoft)
                    }
                } else {
                    items(shown, key = { it.id }) { app -> AppRow(app, icon, app.id in picked) { onPick(app.id, it) } }
                }
            }
            BigButton(buttonText, onDone, Modifier.padding(horizontal = 24.dp, vertical = 16.dp), enabled = picked.isNotEmpty())
        }
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit) {
    val label = stringResource(R.string.apps_search)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = Look.body.copy(color = Look.ink),
        singleLine = true,
        cursorBrush = SolidColor(Look.ink),
        decorationBox = { field ->
            Box(Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(Look.ground).padding(horizontal = 16.dp), Alignment.CenterStart) {
                if (value.isEmpty()) Say(label, Look.body, color = Look.inkSoft)
                field()
            }
        },
    )
}

@Composable
private fun AppRow(app: AppChoice, icon: suspend (String) -> ImageBitmap?, picked: Boolean, onPick: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(picked, role = Role.Checkbox, onValueChange = onPick)
        .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    val picture by produceState<ImageBitmap?>(null, app.id) { value = icon(app.id) }
    picture?.let { Image(it, null, Modifier.size(40.dp)) } ?: Box(Modifier.size(40.dp).clip(CircleShape).background(Look.line))
    Say(app.name, Look.label, Modifier.weight(1f))
    Tick(picked)
}

@Composable
private fun Tick(on: Boolean) {
    val ink = Look.ink
    val mark = Look.ground
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier.size(28.dp).clip(shape)
            .then(if (on) Modifier.background(ink) else Modifier.border(2.dp, Look.inkSoft, shape))
            .drawBehind {
                if (!on) return@drawBehind
                val corner = Offset(size.width * .43f, size.height * .68f)
                drawLine(mark, Offset(size.width * .27f, size.height * .52f), corner, 3.dp.toPx(), StrokeCap.Round)
                drawLine(mark, corner, Offset(size.width * .73f, size.height * .34f), 3.dp.toPx(), StrokeCap.Round)
            },
    )
}

/** Small steps for short limits, bigger ones for long limits. */
internal fun nextLimit(minutes: Int, up: Boolean): Int {
    val steps = (5..60 step 5) + (75..180 step 15) + (210..480 step 30)
    return if (up) steps.firstOrNull { it > minutes } ?: steps.last() else steps.lastOrNull { it < minutes } ?: steps.first()
}

@Composable
fun LimitPage(minutes: Int, buttonText: String, onChange: (Int) -> Unit, onDone: () -> Unit) = Page(
    buttons = { BigButton(buttonText, onDone) },
) {
    Title(stringResource(R.string.limit_title))
    Spacer(Modifier.height(12.dp))
    Say(stringResource(R.string.limit_body), Look.body)
    Spacer(Modifier.height(32.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Look.ground).padding(20.dp)) {
        Say(
            duration(minutes.toLong()).text(), Look.number,
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, align = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            StepButton(false, stringResource(R.string.limit_less), Modifier.weight(1f)) { onChange(nextLimit(minutes, up = false)) }
            StepButton(true, stringResource(R.string.limit_more), Modifier.weight(1f)) { onChange(nextLimit(minutes, up = true)) }
        }
    }
    Spacer(Modifier.height(16.dp))
    Say(stringResource(R.string.limit_change), Look.small, color = Look.inkSoft)
}

@Composable
private fun StepButton(plus: Boolean, label: String, modifier: Modifier, onClick: () -> Unit) {
    val ink = Look.ink
    Box(
        modifier.height(64.dp).clip(RoundedCornerShape(18.dp)).background(Look.background)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .drawBehind {
                val arm = 10.dp.toPx()
                drawLine(ink, center - Offset(arm, 0f), center + Offset(arm, 0f), 3.dp.toPx(), StrokeCap.Round)
                if (plus) drawLine(ink, center - Offset(0f, arm), center + Offset(0f, arm), 3.dp.toPx(), StrokeCap.Round)
            },
    )
}

@Composable
fun AboutPage(onCoffee: () -> Unit, onBack: () -> Unit) = Page(
    buttons = { BigButton(stringResource(R.string.back), onBack) },
) {
    Title(stringResource(R.string.about_title))
    Spacer(Modifier.height(20.dp))
    Column(Modifier.clip(RoundedCornerShape(24.dp)).background(Look.ground).padding(20.dp), Arrangement.spacedBy(20.dp)) {
        Fact(R.string.about_feel_title, R.string.about_feel)
        Fact(R.string.about_better_title, R.string.about_better)
        Fact(R.string.about_widget_title, R.string.about_widget)
        Fact(R.string.about_private_title, R.string.about_private)
    }
    // The only place that mentions money. Never near the pet, and nothing in the app depends on it.
    Box(
        Modifier
            .padding(vertical = 12.dp)
            .align(Alignment.CenterHorizontally)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onCoffee)
            .padding(horizontal = 16.dp),
        Alignment.Center,
    ) {
        Say(stringResource(R.string.coffee), Look.small.copy(textDecoration = TextDecoration.Underline), color = Look.inkSoft)
    }
}
