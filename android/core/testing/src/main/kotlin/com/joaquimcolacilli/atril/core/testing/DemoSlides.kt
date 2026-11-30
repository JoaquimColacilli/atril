package com.joaquimcolacilli.atril.core.testing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import java.io.File

object DemoSlides {
    private const val COUNT = 8
    private const val HIDDEN_FROM = 0.55f

    val directory: File by lazy { deck("demo") }

    val fourByThree: File by lazy { deck("demo-4x3") }

    private fun deck(name: String): File =
        generateSequence(File(System.getProperty("user.dir").orEmpty()).absoluteFile) { it.parentFile }
            .map { File(it, "desktop/assets/$name") }
            .first { it.isDirectory }

    fun bitmap(
        path: String,
        wide: Boolean = true,
    ): Bitmap {
        val index = path.substringAfterLast('/').substringBefore('.').toIntOrNull() ?: 1
        val file = File(if (wide) directory else fourByThree, "%02d.png".format((index - 1).mod(COUNT) + 1))
        return requireNotNull(BitmapFactory.decodeFile(file.path)) { "Cannot decode ${file.path}" }
    }

    fun partial(
        index: Int,
        wide: Boolean = true,
    ): Bitmap {
        val partial = bitmap("/$index.png", wide).copy(Bitmap.Config.ARGB_8888, true)
        val cover = Paint().apply { color = partial.getPixel(partial.width / 2, partial.height - 2) }
        Canvas(
            partial,
        ).drawRect(0f, partial.height * HIDDEN_FROM, partial.width.toFloat(), partial.height.toFloat(), cover)
        return partial
    }
}
