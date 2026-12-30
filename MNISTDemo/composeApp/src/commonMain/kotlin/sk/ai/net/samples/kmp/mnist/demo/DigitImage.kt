package sk.ai.net.samples.kmp.mnist.demo

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import sk.ainet.clean.data.image.GrayScale28To28Image
import kotlin.math.ceil
import kotlin.math.max

// From what the screen shows, a bitmap or the drawn strokes, to the 28 x 28 grey image a model reads.

typealias ARGB = Int

fun createGrayScale28To28Image(imageBitmap: ImageBitmap): GrayScale28To28Image {
    val image = GrayScale28To28Image()

    val pixelMap = imageBitmap.toPixelMap()
    val width = imageBitmap.width
    val height = imageBitmap.height

    val zoom = ceil(max(width, height) / 28f).toInt()

    for (y in 0 until height / zoom) {
        for (x in 0 until width / zoom) {
            val shift = List(zoom) { row -> List(zoom) { col -> row to col } }.flatten()

            val grayScale = shift
                .map { pixelMap[x * zoom + it.first, y * zoom + it.second] }
                .maxOfOrNull { it.toArgb().toGrayScale() } ?: 0f

            image.setPixel(x, y, grayScale)
        }
    }

    return image
}

fun createGrayScale28To28Image(
    paths: List<Path>,
    widthInPixel: Int,
    heightInPixel: Int
): GrayScale28To28Image {
    val imageBitmap = ImageBitmap(widthInPixel, heightInPixel, ImageBitmapConfig.Argb8888).apply {
        val canvas = androidx.compose.ui.graphics.Canvas(this)

        val paint = Paint().apply {
            this.color = Color.Black
            this.style = PaintingStyle.Stroke
            this.strokeWidth = 10f
        }

        paths.forEach { path ->
            canvas.drawPath(path, paint)
        }
    }

    return GrayScale28To28Image().apply {

        val pixelMap = imageBitmap.toPixelMap()
        val width = imageBitmap.width
        val height = imageBitmap.height

        val zoom = ceil(max(width, height) / 28f).toInt()

        for (y in 0 until height / zoom) {
            for (x in 0 until width / zoom) {
                val shift = List(zoom) { row -> List(zoom) { col -> row to col } }.flatten()

                val grayScale = shift
                    .map { pixelMap[x * zoom + it.first, y * zoom + it.second] }
                    .maxOfOrNull { if (it.toArgb() != 0) 1f else 0f } ?: 0f

                this.setPixel(x, y, grayScale)
            }
        }
    }
}

fun ARGB.toGrayScale(): Float {
    val r = (this shr 16) and 0xFF
    val g = (this shr 8) and 0xFF
    val b = this and 0xFF

    // Standard luminance formula for grayscale
    val gray = 0.299f * r + 0.587f * g + 0.114f * b

    // Normalize to 0..1 range
    return gray / 255f
}
