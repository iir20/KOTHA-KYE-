package com.example.asr

import org.json.JSONArray
import org.json.JSONObject

data class ParsedAsrEvents(
    val partialText: String? = null,
    val committedWordsText: String? = null,
    val replacementText: String? = null,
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
 *
 * Official `include/tinyasr.h` returns a JSON array of event objects from
 * `tinyasr_session_push()` and `tinyasr_session_finish()`:
 * - `{"type":"commit","words":[{"text":"...","start":...,"end":...}]}`
 * - `{"type":"replace","words":[{"text":"..."}]}`
 * - `{"type":"partial","open":[...],"tail":[...]}`
 * - `{"type":"eou","at":3.1,"p":0.93}`
 *
 * Also supports legacy single-object payloads (`{"partial":"...","text":"..."}`)
 * for resilience across TinyASR versions.
 */
object TinyAsrEventParser {

    fun parse(rawJson: String?): ParsedAsrEvents {
        val trimmed = rawJson?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "[]") return ParsedAsrEvents()

        val snippet = trimmed.take(240)
        return try {
            if (trimmed.startsWith("[")) {
                parseEventArray(JSONArray(trimmed), snippet)
            } else if (trimmed.startsWith("{")) {
                parseSingleObject(JSONObject(trimmed), snippet)
            } else {
                ParsedAsrEvents(rawSnippet = snippet)
            }
        } catch (_: Throwable) {
            ParsedAsrEvents(rawSnippet = snippet)
        }
    }

    private fun parseEventArray(array: JSONArray, snippet: String): ParsedAsrEvents {
        val committedParts = mutableListOf<String>()
        var latestPartial: String? = null
        var latestReplace: String? = null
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
                    val text = extractWordsText(ev.optJSONArray("words"))
                        .ifBlank { ev.optString("text").trim() }
                    if (text.isNotEmpty()) committedParts.add(text)
                }

                "replace" -> {
                    replaceCount++
                    val text = extractWordsText(ev.optJSONArray("words"))
                        .ifBlank { ev.optString("text").trim() }
                    if (text.isNotEmpty()) latestReplace = text
                }

                "partial" -> {
                    partialCount++
                    val open = extractWordsText(ev.optJSONArray("open"))
                    val tail = extractWordsText(ev.optJSONArray("tail"))
                    val words = extractWordsText(ev.optJSONArray("words"))
                    val direct = ev.optString("text").trim()
                    val combined = listOf(open, tail).filter { it.isNotEmpty() }.joinToString(" ")
                        .ifBlank { words }
                        .ifBlank { direct }
                    if (combined.isNotEmpty()) latestPartial = combined
                }

                "eou" -> {
                    eouCount++
                }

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
            partialEventCount = partialCount,
            commitEventCount = commitCount,
            replaceEventCount = replaceCount,
            eouEventCount = eouCount,
            rawSnippet = snippet
        )
    }

    private fun parseSingleObject(obj: JSONObject, snippet: String): ParsedAsrEvents {
        // Handle {"events":[...]} wrapper if emitted by a newer build
        val nested = obj.optJSONArray("events")
        if (nested != null) {
            return parseEventArray(nested, snippet)
        }
        val type = obj.optString("type").lowercase()
        if (type.isNotEmpty()) {
            return parseEventArray(JSONArray().put(obj), snippet)
        }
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

    private fun extractWordsText(words: JSONArray?): String {
        if (words == null || words.length() == 0) return ""
        val sb = StringBuilder()
        for (i in 0 until words.length()) {
            val item = words.opt(i)
            val token = when (item) {
                is JSONObject -> item.optString("text").ifBlank { item.optString("word") }.trim()
                is String -> item.trim()
                else -> ""
            }
            if (token.isEmpty()) continue
            if (sb.isNotEmpty() && !startsWithClosingPunct(token)) {
                sb.append(' ')
            }
            sb.append(token)
        }
        return sb.toString().trim()
    }

    private fun startsWithClosingPunct(token: String): Boolean {
        val first = token.firstOrNull() ?: return false
        return first == ',' || first == '.' || first == '।' || first == '?' || first == '!' || first == ';' || first == ':'
    }
}
