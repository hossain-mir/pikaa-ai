package com.pikaa.ai.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe, allocation-free date formatting backed by per-pattern [ThreadLocal]
 * [SimpleDateFormat] instances. Avoids allocating a new SimpleDateFormat on every
 * Jetpack Compose recomposition or LazyColumn row render.
 */
object FastDateFormatter {

    private val cache = ConcurrentHashMap<String, ThreadLocal<SimpleDateFormat>>()

    fun format(
        pattern: String,
        timestampMillis: Long,
        locale: Locale = Locale.getDefault()
    ): String {
        val cacheKey = "${locale.toLanguageTag()}|$pattern"
        val threadLocal = cache.getOrPut(cacheKey) {
            ThreadLocal.withInitial { SimpleDateFormat(pattern, locale) }
        }
        val formatter = threadLocal.get() ?: SimpleDateFormat(pattern, locale).also {
            threadLocal.set(it)
        }
        return formatter.format(Date(timestampMillis))
    }
}

/**
 * Shared precompiled [Regex] constants to avoid recompiling identical patterns in
 * Compose UI trees, search highlighters, and streaming ViewModels.
 */
object FastRegex {
    val WHITESPACE: Regex = Regex("\\s+")
    val MARKDOWN_SYMBOLS: Regex = Regex("[#*_`]+")
    val MULTI_NEWLINE: Regex = Regex("\\n{3,}")
    val NON_ALPHANUMERIC_SPACE: Regex = Regex("[^a-zA-Z0-9\\s]")
    val SECRET_REDACT: Regex = Regex("""(sk-|gsk_|AIza|Bearer\s+)[A-Za-z0-9_\-]{8,}""")
}
