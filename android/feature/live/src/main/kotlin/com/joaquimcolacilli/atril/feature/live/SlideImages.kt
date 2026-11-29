package com.joaquimcolacilli.atril.feature.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest

@Immutable
class SlideImages(
    val image: @Composable (
        source: SlideSource,
        path: String,
        modifier: Modifier,
        onFailure: () -> Unit,
        onSuccess: () -> Unit,
    ) -> Unit,
    val prefetch: @Composable (source: SlideSource, path: String) -> Unit,
)

val CoilSlideImages =
    SlideImages(
        image = { source, path, modifier, onFailure, onSuccess ->
            val context = LocalPlatformContext.current
            val request = remember(source, path) { slideRequest(context, source, path) }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = modifier,
                contentScale = ContentScale.Fit,
                onError = { onFailure() },
                onSuccess = { onSuccess() },
            )
        },
        prefetch = { source, path ->
            val context = LocalPlatformContext.current
            LaunchedEffect(source, path) {
                SingletonImageLoader.get(context).enqueue(slideRequest(context, source, path))
            }
        },
    )

val LocalSlideImages = staticCompositionLocalOf { CoilSlideImages }

fun slideRequest(
    context: PlatformContext,
    source: SlideSource,
    path: String,
): ImageRequest {
    val key = source.hostId + path
    return ImageRequest
        .Builder(context)
        .data(source.baseUrl + path)
        .memoryCacheKey(key)
        .diskCacheKey(key)
        .httpHeaders(NetworkHeaders.Builder().set("Authorization", "Bearer ${source.token}").build())
        .build()
}
