package com.example.domain.share

import androidx.compose.runtime.Immutable
import java.net.URI

@Immutable
data class ParsedSharePayload(
    val title: String,
    val description: String,
    val detectedUrl: String? = null
)

/**
 * Pure Kotlin parser turning incoming Android ACTION_SEND payloads (plain text,
 * WhatsApp/Telegram forwards, URLs, subjects) into crisp RelayDo task drafts.
 */
object SharePayloadParser {
    private const val MAX_TITLE_CHARS = 78
    private const val MAX_DESCRIPTION_CHARS = 1200

    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    fun parseText(rawText: String?, rawSubject: String? = null): ParsedSharePayload {
        val cleanedSubject = rawSubject?.trim()?.takeIf { it.isNotBlank() }
        val cleanedText = rawText
            ?.replace("\r\n", "\n")
            ?.trim()
            .orEmpty()

        if (cleanedText.isBlank() && cleanedSubject == null) {
            return ParsedSharePayload(title = "", description = "", detectedUrl = null)
        }

        val urlMatch = URL_REGEX.find(cleanedText)
        val detectedUrl = urlMatch?.value?.trimEnd('.', ',', ')', ']', ';')

        // Pure URL share (e.g., Chrome / Reddit / YouTube share link)
        if (detectedUrl != null && cleanedText.replace(urlMatch.value, "").trim().isEmpty()) {
            val hostLabel = runCatching {
                URI(detectedUrl).host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
            }.getOrNull() ?: "link"
            val title = truncateCleanly(cleanedSubject ?: "Check link: $hostLabel", MAX_TITLE_CHARS)
            val desc = truncateCleanly(detectedUrl, MAX_DESCRIPTION_CHARS)
            return ParsedSharePayload(title = title, description = desc, detectedUrl = detectedUrl)
        }

        // Multi-line or WhatsApp/Telegram forwarded message
        val lines = cleanedText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()

        val candidateTitle = cleanedSubject
            ?: lines.firstOrNull()
            ?: "Relayed task"

        val normalizedTitle = truncateCleanly(
            stripLeadingForwardNoise(candidateTitle),
            MAX_TITLE_CHARS
        )

        val description = when {
            cleanedSubject != null && cleanedText.isNotBlank() ->
                truncateCleanly(cleanedText, MAX_DESCRIPTION_CHARS)
            lines.size > 1 || cleanedText.length > MAX_TITLE_CHARS ->
                truncateCleanly(cleanedText, MAX_DESCRIPTION_CHARS)
            detectedUrl != null ->
                truncateCleanly(cleanedText, MAX_DESCRIPTION_CHARS)
            else -> ""
        }

        return ParsedSharePayload(
            title = normalizedTitle,
            description = description,
            detectedUrl = detectedUrl
        )
    }

    private fun stripLeadingForwardNoise(raw: String): String {
        return raw
            .removePrefix("Forwarded message:")
            .removePrefix("Forwarded:")
            .trim()
            .ifBlank { raw.trim() }
    }

    fun truncateCleanly(text: String, maxChars: Int): String {
        val trimmed = text.trim()
        if (trimmed.length <= maxChars) return trimmed
        val slice = trimmed.substring(0, maxChars)
        val lastSpace = slice.lastIndexOf(' ')
        val cut = if (lastSpace > maxChars / 2) slice.substring(0, lastSpace) else slice
        return cut.trimEnd(',', ';', ':', '-') + "…"
    }
}
