package com.joaquimcolacilli.atril.feature.live

import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.SessionState
import com.joaquimcolacilli.atril.core.model.PowerPointStatus
import com.joaquimcolacilli.atril.core.model.ShowStatus
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import com.joaquimcolacilli.atril.core.network.Endpoint
import kotlin.time.Instant

class LiveReducer {
    private var lastShow: StateSnapshot? = null
    private var busySinceMillis: Long? = null

    fun reduce(
        session: SessionState,
        nowMillis: Long,
    ): LiveUiState =
        when (session) {
            SessionState.Starting, SessionState.Unpaired -> {
                LiveUiState.Loading
            }

            is SessionState.Connecting -> {
                if (nowMillis - session.sinceMillis >= NOT_FOUND_AFTER_MILLIS) {
                    LiveUiState.NotFound(session.host.name)
                } else {
                    LiveUiState.Connecting(session.host.name)
                }
            }

            is SessionState.HostReinstalled -> {
                LiveUiState.HostReinstalled(session.host.name)
            }

            is SessionState.Incompatible -> {
                LiveUiState.Incompatible(updateHost = session.hostIsOlder)
            }

            is SessionState.Live -> {
                val connection =
                    if (nowMillis - session.lastEventMillis >=
                        UNSTABLE_AFTER_MILLIS
                    ) {
                        Connection.Unstable
                    } else {
                        Connection.Live
                    }
                val bar = TopBar(session.host.name, connection, null, session.clockOffsetMillis)
                observe(session.snapshot, nowMillis, bar, source(session.host, session.endpoint))
            }

            is SessionState.Reconnecting -> {
                val waited = nowMillis - session.sinceMillis
                val notice =
                    when {
                        waited >= STILL_TRYING_AFTER_MILLIS -> ReconnectNotice.StillTrying
                        waited >= BANNER_AFTER_MILLIS -> ReconnectNotice.Trying
                        else -> null
                    }
                val bar = TopBar(session.host.name, Connection.Reconnecting(notice), null, session.clockOffsetMillis)
                observe(session.last, nowMillis, bar, source(session.host, null))
            }

            is SessionState.Unauthorized -> {
                val last = session.last
                val bar = TopBar(session.host.name, Connection.Unpaired, null, 0)
                val content = last?.let { observe(it, nowMillis, bar, source(session.host, null)) }
                content as? LiveUiState.Slides ?: LiveUiState.Unpaired(session.host.name)
            }
        }

    private fun source(
        host: PairedHost,
        endpoint: Endpoint?,
    ): SlideSource {
        val connected = endpoint ?: Endpoint(host.addresses.firstOrNull().orEmpty(), host.port)
        return SlideSource(host.id, "http://${connected.ip}:${connected.port}", host.token)
    }

    private fun observe(
        snapshot: StateSnapshot,
        nowMillis: Long,
        bar: TopBar,
        source: SlideSource,
    ): LiveUiState {
        val busy = trackBusy(snapshot.powerPoint, nowMillis)
        val show = snapshot.show
        val previous = lastShow
        return when {
            show != null && show.status != ShowStatus.ENDED -> {
                lastShow = snapshot
                slides(snapshot, bar, source, busy, ended = null)
            }

            show != null -> {
                lastShow = snapshot
                slides(snapshot, bar, source, busy, EndReason.ShowEnded)
            }

            previous == null -> {
                waiting(snapshot, bar)
            }

            snapshot.powerPoint == PowerPointStatus.NOT_RUNNING -> {
                slides(previous, bar, source, busy = false, EndReason.PowerPointClosed)
            }

            snapshot.presentation?.id != previous.presentation?.id -> {
                lastShow = null
                waiting(snapshot, bar)
            }

            snapshot.powerPoint == PowerPointStatus.BUSY && previous.show?.status != ShowStatus.ENDED -> {
                slides(previous, bar, source, busy, ended = null)
            }

            else -> {
                slides(previous, bar, source, busy, EndReason.ShowEnded)
            }
        }
    }

    private fun trackBusy(
        status: PowerPointStatus,
        nowMillis: Long,
    ): Boolean {
        if (status != PowerPointStatus.BUSY) {
            busySinceMillis = null
            return false
        }
        val since = busySinceMillis ?: nowMillis.also { busySinceMillis = it }
        return nowMillis - since >= BUSY_AFTER_MILLIS
    }

    private fun waiting(
        snapshot: StateSnapshot,
        bar: TopBar,
    ): LiveUiState.Waiting =
        if (snapshot.powerPoint == PowerPointStatus.NOT_RUNNING) {
            LiveUiState.Waiting(bar, WaitReason.PowerPoint, null)
        } else {
            LiveUiState.Waiting(bar, WaitReason.Show, snapshot.presentation?.title)
        }

    private fun slides(
        snapshot: StateSnapshot,
        bar: TopBar,
        source: SlideSource,
        busy: Boolean,
        ended: EndReason?,
    ): LiveUiState.Slides {
        val show = requireNotNull(snapshot.show)
        val current = show.current
        val clicks = current.clicks
        val next = show.next
        val startedAt =
            if (ended ==
                null
            ) {
                runCatching { Instant.parse(show.startedAt).toEpochMilliseconds() }.getOrNull()
            } else {
                null
            }
        return LiveUiState.Slides(
            bar = bar.copy(startedAtHostMillis = startedAt),
            slide =
                SlideContent(
                    presentationId = snapshot.presentation?.id.orEmpty(),
                    aspectRatio = (snapshot.presentation?.aspectRatio ?: DEFAULT_ASPECT).toFloat(),
                    index = current.index,
                    image = current.image,
                    position = show.position,
                    total = show.total,
                    clicksRemaining = if (clicks == null) 0 else (clicks.total - clicks.done).coerceAtLeast(0),
                    notes = current.notes,
                    next = if (next == null) NextContent.Last else NextContent.Slide(next.index, next.image),
                    projection =
                        when (show.status) {
                            ShowStatus.BLACK -> Projection.Black
                            ShowStatus.WHITE -> Projection.White
                            else -> Projection.Normal
                        },
                    paused = show.status == ShowStatus.PAUSED,
                    hidden = current.hidden,
                    powerPointBusy = busy,
                    ended = ended,
                    live =
                        when {
                            ended != null -> LiveView.Unavailable
                            show.status == ShowStatus.BLACK -> LiveView.Black
                            show.status == ShowStatus.WHITE -> LiveView.White
                            else -> current.screen?.let(LiveView::Capture) ?: LiveView.Unavailable
                        },
                ),
            source = source,
        )
    }

    private companion object {
        const val NOT_FOUND_AFTER_MILLIS = 15_000L
        const val UNSTABLE_AFTER_MILLIS = 20_000L
        const val BANNER_AFTER_MILLIS = 3_000L
        const val STILL_TRYING_AFTER_MILLIS = 60_000L
        const val BUSY_AFTER_MILLIS = 3_000L
        const val DEFAULT_ASPECT = 16.0 / 9.0
    }
}
