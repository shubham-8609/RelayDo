package com.example.data.logging

import android.util.Log
import com.example.BuildConfig
import java.util.ArrayDeque

/**
 * Lightweight, privacy-safe diagnostics logger with a bounded in-memory ring buffer.
 * Emits full Logcat output only in debug builds so release APKs never leak PII.
 */
object RelayDiagnostics {
    private const val MAX_ENTRIES = 25
    private val recentErrors = ArrayDeque<String>(MAX_ENTRIES)

    @Synchronized
    fun recordError(tag: String, message: String, throwable: Throwable? = null) {
        val summary = buildString {
            append(System.currentTimeMillis())
            append(" [")
            append(tag)
            append("] ")
            append(message)
            if (throwable != null) {
                append(" (")
                append(throwable.javaClass.simpleName)
                append(")")
            }
        }
        if (recentErrors.size >= MAX_ENTRIES) {
            recentErrors.removeFirst()
        }
        recentErrors.addLast(summary)

        if (BuildConfig.DEBUG) {
            if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
        }
    }

    @Synchronized
    fun snapshot(): List<String> = recentErrors.toList()
}
