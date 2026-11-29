package com.joaquimcolacilli.atril.core.data

class HostClock {
    private val offsets = ArrayDeque<Long>()

    @Volatile
    var offsetMillis: Long = 0
        private set

    @Synchronized
    fun record(
        hostTimeMillis: Long,
        receivedAtMillis: Long,
        firstOfConnection: Boolean,
    ) {
        if (firstOfConnection) return
        offsets.addLast(hostTimeMillis - receivedAtMillis)
        while (offsets.size > SAMPLES) offsets.removeFirst()
        val sorted = offsets.sorted()
        offsetMillis = sorted[sorted.size / 2]
    }

    private companion object {
        const val SAMPLES = 10
    }
}
