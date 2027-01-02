package com.example.asr

import org.json.JSONArray
import org.json.JSONObject

data class AsrWordTiming(
    val text: String,
    val startSec: Float? = null,
    val endSec: Float? = null
) {
    val durationSec: Float?
        get() = if (startSec != null && endSec != null && endSec >= startSec) endSec - startSec else null
}

data class ParsedAsrEvents(
    val partialText: String? = null,
    val committedWordsText: String? = null,
    val replacementText: String? = null,
    val committedWords: List<AsrWordTiming> = emptyList(),
    val replacedWords: List<AsrWordTiming> = emptyList(),
    val partialEventCount: Int = 0,
    val commitEventCount: Int = 0,
    val replaceEventCount: Int = 0,
    val eouEventCount: Int = 0,
    val rawSnippet: String = ""
) {
    val hasAnyEvent: Boolean
        get() = partialEventCount > 0 || commitEventCount > 0 || replaceEventCount > 0 || eouEventCount > 0
}

/**
 * Pure Kotlin parser for official Telegram TinyASR C API JSON payloads.
 * Extracts text AND optional word start/end timestamps for post-ASR silence rejection.
 */
object TinyAsrEventParser {

    fun parse(rawJson: String?): ParsedAsrEvents {
        val trimmed = rawJson?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "[]") return ParsedAsrEvents()

        val snippet = trimmed.take(280)
        return try {
            when {
                trimmed.startsWith("[") -> parseEventArray(JSONArray(trimmed), snippet)
                trimmed.startsWith("{") -> parseSingleObject(JSONObject(trimmed), snippet)
                else -> ParsedAsrEvents(rawSnippet = snippet)
            }
        } catch (_: Throwable) {
            ParsedAsrEvents(rawSnippet = snippet)
        }
    }

    private fun parseEventArray(array: JSONArray, snippet: String): ParsedAsrEvents {
        val committedParts = mutableListOf<String>()
        val committedTimings = mutableListOf<AsrWordTiming>()
        var latestReplace: String? = null
        var replacedTimings: List<AsrWordTiming> = emptyList()
        var latestPartial: String? = null
        var partialCount = 0
        var commitCount = 0
        var replaceCount = 0
        var eouCount = 0

        for (i in 0 until array.length()) {
            val ev = array.optJSONObject(i) ?: continue
            val type = ev.optString("type").lowercase()
            when (type) {
                "commit" -> {
                    commitCount++
                    val timings = extractWordTimings(ev.optJSONArray("words"))
                    val text = joinWordTimings(timings)
                        .ifBlank { ev.optString("text").trim() }
                    if (text.isNotEmpty()) {
                        committedParts.add(text)
                        if (timings.isNotEmpty()) committedTimings.addAll(timings)
                    }
                }

                "replace" -> {
                    replaceCount++
                    val timings = extractWordTimings(ev.optJSONArray("words"))
                    val text = joinWordTimings(timings)
                        .ifBlank { ev.optString("text").trim() }
                    if (text.isNotEmpty()) {
                        latestReplace = text
                        replacedTimings = timings
                    }
                }

                "partial" -> {
                    partialCount++
                    val open = joinWordTimings(extractWordTimings(ev.optJSONArray("open")))
                    val tail = joinWordTimings(extractWordTimings(ev.optJSONArray("tail")))
                    val words = joinWordTimings(extractWordTimings(ev.optJSONArray("words")))
                    val direct = ev.optString("text").trim()
                    val combined = listOf(open, tail).filter { it.isNotEmpty() }.joinToString(" ")
                        .ifBlank { words }
                        .ifBlank { direct }
                    if (combined.isNotEmpty()) latestPartial = combined
                }

                "eou" -> eouCount++

                else -> {
                    val fallback = ev.optString("text").trim()
                    if (fallback.isNotEmpty()) committedParts.add(fallback)
                }
            }
        }

        return ParsedAsrEvents(
            partialText = latestPartial,
            committedWordsText = committedParts.joinToString(" ").trim().takeIf { it.isNotEmpty() },
            replacementText = latestReplace,
            committedWords = committedTimings,
            replacedWords = replacedTimings,
            partialEventCount = partialCount,
            commitEventCount = commitCount,
            replaceEventCount = replaceCount,
            eouEventCount = eouCount,
            rawSnippet = snippet
        )
    }

    private fun parseSingleObject(obj: JSONObject, snippet: String): ParsedAsrEvents {
        val nested = obj.optJSONArray("events")
        if (nested != null) return parseEventArray(nested, snippet)
        val type = obj.optString("type").lowercase()
        if (type.isNotEmpty()) return parseEventArray(JSONArray().put(obj), snippet)
        val partial = obj.optString("partial").trim().takeIf { it.isNotEmpty() }
        val committed = obj.optString("committed").trim()
            .ifBlank { obj.optString("text").trim() }
            .takeIf { it.isNotEmpty() }
        return ParsedAsrEvents(
            partialText = partial,
            committedWordsText = committed,
            partialEventCount = if (partial != null) 1 else 0,
            commitEventCount = if (committed != null) 1 else 0,
            rawSnippet = snippet
        )
    }

    private fun extractWordTimings(words: JSONArray?): List<AsrWordTiming> {
        if (words == null || words.length() == 0) return emptyList()
        val list = mutableListOf<AsrWordTiming>()
        for (i in 0 until words.length()) {
            val item = words.opt(i)
            when (item) {
                is JSONObject -> {
                    val token = item.optString("text").ifBlank { item.optString("word") }.trim()
                    if (token.isNotEmpty()) {
                        val start = if (item.has("start") && !item.isNull("start")) item.optDouble("start").toFloat() else null
                        val end = if (item.has("end") && !item.isNull("end")) item.optDouble("end").toFloat() else null
                        list.add(AsrWordTiming(token, start, end))
                    }
                }
                is String -> {
                    val token = item.trim()
                    if (token.isNotEmpty()) list.add(AsrWordTiming(token))
                }
            }
        }
        return list
    }

    private fun joinWordTimings(timings: List<AsrWordTiming>): String {
        if (timings.isEmpty()) return ""
        val sb = StringBuilder()
        for (w in timings) {
            if (sb.isNotEmpty() && !startsWithClosingPunct(w.text)) {
                sb.append(' ')
            }
            sb.append(w.text)
        }
        return sb.toString().trim()
    }

    private fun startsWithClosingPunct(token: String): Boolean {
        val first = token.firstOrNull() ?: return false
        return first == ',' || first == '.' || first == '।' || first == '?' || first == '!' || first == ';' || first == ':'
    }
}
