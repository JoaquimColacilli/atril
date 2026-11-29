package com.joaquimcolacilli.atril.core.testing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

object DemoSlides {
    private const val COUNT = 8

    val directory: File by lazy {
        generateSequence(File(System.getProperty("user.dir").orEmpty()).absoluteFile) { it.parentFile }
            .map { File(it, "desktop/assets/demo") }
            .first { it.isDirectory }
    }

    fun bitmap(path: String): Bitmap {
        val index = path.substringAfterLast('/').substringBefore('.').toIntOrNull() ?: 1
        val file = File(directory, "%02d.png".format((index - 1).mod(COUNT) + 1))
        return requireNotNull(BitmapFactory.decodeFile(file.path)) { "Cannot decode ${file.path}" }
    }
}
