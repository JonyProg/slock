package com.jonyprog.slock.domain.integration

/**
 * Pure matcher for YouTube "Skip Ad" / "Werbung überspringen" Accessibility nodes.
 */
sealed class YouTubeAdStatus {
    data object NONE : YouTubeAdStatus()
    data class COUNTDOWN(val secondsLeft: Int) : YouTubeAdStatus()
    data object SKIPPABLE : YouTubeAdStatus()
}

object YouTubeSkipNodeMatcher {
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    private val SKIP_RESOURCE_IDS = setOf(
        "skip_ad_button",
        "skip_ad_button_text",
        "skip_ad_button_container",
        "skip_ad_button_modern"
    )

    private val SKIP_EXACT_LABELS = setOf(
        "überspringen",
        "werbung überspringen",
        "anzeige überspringen",
        "skip",
        "skip ad",
        "skip ads"
    )

    private val COUNTDOWN_REGEX = Regex(
        pattern = "(?:werbung überspringen|anzeige überspringen|überspringen|werbung|skip(?: ad)?|ad)\\D{0,10}(\\d{1,2})\\b",
        option = RegexOption.IGNORE_CASE
    )

    fun classifyNode(
        resourceId: String?,
        text: String?,
        contentDescription: String?,
        isClickable: Boolean
    ): YouTubeAdStatus {
        val shortId = resourceId?.substringAfter(":id/")?.lowercase().orEmpty()
        val idMatches = shortId in SKIP_RESOURCE_IDS

        val candidates = listOfNotNull(text?.trim(), contentDescription?.trim())
            .filter { it.isNotEmpty() }

        // First check for countdown strings ("Überspringen in 4", "Skip in 3")
        for (label in candidates) {
            val lower = label.lowercase()
            val hasCountdownKeyword = lower.contains("überspringen") ||
                lower.contains("skip") ||
                lower.contains("werbung")
            if (hasCountdownKeyword) {
                val match = COUNTDOWN_REGEX.find(label)
                val sec = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (sec != null && sec > 0 && lower != "skip") {
                    return YouTubeAdStatus.COUNTDOWN(sec)
                }
            }
        }

        // Exact skip label match
        for (label in candidates) {
            if (label.lowercase() in SKIP_EXACT_LABELS) {
                return YouTubeAdStatus.SKIPPABLE
            }
        }

        // Resource ID match fallback (only when clickable or explicitly tagged as skip button)
        if (idMatches && (isClickable || candidates.any { it.lowercase().contains("skip") || it.lowercase().contains("überspringen") })) {
            return YouTubeAdStatus.SKIPPABLE
        }

        return YouTubeAdStatus.NONE
    }
}
