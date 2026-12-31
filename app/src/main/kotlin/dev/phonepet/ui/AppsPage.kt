package dev.phonepet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.phonepet.R

/** One app in the list. [id] is its Android name, like com.example.app. */
class AppChoice(val id: String, val name: String)

/** Pick the apps that make the pet sick. [apps] is null while the list is still loading. */
@Composable
fun AppsPage(
    apps: List<AppChoice>?,
    picked: Set<String>,
    buttonText: String,
    icon: suspend (String) -> ImageBitmap?,
    onPick: (String, Boolean) -> Unit,
    onDone: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val shown = apps?.filter { it.name.contains(search.trim(), ignoreCase = true) }
    Box(
        Modifier.fillMaxSize().background(Look.background).safeDrawingPadding().imePadding(),
        Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 24.dp).padding(top = 24.dp, bottom = 16.dp)) {
                Title(stringResource(R.string.apps_title))
                Spacer(Modifier.height(8.dp))
                Say(stringResource(R.string.apps_body), Look.body)
                Spacer(Modifier.height(16.dp))
                SearchBox(search) { search = it }
            }
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Look.ground),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (shown.isNullOrEmpty()) {
                    item {
                        val text = if (shown == null) R.string.apps_loading else R.string.apps_none_found
                        Say(stringResource(text), Look.body, Modifier.padding(20.dp), Look.inkSoft)
                    }
                } else {
                    items(shown, key = { it.id }) { app ->
                        AppRow(app, icon, app.id in picked) { onPick(app.id, it) }
                    }
                }
            }
            BigButton(
                buttonText, onDone,
                Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                enabled = picked.isNotEmpty(),
            )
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
            Box(
                Modifier
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Look.ground)
                    .padding(horizontal = 16.dp),
                Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Say(label, Look.body, color = Look.inkSoft)
                field()
            }
        },
    )
}

@Composable
private fun AppRow(
    app: AppChoice,
    icon: suspend (String) -> ImageBitmap?,
    picked: Boolean,
    onPick: (Boolean) -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(picked, role = Role.Checkbox, onValueChange = onPick)
        .heightIn(min = 60.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    val picture by produceState<ImageBitmap?>(null, app.id) { value = icon(app.id) }
    // A grey circle until the icon is there.
    picture?.let { Image(it, null, Modifier.size(40.dp)) }
        ?: Box(Modifier.size(40.dp).clip(CircleShape).background(Look.line))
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
                val left = Offset(size.width * .27f, size.height * .52f)
                val corner = Offset(size.width * .43f, size.height * .68f)
                val right = Offset(size.width * .73f, size.height * .34f)
                drawLine(mark, left, corner, 3.dp.toPx(), StrokeCap.Round)
                drawLine(mark, corner, right, 3.dp.toPx(), StrokeCap.Round)
            },
    )
}
