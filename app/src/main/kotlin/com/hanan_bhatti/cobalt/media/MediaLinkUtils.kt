package com.hanan_bhatti.cobalt.media

import android.net.Uri
import java.util.Locale

fun extractYouTubeVideoId(url: String): String? {
    val value = url.trim()
    val valid = Regex("[a-zA-Z0-9_-]{11}")
    if (valid.matches(value)) return value
    val uri = Uri.parse(value)
    if (uri.scheme !in listOf("https", "http")) return null
    val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
    val parts = uri.pathSegments
    val candidate = when {
        host == "youtu.be" -> parts.firstOrNull()
        host in listOf("youtube.com", "m.youtube.com", "youtube-nocookie.com") ->
            if (parts.firstOrNull() in listOf("embed", "shorts", "live", "v")) parts.getOrNull(1) else uri.getQueryParameter("v")
        else -> null
    }
    return candidate?.takeIf { valid.matches(it) }
}

fun getStreamingWatchUrl(providerName: String, title: String): String {
    val clean = providerName.lowercase().trim()
    val encoded = Uri.encode(title.trim())
    return when {
        clean.contains("netflix") -> "https://www.netflix.com/search?q=$encoded"
        clean.contains("prime") || clean.contains("amazon") -> "https://www.amazon.com/s?k=$encoded&i=instant-video"
        clean.contains("disney") -> "https://www.disneyplus.com/search?q=$encoded"
        clean.contains("crunchyroll") -> "https://www.crunchyroll.com/search?q=$encoded"
        clean.contains("hulu") -> "https://www.hulu.com/search?q=$encoded"
        clean.contains("apple") || clean.contains("itunes") -> "https://tv.apple.com/search?term=$encoded"
        clean.contains("hbo") || clean.contains("max") -> "https://play.max.com/search?q=$encoded"
        clean.contains("paramount") -> "https://www.paramountplus.com/search/?q=$encoded"
        clean.contains("peacock") -> "https://www.peacocktv.com/search?q=$encoded"
        clean.contains("youtube") -> "https://www.youtube.com/results?search_query=$encoded"
        clean.contains("tubi") -> "https://tubitv.com/search/$encoded"
        clean.contains("pluto") -> "https://pluto.tv/search/details?q=$encoded"
        clean.contains("vudu") || clean.contains("fandango") -> "https://www.vudu.com/content/movies/search?searchString=$encoded"
        else -> "https://www.justwatch.com/us/search?q=$encoded"
    }
}
