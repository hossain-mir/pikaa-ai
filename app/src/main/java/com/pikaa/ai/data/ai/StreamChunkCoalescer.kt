package com.pikaa.ai.data.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Coalesces high-frequency streaming token chunks to reduce UI state copy churn and
 * Jetpack Compose recompositions during fast LLM streaming.
 *
 * Behavior guarantees:
 * - Zero added time-to-first-token (TTFT): the first non-empty chunk is emitted immediately.
 * - Subsequent chunks within [minEmitIntervalMs] (default ~40ms / 25 Hz) are appended to a
 *   reusable [StringBuilder] and emitted together once the window elapses or [maxBufferedChars]
 *   is reached.
 * - Guaranteed final flush on upstream completion so no characters are ever dropped.
 */
fun Flow<String>.coalesceChunks(
    minEmitIntervalMs: Long = 40L,
    maxBufferedChars: Int = 256,
    nanoClock: () -> Long = System::nanoTime
): Flow<String> = flow {
    val intervalNanos = (minEmitIntervalMs.coerceAtLeast(1L)) * 1_000_000L
    val pending = StringBuilder()
    var emittedFirst = false
    var lastEmitNanos = 0L

    collect { chunk ->
        if (chunk.isEmpty()) return@collect
        val now = nanoClock()
        if (!emittedFirst) {
            emittedFirst = true
            lastEmitNanos = now
            emit(chunk)
        } else {
            pending.append(chunk)
            val elapsed = now - lastEmitNanos
            if (elapsed >= intervalNanos || pending.length >= maxBufferedChars) {
                emit(pending.toString())
                pending.setLength(0)
                lastEmitNanos = now
            }
        }
    }

    if (pending.isNotEmpty()) {
        emit(pending.toString())
        pending.setLength(0)
    }
}
