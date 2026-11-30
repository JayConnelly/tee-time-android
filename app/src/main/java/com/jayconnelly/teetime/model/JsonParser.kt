package com.jayconnelly.teetime.model

import kotlinx.serialization.json.Json

val jsonParser = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}
