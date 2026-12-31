package dev.phonepet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.phonepet.R

/** The diary page as the picture that can be shared, so what you see is what you send. */
@Composable
fun WeekPage(picture: ImageBitmap?, description: String, onShare: () -> Unit, onBack: () -> Unit) = Page(
    buttons = {
        BigButton(stringResource(R.string.week_share), onShare, enabled = picture != null)
        Spacer(Modifier.height(4.dp))
        QuietButton(stringResource(R.string.back), onBack)
    },
) {
    Title(stringResource(R.string.week_title))
    Spacer(Modifier.height(16.dp))
    val frame = Modifier.fillMaxWidth().aspectRatio(4 / 5f).clip(RoundedCornerShape(24.dp))
    if (picture != null) {
        Image(picture, description, frame.border(1.dp, Look.line, RoundedCornerShape(24.dp)))
    } else {
        Box(frame.background(Look.ground))
    }
    Spacer(Modifier.height(16.dp))
    Say(stringResource(R.string.week_note), Look.small, color = Look.inkSoft)
}
