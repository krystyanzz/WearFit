package com.wearfit.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lightweight, keyless web grounding that fetches public workout context from
 * DuckDuckGo Instant Answer and Wikipedia (PT/EN) to enrich remote Coach replies.
 * Fails softly (returns empty string) if offline or blocked.
 */
object WebWorkoutResearcher {

    private val htmlTagRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")

    suspend fun fetchWorkoutSnippets(query: String): String = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 3) return@withContext ""

        val snippets = mutableListOf<String>()

        fetchDuckDuckGoInstant(clean)?.let { snippets.add(it) }
        if (snippets.isEmpty()) {
            fetchDuckDuckGoLiteSnippets("$clean treino academia rotina workout split")?.let { snippets.add(it) }
        }

        snippets.joinToString("\n").take(1400)
    }

    private fun fetchDuckDuckGoInstant(query: String): String? {
        val encoded = URLEncoder.encode("$query workout routine treino", "UTF-8")
        val body = httpGet("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
            ?: return null
        return try {
            val json = JSONObject(body)
            val parts = mutableListOf<String>()
            val abstract = json.optString("AbstractText", "").trim()
            if (abstract.isNotEmpty()) parts.add(abstract)
            val related = json.optJSONArray("RelatedTopics")
            if (related != null) {
                for (i in 0 until minOf(4, related.length())) {
                    val text = related.optJSONObject(i)?.optString("Text", "")?.trim().orEmpty()
                    if (text.isNotEmpty()) parts.add(text)
                }
            }
            parts.joinToString(" | ").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchDuckDuckGoLiteSnippets(query: String): String? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val html = httpGet("https://lite.duckduckgo.com/lite/?q=$encoded") ?: return null
        val snippetRegex = Regex("class=['\"]result-snippet['\"][^>]*>(.*?)</td>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val matches = snippetRegex.findAll(html)
            .map { match ->
                htmlTagRegex.replace(match.groupValues[1], " ")
                    .replace("&amp;", "&")
                    .replace("&quot;", "\"")
                    .replace("&#x27;", "'")
                    .replace(whitespaceRegex, " ")
                    .trim()
            }
            .filter { it.length > 25 }
            .take(4)
            .toList()
        return matches.joinToString("\n- ", prefix = "- ").takeIf { matches.isNotEmpty() }
    }

    private fun httpGet(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 6_000
                setRequestProperty("User-Agent", "WearFit/2.0 (Android)")
            }
            if (connection.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { it.readText() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
