package com.joaquimcolacilli.atril.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingLinkTest {
    @Test
    fun parsesTheDocumentedLink() {
        val link =
            PairingLink.parse(
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=Notebook%20Iglesia&code=482913&port=47900&ip=192.168.0.23&ip=10.0.0.5",
            )

        assertEquals(
            PairingLink("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", "482913", 47900, listOf("192.168.0.23", "10.0.0.5")),
            link,
        )
    }

    @Test
    fun decodesAccentsAndReservedCharacters() {
        val link =
            PairingLink.parse(
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=Iglesia%20C%C3%B3rdoba%20%26%20Co&code=482913&port=47900&ip=192.168.0.23",
            )

        assertEquals("Iglesia Córdoba & Co", link?.name)
    }

    @Test
    fun rejectsIncompleteOrInvalidLinks() {
        val invalid =
            listOf(
                "https://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=47900&ip=192.168.0.23",
                "atril://pair?v=2&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=47900&ip=192.168.0.23",
                "atril://pair?v=1&id=nope&name=N&code=482913&port=47900&ip=192.168.0.23",
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&port=47900&ip=192.168.0.23",
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=48291&port=47900&ip=192.168.0.23",
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=99999&ip=192.168.0.23",
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=47900",
                "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=N&code=482913&port=47900&ip=999.1.1.1",
                "",
            )

        invalid.forEach { assertNull(it, PairingLink.parse(it)) }
    }

    @Test
    fun parsesManualAddresses() {
        assertEquals(HostAddress("192.168.0.23", 47900), HostAddress.parse("192.168.0.23"))
        assertEquals(HostAddress("192.168.0.23", 48000), HostAddress.parse(" 192.168.0.23:48000 "))
        assertNull(HostAddress.parse("192.168.0"))
        assertNull(HostAddress.parse("notebook.local"))
        assertNull(HostAddress.parse("192.168.0.23:0"))
        assertNull(HostAddress.parse("192.168.0.23:70000"))
        assertNull(HostAddress.parse("010.010.010.010"))
        assertNull(HostAddress.parse("192.168.000.23"))
        assertEquals(HostAddress("10.0.0.1", 47900), HostAddress.parse("10.0.0.1"))
    }

    @Test
    fun recognizesPrivateAddresses() {
        listOf("10.0.0.5", "172.16.4.1", "172.31.255.255", "192.168.1.1", "169.254.3.4", "127.0.0.1")
            .forEach { assertEquals(it, true, HostAddress.isPrivate(it)) }
        listOf("8.8.8.8", "172.32.0.1", "100.64.0.1")
            .forEach { assertEquals(it, false, HostAddress.isPrivate(it)) }
    }
}
