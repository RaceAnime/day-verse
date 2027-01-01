package com.raceanime.dayverse.core.net

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

actual fun createPlatformHttpClient(): HttpClient = HttpClient(CIO) {
    engine {
        requestTimeout = 25_000
    }
}
