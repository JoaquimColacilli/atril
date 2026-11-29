package com.joaquimcolacilli.atril

import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.testing.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class AppModeTest {
    private val host =
        PairedHost("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", listOf("192.168.0.23"), 47900, "atk_token", revoked = true)

    @Test
    fun startingWaitsForTheStoredHost() {
        assertEquals(AppMode.Starting, appModeOf(SessionState.Starting))
    }

    @Test
    fun withoutHostItConnects() {
        assertEquals(AppMode.Connect(unpairedFrom = null), appModeOf(SessionState.Unpaired))
    }

    @Test
    fun revokedWithoutShowConnectsWithTheNotice() {
        assertEquals(AppMode.Connect("Notebook Iglesia"), appModeOf(SessionState.Unauthorized(host, null)))
        assertEquals(
            AppMode.Connect("Notebook Iglesia"),
            appModeOf(SessionState.Unauthorized(host, Fixtures.state("state-waiting-show.json"))),
        )
    }

    @Test
    fun revokedDuringAShowStaysOnTheSlide() {
        assertEquals(AppMode.Live, appModeOf(SessionState.Unauthorized(host, Fixtures.state("state-running.json"))))
    }

    @Test
    fun everyOtherSessionIsLive() {
        assertEquals(AppMode.Live, appModeOf(SessionState.Connecting(host, 0)))
        assertEquals(AppMode.Live, appModeOf(SessionState.HostReinstalled(host)))
        assertEquals(AppMode.Live, appModeOf(SessionState.Incompatible(host, hostIsOlder = true)))
    }
}
