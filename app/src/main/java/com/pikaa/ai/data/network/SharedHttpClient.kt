package com.pikaa.ai.data.network

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Process-wide shared OkHttpClient core.
 *
 * All AI providers, search services, image clients, and auth endpoints derive their
 * timeout-customized clients via [newClientBuilder] (powered by [OkHttpClient.newBuilder]),
 * so every HTTP call across Pikaa AI reuses a single [ConnectionPool] and [Dispatcher]
 * thread pool instead of spawning redundant thread pools and sockets.
 */
object SharedHttpClient {

    private val sharedConnectionPool = ConnectionPool(
        maxIdleConnections = 10,
        keepAliveDuration = 5,
        timeUnit = TimeUnit.MINUTES
    )

    private val sharedDispatcher = Dispatcher().apply {
        maxRequests = 32
        maxRequestsPerHost = 10
    }

    val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .dispatcher(sharedDispatcher)
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun newClientBuilder(
        connectTimeoutSeconds: Long = 15L,
        readTimeoutSeconds: Long = 60L,
        writeTimeoutSeconds: Long = 20L,
        callTimeoutSeconds: Long? = null,
        followRedirects: Boolean = true,
        retryOnConnectionFailure: Boolean = true
    ): OkHttpClient.Builder {
        return baseClient.newBuilder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .followRedirects(followRedirects)
            .retryOnConnectionFailure(retryOnConnectionFailure)
            .apply {
                if (callTimeoutSeconds != null && callTimeoutSeconds > 0L) {
                    callTimeout(callTimeoutSeconds, TimeUnit.SECONDS)
                }
            }
    }

    /**
     * Releases idle keep-alive sockets under system memory pressure without interrupting active calls.
     */
    fun evictIdleConnections() {
        runCatching { sharedConnectionPool.evictAll() }
    }
}
