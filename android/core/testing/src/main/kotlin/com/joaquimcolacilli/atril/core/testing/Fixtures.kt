package com.joaquimcolacilli.atril.core.testing

import com.joaquimcolacilli.atril.core.model.AtrilJson
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import java.io.File

object Fixtures {
    val directory: File by lazy {
        generateSequence(File(System.getProperty("user.dir").orEmpty()).absoluteFile) { it.parentFile }
            .map { File(it, "protocol/v1/fixtures") }
            .first { it.isDirectory }
    }

    fun text(name: String): String = File(directory, name).readText()

    fun state(name: String): StateSnapshot = AtrilJson.decodeFromString(StateSnapshot.serializer(), text(name))
}
