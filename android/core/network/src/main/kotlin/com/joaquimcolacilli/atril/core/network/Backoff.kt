package com.joaquimcolacilli.atril.core.network

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class Backoff(
    private val random: Random = Random.Default,
) {
    private var attempt = 0

    fun next(): Duration {
        val base = STEPS[attempt.coerceAtMost(STEPS.lastIndex)]
        attempt++
        return base * (0.5 + random.nextDouble() * 0.5)
    }

    fun reset() {
        attempt = 0
    }

    private companion object {
        val STEPS = listOf(500.milliseconds, 1.seconds, 2.seconds, 4.seconds, 5.seconds)
    }
}
