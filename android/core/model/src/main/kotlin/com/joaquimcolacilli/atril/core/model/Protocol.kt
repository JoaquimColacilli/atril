package com.joaquimcolacilli.atril.core.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val PROTOCOL_VERSION = 1
const val PROTOCOL_HEADER = "X-Atril-Protocol"

@Serializable
data class HostInfo(
    val id: String,
    val name: String,
    val version: String,
)

@Serializable
data class HelloResponse(
    val protocol: Int,
    val minProtocol: Int,
    val host: HostInfo,
    val pairing: PairingInfo,
)

@Serializable
data class PairingInfo(
    val method: String,
)

@Serializable
data class PairRequest(
    val code: String,
    val device: DeviceInfo,
)

@Serializable
data class DeviceInfo(
    val id: String,
    val name: String,
    val platform: String,
    val appVersion: String,
)

@Serializable
data class PairResponse(
    val token: String,
    val host: HostInfo,
)

@Serializable
data class Problem(
    val type: String,
    val title: String,
    val status: Int,
    val detail: String? = null,
    val instance: String? = null,
    val retryAfterSeconds: Int? = null,
)

@Serializable
data class HealthResponse(
    val status: String,
    val hostTime: String,
)

@Serializable
data class StateSnapshot(
    val protocol: Int,
    val revision: Long,
    val hostTime: String,
    val host: HostInfo,
    val powerPoint: PowerPointStatus,
    val presentation: PresentationInfo?,
    val show: ShowState?,
)

@Serializable
enum class PowerPointStatus {
    @SerialName("notRunning")
    NOT_RUNNING,

    @SerialName("connected")
    CONNECTED,

    @SerialName("busy")
    BUSY,
}

@Serializable
data class PresentationInfo(
    val id: String,
    val title: String,
    val slideCount: Int,
    val aspectRatio: Double,
    val imagesReady: Int,
)

@Serializable
data class ShowState(
    val status: ShowStatus,
    val startedAt: String,
    val position: Int?,
    val total: Int,
    val loop: Boolean,
    val current: CurrentSlide,
    val next: NextSlide?,
)

@Serializable
enum class ShowStatus {
    @SerialName("running")
    RUNNING,

    @SerialName("paused")
    PAUSED,

    @SerialName("black")
    BLACK,

    @SerialName("white")
    WHITE,

    @SerialName("ended")
    ENDED,
}

@Serializable
data class CurrentSlide(
    val index: Int,
    val image: String?,
    val notes: String,
    val hidden: Boolean,
    val clicks: ClickProgress?,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault
    val screen: String? = null,
)

@Serializable
data class NextSlide(
    val index: Int,
    val image: String?,
    val notes: String,
)

@Serializable
data class ClickProgress(
    val done: Int,
    val total: Int,
)
