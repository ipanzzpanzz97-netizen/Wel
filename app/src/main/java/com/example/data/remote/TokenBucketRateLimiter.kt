package com.example.data.remote

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Token bucket rate limiter with safety headroom below Luno's documented 300 calls/min limit.
 */
class TokenBucketRateLimiter(
    private val maxTokens: Int = 240,
    private val refillPerSecond: Double = 4.0
) {
    private val mutex = Mutex()
    private var tokens: Double = maxTokens.toDouble()
    private var lastRefillMs: Long = System.currentTimeMillis()
    var totalRequests: Long = 0L
        private set
    var throttledRequests: Long = 0L
        private set

    suspend fun acquire() {
        var waitMs = 0L
        mutex.withLock {
            val now = System.currentTimeMillis()
            val elapsedSec = ((now - lastRefillMs).coerceAtLeast(0L)) / 1000.0
            tokens = (tokens + elapsedSec * refillPerSecond).coerceAtMost(maxTokens.toDouble())
            lastRefillMs = now
            totalRequests++
            if (tokens >= 1.0) {
                tokens -= 1.0
            } else {
                throttledRequests++
                val deficit = 1.0 - tokens
                waitMs = ((deficit / refillPerSecond) * 1000.0).toLong().coerceAtLeast(50L)
                tokens = 0.0
            }
        }
        if (waitMs > 0L) {
            delay(waitMs)
        }
    }

    suspend fun availableTokensSnapshot(): Int = mutex.withLock { tokens.toInt() }
}
