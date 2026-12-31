package dev.phonepet.week

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import dev.phonepet.R
import dev.phonepet.bunny.Mood
import dev.phonepet.pets.Outfit
import dev.phonepet.ui.PetStamp
import dev.phonepet.ui.stillPet
import java.io.File

/** One day on the picture. [mood] is null when there is no note for that day. */
class WeekDay(val name: String, val time: String, val mood: Mood?)

/** The week as one page of a paper diary. It never says which apps were used. */
fun weekPicture(
    outfit: Outfit,
    title: String,
    subtitle: String,
    days: List<WeekDay>,
    summary: String,
    footer: String,
): Bitmap {
    val picture = createBitmap(WIDTH, HEIGHT)
    val canvas = Canvas(picture)
    canvas.drawColor(PAPER)
    fun text(size: Float, bold: Boolean, color: Int = INK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(title, WIDTH / 2f, 128f, fit(text(68f, true), title, WIDTH - 120f))
    canvas.drawText(subtitle, WIDTH / 2f, 188f, text(36f, false, SOFT))

    val stamp = PetStamp(outfit)
    val emptyFloor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FLOOR }
    days.forEachIndexed { i, day ->
        val x = MARGIN + CELL * (i % 3 + .5f)
        val y = TOP + ROW * (i / 3)
        if (day.mood != null) {
            stamp.draw(canvas, stillPet(outfit, day.mood), x - 6, y + 236, .62f, Color(FLOOR))
        } else {
            canvas.drawOval(x - 90, y + 230, x + 90, y + 244, emptyFloor)
        }
        canvas.drawText(day.name, x, y + 292, text(36f, true))
        canvas.drawText(day.time, x, y + 332, text(30f, false, SOFT))
    }
    // Seven days leave room for two more, and the summary goes there: a big number and a few words.
    val left = MARGIN + CELL * 2
    val lines = summary.split("\n")
    canvas.drawText(lines[0], left, TOP + ROW * 2 + 190, text(120f, true))
    if (lines.size > 1) canvas.drawText(lines[1], left, TOP + ROW * 2 + 246, text(38f, false))
    canvas.drawText(footer, WIDTH / 2f, HEIGHT - 44f, text(28f, false, SOFT))
    return picture
}

/** Makes the letters smaller when the text is wider than [width]. */
private fun fit(paint: Paint, text: String, width: Float) = paint.apply {
    val wide = measureText(text)
    if (wide > width) textSize *= width / wide
}

/** Opens Android's share sheet. The person picks where it goes, and nothing is sent before that. Slow. */
fun shareIntent(context: Context, picture: Bitmap): Intent {
    val file = File(File(context.cacheDir, "shared").apply { mkdirs() }, "week.png")
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, context.getString(R.string.week_share))
}

// Everything is in pixels. The days are in cells, three in a row.
private const val WIDTH = 1080
private const val HEIGHT = 1350
private const val MARGIN = 45f
private const val CELL = 330f
private const val TOP = 215f
private const val ROW = 350f
private const val PAPER = 0xFFF3EFE6.toInt()
private const val INK = 0xFF22305F.toInt()
private const val SOFT = 0xFF5B6485.toInt()
private const val FLOOR = 0xFFDAD8D6.toInt()
