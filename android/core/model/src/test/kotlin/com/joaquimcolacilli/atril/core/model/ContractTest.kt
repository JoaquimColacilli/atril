package com.joaquimcolacilli.atril.core.model

import kotlinx.serialization.KSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContractTest {
    private val fixtures: List<File> =
        File(requireNotNull(javaClass.classLoader?.getResource("hello.json")).toURI())
            .parentFile
            .listFiles { file -> file.extension == "json" }
            .orEmpty()
            .sortedBy(File::getName)

    @Test
    fun everyContractTypeHasFixtures() {
        val names = fixtures.map(File::getName)
        assertTrue(names.contains("hello.json"))
        assertTrue(names.contains("pair-request.json"))
        assertTrue(names.contains("pair-response.json"))
        assertTrue(names.any { it.startsWith("problem-") })
        assertTrue(names.any { it.startsWith("state-") })
    }

    @Test
    fun everyFixtureRoundTripsToEquivalentJson() {
        fixtures.forEach { file ->
            val text = file.readText()
            val reencoded = roundTrip(file.name, text)
            assertEquals(file.name, AtrilJson.parseToJsonElement(text), AtrilJson.parseToJsonElement(reencoded))
        }
    }

    @Test
    fun aStateFromAnOlderHostHasNoScreen() {
        val text =
            fixtures
                .first { it.name == "state-running.json" }
                .readText()
                .replace(Regex(",\\s*\"screen\":\\s*\"[^\"]*\""), "")

        assertNull(
            AtrilJson
                .decodeFromString(StateSnapshot.serializer(), text)
                .show
                ?.current
                ?.screen,
        )
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val text = """{"type":"urn:atril:problem:internal","title":"x","status":500,"extra":true}"""
        assertEquals(500, AtrilJson.decodeFromString(Problem.serializer(), text).status)
    }

    private fun roundTrip(
        name: String,
        text: String,
    ): String =
        when {
            name == "hello.json" -> roundTrip(HelloResponse.serializer(), text)
            name.startsWith("pair-request") -> roundTrip(PairRequest.serializer(), text)
            name == "pair-response.json" -> roundTrip(PairResponse.serializer(), text)
            name.startsWith("problem-") -> roundTrip(Problem.serializer(), text)
            name.startsWith("state-") -> roundTrip(StateSnapshot.serializer(), text)
            else -> error("Fixture without a contract type: $name")
        }

    private fun <T> roundTrip(
        serializer: KSerializer<T>,
        text: String,
    ): String = AtrilJson.encodeToString(serializer, AtrilJson.decodeFromString(serializer, text))
}
