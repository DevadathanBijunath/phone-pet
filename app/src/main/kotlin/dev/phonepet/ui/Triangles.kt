package dev.phonepet.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas

/** Draws triangles straight on the graphics chip, which is far cheaper than filling a path. */
fun interface Triangles {
    /**
     * @param points x and y of each corner
     * @param floats how many numbers of [points] are used
     * @param colors one for each corner
     * @param order which corners make triangles, three by three
     * @param corners how many numbers of [order] are used
     */
    fun draw(
        scope: DrawScope, points: FloatArray, floats: Int, colors: IntArray, order: ShortArray, corners: Int,
    )
}

/** Null before Android 10, where the graphics chip does not draw these. The pet is then drawn with paths. */
fun phoneTriangles(): Triangles? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val paint = Paint().apply { color = android.graphics.Color.WHITE }
    return Triangles { scope, points, floats, colors, order, corners ->
        scope.drawContext.canvas.nativeCanvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, floats, points, 0, null, 0, colors, 0, order, 0, corners, paint,
        )
    }
}
