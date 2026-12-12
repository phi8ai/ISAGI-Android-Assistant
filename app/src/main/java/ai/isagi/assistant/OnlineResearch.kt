package ai.isagi.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Keyless DuckDuckGo Instant Answer adapter.
 * It is a lightweight first research provider, not a full web search API.
 * When it has no useful answer, the caller should open a browser search.
 */
object OnlineResearch {
    data class Source(val title: String, val snippet: String, val url: String)

    data class Result(val query: String, val sources: List<Source>) {
        fun promptContext(): String = buildString {
            appendLine("ONLINE RESEARCH RESULTS FOR: $query")
            appendLine("These are limited search-provider snippets, not a complete crawl of the web.")
            sources.forEachIndexed { index, source ->
                appendLine("[${index + 1}] ${source.title}")
                appendLine(source.snippet)
                appendLine("URL: ${source.url}")
            }
            appendLine("Use only the information supported by these snippets for current claims. If they are insufficient, say so clearly.")
        }

        fun sourceList(): String = sources.joinToString("\n") { "- ${it.title}: ${it.url}" }
    }

    fun extractExplicitQuery(prompt: String): String? {
        val trimmed = prompt.trim()
        val lower = trimmed.lowercase()
        val prefixes = listOf("search online for ", "search the web for ", "look up ", "search for ")
        val prefix = prefixes.firstOrNull(lower::startsWith) ?: return null
        return trimmed.drop(prefix.length).trim().takeIf { it.isNotBlank() }
    }

    fun needsFreshInformation(prompt: String): Boolean {
        val q = prompt.lowercase()
        return listOf(
            "latest", "today", "right now", "currently", "current price",
            "this week", "recent news", "breaking", "as of 2026", "this month"
        ).any(q::contains)
    }

    suspend fun search(query: String): Result = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ISAGI-Android-Assistant/0.3")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("Search provider returned HTTP $code")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val sources = mutableListOf<Source>()
            val heading = json.optString("Heading").ifBlank { query }
            val abstractText = json.optString("AbstractText")
            val abstractUrl = json.optString("AbstractURL")
            if (abstractText.isNotBlank() && abstractUrl.startsWith("http")) {
                sources.add(
                    Source(
                        title = heading,
                        snippet = abstractText.take(1200),
                        url = abstractUrl
                    )
                )
            }
            collectArray(json.optJSONArray("Results"), sources)
            collectTopics(json.optJSONArray("RelatedTopics"), sources)
            val unique = sources.distinctBy { it.url }.take(MAX_SOURCES)
            Result(query, unique)
        } finally {
            connection.disconnect()
        }
    }

    private fun collectArray(array: JSONArray?, output: MutableList<Source>) {
        if (array == null) return
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val text = item.optString("Text")
            val url = item.optString("FirstURL")
            if (text.isNotBlank() && url.startsWith("http")) {
                output.add(Source(text.take(100), text.take(700), url))
            }
        }
    }

    private fun collectTopics(array: JSONArray?, output: MutableList<Source>) {
        if (array == null) return
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val nested = item.optJSONArray("Topics")
            if (nested != null) {
                collectTopics(nested, output)
                continue
            }
            val text = item.optString("Text")
            val url = item.optString("FirstURL")
            if (text.isNotBlank() && url.startsWith("http")) {
                val title = text.substringBefore(" - ").take(100).ifBlank { "Related result" }
                output.add(Source(title, text.take(700), url))
            }
        }
    }

    private const val MAX_SOURCES = 5
}
