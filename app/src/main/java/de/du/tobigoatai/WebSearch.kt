package de.du.tobigoatai

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object WebSearch {
    data class Result(
        val answer: String,
        val sourceUrl: String,
        val sourceName: String
    )

    fun searchRaw(query: String): Result {
        val q = query.trim()
        if (q.isEmpty()) {
            return Result("Bitte gib etwas ein, nach dem ich suchen soll.", "", "Suche")
        }

        val parts = mutableListOf<String>()
        var mainUrl = ""
        var mainName = "Websuche"

        val google = try {
            google(q)
        } catch (e: Exception) {
            null
        }

        if (google != null && google.answer.isNotBlank()) {
            parts.add(google.answer)
            mainUrl = google.sourceUrl
            mainName = google.sourceName
        }

        if (parts.isEmpty()) {
            val bing = try {
                bing(q)
            } catch (e: Exception) {
                null
            }

            if (bing != null && bing.answer.isNotBlank()) {
                parts.add(bing.answer)
                mainUrl = bing.sourceUrl
                mainName = bing.sourceName
            }
        }

        val wiki = try {
            wikipedia(q)
        } catch (e: Exception) {
            null
        }

        if (wiki != null && wiki.answer.isNotBlank()) {
            if (parts.isNotEmpty()) parts.add("")
            parts.add(wiki.answer)
            if (mainUrl.isBlank()) {
                mainUrl = wiki.sourceUrl
                mainName = wiki.sourceName
            }
        }

        val ddg = try {
            duckduckgoInstant(q)
        } catch (e: Exception) {
            null
        }

        if (ddg != null && ddg.answer.isNotBlank()) {
            if (parts.isNotEmpty()) parts.add("")
            parts.add(ddg.answer)
            if (mainUrl.isBlank()) {
                mainUrl = ddg.sourceUrl
                mainName = ddg.sourceName
            }
        }

        if (parts.isEmpty()) {
            val site = try {
                officialSite(q)
            } catch (e: Exception) {
                null
            }

            if (site != null && site.answer.isNotBlank()) {
                parts.add(site.answer)
                mainUrl = site.sourceUrl
                mainName = site.sourceName
            }
        }

        val answer = if (parts.isEmpty()) {
            "Dazu habe ich leider keine Informationen gefunden. Versuche es bitte mit einem anderen Begriff."
        } else {
            parts.joinToString("\n")
        }

        return Result(answer, mainUrl, mainName)
    }

    private fun google(query: String): Result {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://www.google.com/search?q=$encoded&hl=de&num=10")
        val html = readText(url)

        val snippets = Regex(
            "class=\"[^\"]*(?:VwiC3b|BNeawe)[^\"]*\"[^>]*>(.*?)</div>",
            RegexOption.DOT_MATCHES_ALL
        )
            .findAll(html)
            .map { cleanText(it.groupValues[1]) }
            .filter { it.length > 50 }
            .take(4)
            .toList()

        if (snippets.isEmpty()) {
            error("Keine Google-Ergebnisse")
        }

        return Result(
            answer = snippets.joinToString("\n\n"),
            sourceUrl = "https://www.google.com/search?q=$encoded",
            sourceName = "Google"
        )
    }

    private fun bing(query: String): Result {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://www.bing.com/search?q=$encoded&setlang=de")
        val html = readText(url)

        val snippets = Regex(
            "<li class=\"b_algo\".*?</li>",
            RegexOption.DOT_MATCHES_ALL
        )
            .findAll(html)
            .map { cleanText(it.value) }
            .map { it.replace(Regex("^\\S+\\s+"), "") }
            .filter { it.length > 60 }
            .take(4)
            .toList()

        if (snippets.isEmpty()) {
            error("Keine Bing-Ergebnisse")
        }

        return Result(
            answer = snippets.joinToString("\n\n"),
            sourceUrl = "https://www.bing.com/search?q=$encoded",
            sourceName = "Bing"
        )
    }

    private fun wikipedia(query: String): Result {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val searchUrl = URL(
            "https://de.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=3&format=json"
        )
        val search = JSONObject(readText(searchUrl))
        val hits = search.optJSONObject("query")?.optJSONArray("search")

        if (hits == null || hits.length() == 0) {
            error("Keine Wikipedia-Ergebnisse")
        }

        val title = hits.getJSONObject(0).optString("title")
        val summaryUrl = URL(
            "https://de.wikipedia.org/api/rest_v1/page/summary/" +
                URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
        )
        val text = JSONObject(readText(summaryUrl)).optString("extract")

        if (text.isBlank()) {
            error("Keine Wikipedia-Zusammenfassung")
        }

        return Result(
            answer = cleanText(text),
            sourceUrl = "https://de.wikipedia.org/wiki/" +
                URLEncoder.encode(title.replace(" ", "_"), "UTF-8"),
            sourceName = "Wikipedia"
        )
    }

    private fun duckduckgoInstant(query: String): Result {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL(
            "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
        )
        val json = JSONObject(readText(url))

        val text = json.optString("AbstractText")
            .ifBlank { json.optString("Answer") }
            .ifBlank { json.optString("Definition") }

        if (text.isBlank()) {
            error("Keine DuckDuckGo-Sofortantwort")
        }

        return Result(
            answer = cleanText(text),
            sourceUrl = json.optString("AbstractURL"),
            sourceName = "DuckDuckGo"
        )
    }

    private fun officialSite(query: String): Result {
        val word = query
            .split(" ")
            .firstOrNull()
            ?.filter { it.isLetterOrDigit() }
            ?.lowercase()
            .orEmpty()

        if (word.isBlank()) {
            error("Kein Begriff")
        }

        val url = URL("https://www.$word.com")
        val html = readText(url)

        val description = Regex(
            "<meta[^>]+name=\"description\"[^>]+content=\"([^\"]+)\"",
            RegexOption.IGNORE_CASE
        ).find(html)?.groupValues?.get(1)
            ?: Regex(
                "<meta[^>]+property=\"og:description\"[^>]+content=\"([^\"]+)\"",
                RegexOption.IGNORE_CASE
            ).find(html)?.groupValues?.get(1)

        if (description.isNullOrBlank()) {
            error("Keine Beschreibung")
        }

        return Result(
            answer = cleanText(description),
            sourceUrl = "https://www.$word.com",
            sourceName = word.replaceFirstChar { it.uppercase() }
        )
    }

    private fun readText(url: URL): String {
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        conn.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
        )
        conn.setRequestProperty("Accept-Language", "de-DE,de;q=0.9")

        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()

        if (code !in 200..299) {
            error("HTTP $code")
        }

        return text
    }

    private fun cleanText(value: String): String {
        return value
            .replace(Regex("<[^>]*>"), " ")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("www\\.\\S+"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun search(query: String): Result {
        val topic = query.trim()
            .replace(Regex("(?i)^(was|wer)\\s+(ist|sind|war|waren)\\s+(ein|eine|der|die|das)?\\s*"), "")
            .replace(Regex("[?!.]+$"), "")
            .trim()
            .ifBlank { query.trim() }
        val wikiFirst = try {
            wikipedia(topic)
        } catch (e: Exception) {
            null
        }
        if (wikiFirst != null && wikiFirst.answer.isNotBlank()) {
            return wikiFirst
        }
        val raw = searchRaw(query)
        val facts = raw.answer.take(3500)
        val summary = try {
            summarize(query, facts)
        } catch (e: Exception) {
            null
        }
        val text = if (!summary.isNullOrBlank()) summary else raw.answer.split("\n\n").first()
        return Result(text, raw.sourceUrl, raw.sourceName)
    }

    private fun summarize(question: String, facts: String): String {
        val today = java.time.LocalDate.now().toString()
        val system = "Heute ist " + today + ". Beantworte die Frage des Nutzers auf Deutsch in 2 bis 4 Saetzen. " +
            "Nutze ausschliesslich die gelieferten Suchtexte. Erfinde nichts. " +
            "Wenn die Texte die Frage nicht beantworten, sage das knapp. Keine Links, keine Quellenangaben."
        val body = JSONObject()
            .put("model", "openai")
            .put("messages", org.json.JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", "Frage: " + question + "\n\nSuchtexte:\n" + facts)))
        val conn = URL("https://text.pollinations.ai/openai").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 10000
        conn.readTimeout = 30000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) error("HTTP " + code)
        return JSONObject(text).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content").trim()
    }
}
