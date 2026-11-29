package com.joaquimcolacilli.atril.core.model

import kotlinx.serialization.json.Json

val AtrilJson: Json =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = true
        encodeDefaults = false
    }
