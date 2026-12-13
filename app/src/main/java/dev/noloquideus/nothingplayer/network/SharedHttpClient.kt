package dev.noloquideus.nothingplayer.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Shared bounded client for catalogue and metadata providers. Streaming and transcription
 * providers keep their specialised clients because they need different timeouts. */
object SharedHttpClient {
    val metadata: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
