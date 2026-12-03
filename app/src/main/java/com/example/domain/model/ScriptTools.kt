package com.example.domain.model

object DefaultStudioContent {
    val EMOTION_TAGS = listOf(
        "[angry]", "[sad]", "[happy]", "[excited]", "[fearful]",
        "[curious]", "[sarcastic]", "[calm]", "[surprised]",
        "[serious]", "[disappointed]", "[confident]", "[nervous]"
    )
    val VOCALIZATION_TAGS = listOf(
        "[laughing]", "[crying]", "[sighing]", "[clearing throat]", "[gasping]"
    )
    val DELIVERY_TAGS = listOf(
        "[whispering]", "[shouting]", "[pause]", "[slowly]", "[softly]"
    )
    val PAUSE_TAGS = listOf(
        "[pause 0.5s]", "[pause 1.0s]", "[pause 1.5s]", "[pause 2.0s]", "[pause 3.0s]"
    )
    val EXPRESSION_TAGS = EMOTION_TAGS + VOCALIZATION_TAGS + DELIVERY_TAGS + PAUSE_TAGS

    const val DEFAULT_ENHANCER_INSTRUCTION =
        "Add appropriate emotional expressions throughout the script. Use angry expressions where the character is angry, sad expressions where sadness is appropriate, and happy expressions for joyful dialogue. Add natural pauses where necessary. Preserve the original meaning and dialogue."

    const val DEFAULT_SYSTEM_PROMPT =
        "You are an expert voice-direction script enhancer for AI Text-to-Speech. Your ONLY job is to annotate the user's script with expressive voice tags (such as [angry], [sad], [happy], [excited], [whispering], [calm], [serious], [pause]) and clean line breaks. CRITICAL RULES: Do NOT rewrite, paraphrase, shorten, translate, censor, or remove any original dialogue unless explicitly instructed. Preserve the exact wording and language of every line. Return ONLY the enhanced script without markdown fences or commentary."

    val DEFAULT_TEMPLATES = listOf(
        Triple(
            "Dramatic Dialogue (Bengali)",
            "Dialogue",
            "আরিফ: তুমি এখানে কেন এসেছ?\nমায়া: আমি তোমাকে অনেকদিন ধরে খুঁজছি।\nআরিফ: আজ অনেক দেরি হয়ে গেছে, তবুও বলো কী বলতে চাও।"
        ),
        Triple(
            "Podcast Intro",
            "Narration",
            "Welcome back to the studio.\n\nToday, we are diving into a story that changed everything we thought we knew about sound and storytelling."
        ),
        Triple(
            "Documentary Voiceover",
            "Narration",
            "Beneath the quiet surface of the city, thousands of voices intersect every second.\n\nListen closely, and every street has a rhythm of its own."
        ),
        Triple(
            "Expressive Monologue",
            "Character",
            "I told myself I wouldn't look back.\nYet here I am, standing at the same crossroads, wondering what might have happened if I had spoken up sooner."
        )
    )
}

object ScriptTools {

    fun countCharacters(text: String): Int = text.length

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
    }

    fun autoFormatParagraphs(text: String): String {
        return text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .map { line -> line.trim().replace(Regex("[ \\t]{2,}"), " ") }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun separateParagraphs(text: String): String {
        val normalized = autoFormatParagraphs(text)
        if (normalized.isEmpty()) return ""
        return normalized
            .split(Regex("\n+"))
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
    }

    fun findAndReplace(
        source: String,
        find: String,
        replace: String,
        ignoreCase: Boolean = false
    ): String {
        if (find.isEmpty()) return source
        return source.replace(find, replace, ignoreCase = ignoreCase)
    }

    fun applyPronunciationDictionary(
        text: String,
        rules: List<Pair<String, String>>
    ): String {
        var result = text
        rules.forEach { (word, replacement) ->
            if (word.isNotBlank()) {
                val pattern = Regex("(?<!\\w)${Regex.escape(word)}(?!\\w)", RegexOption.IGNORE_CASE)
                result = pattern.replace(result, replacement)
            }
        }
        return result
    }

    private val speakerPrefixRegex = Regex("^\\s*(?:\\[([A-Za-z0-9_\\- ]{1,30})\\]|([A-Za-z0-9_\\- \\p{L}]{1,30}))\\s*:\\s*(.+)$")

    fun extractSpeakers(script: String): List<String> {
        val speakers = linkedSetOf<String>()
        script.lines().forEach { line ->
            val match = speakerPrefixRegex.matchEntire(line.trim())
            if (match != null) {
                val name = (match.groupValues[1].ifBlank { match.groupValues[2] }).trim()
                if (name.isNotBlank() && !name.startsWith("http", ignoreCase = true)) {
                    speakers.add(name)
                }
            }
        }
        return speakers.toList()
    }

    fun chunkScript(
        script: String,
        maxChunkChars: Int = 450,
        multiSpeakerMode: Boolean = false
    ): List<ScriptChunk> {
        val clean = script.trim()
        if (clean.isEmpty()) return emptyList()
        val limit = maxChunkChars.coerceIn(120, 4000)

        val paragraphs = clean.split(Regex("\n{2,}|(?=\n)")).map { it.trim() }.filter { it.isNotBlank() }
        val chunks = mutableListOf<ScriptChunk>()
        val currentBuilder = StringBuilder()
        var currentSpeaker: String? = null

        fun flushCurrent() {
            val content = currentBuilder.toString().trim()
            if (content.isNotBlank()) {
                chunks.add(
                    ScriptChunk(
                        index = chunks.size,
                        text = content,
                        speakerTag = currentSpeaker
                    )
                )
            }
            currentBuilder.clear()
        }

        for (para in paragraphs) {
            val speakerMatch = if (multiSpeakerMode) speakerPrefixRegex.matchEntire(para) else null
            val lineSpeaker = speakerMatch?.let {
                (it.groupValues[1].ifBlank { it.groupValues[2] }).trim()
            }
            val effectiveText = if (multiSpeakerMode && speakerMatch != null) {
                speakerMatch.groupValues[3].trim()
            } else {
                para
            }

            if (multiSpeakerMode && lineSpeaker != null && lineSpeaker != currentSpeaker && currentBuilder.isNotEmpty()) {
                flushCurrent()
            }
            if (multiSpeakerMode && lineSpeaker != null) {
                currentSpeaker = lineSpeaker
            }

            if (effectiveText.length <= limit) {
                if (currentBuilder.isNotEmpty() && currentBuilder.length + 1 + effectiveText.length > limit) {
                    flushCurrent()
                    if (multiSpeakerMode && lineSpeaker != null) {
                        currentSpeaker = lineSpeaker
                    }
                }
                if (currentBuilder.isNotEmpty()) currentBuilder.append("\n\n")
                currentBuilder.append(effectiveText)
            } else {
                // Split long paragraph by sentence boundaries while preserving expression tags
                val sentences = splitIntoSentences(effectiveText)
                for (sentence in sentences) {
                    if (sentence.length > limit) {
                        if (currentBuilder.isNotEmpty()) {
                            flushCurrent()
                            if (multiSpeakerMode && lineSpeaker != null) currentSpeaker = lineSpeaker
                        }
                        var start = 0
                        while (start < sentence.length) {
                            val end = findWordBoundaryEnd(sentence, start, limit)
                            val slice = sentence.substring(start, end).trim()
                            if (slice.isNotBlank()) {
                                chunks.add(ScriptChunk(chunks.size, slice, currentSpeaker))
                            }
                            start = end
                        }
                    } else {
                        if (currentBuilder.isNotEmpty() && currentBuilder.length + 1 + sentence.length > limit) {
                            flushCurrent()
                            if (multiSpeakerMode && lineSpeaker != null) currentSpeaker = lineSpeaker
                        }
                        if (currentBuilder.isNotEmpty()) currentBuilder.append(" ")
                        currentBuilder.append(sentence)
                    }
                }
            }
        }
        flushCurrent()
        return chunks
    }

    private fun splitIntoSentences(text: String): List<String> {
        val parts = text.split(Regex("(?<=[.!?।\\n])\\s+"))
        return parts.map { it.trim() }.filter { it.isNotBlank() }
    }

    private fun findWordBoundaryEnd(text: String, start: Int, limit: Int): Int {
        val rawEnd = (start + limit).coerceAtMost(text.length)
        if (rawEnd == text.length) return rawEnd
        val lastSpace = text.lastIndexOf(' ', rawEnd - 1)
        return if (lastSpace > start + limit / 2) lastSpace + 1 else rawEnd
    }

    private val timedPauseRegex = Regex("\\[pause\\s+(\\d+(?:\\.\\d+)?)(ms|s)\\]", RegexOption.IGNORE_CASE)
    private val anyBracketTagRegex = Regex("\\[[^\\]]+\\]")

    fun estimateSpeechDurationMs(text: String, speed: Float = 1.0f): Long {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0L
        var extraPauseMs = 0L
        timedPauseRegex.findAll(trimmed).forEach { m ->
            val value = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val unit = m.groupValues[2].lowercase()
            extraPauseMs += if (unit == "ms") value.toLong() else (value * 1000.0).toLong()
        }
        val genericPauses = Regex("\\[pause\\]", RegexOption.IGNORE_CASE).findAll(trimmed).count()
        extraPauseMs += genericPauses * 500L

        val speakable = anyBracketTagRegex.replace(trimmed, " ").replace(Regex("\\s+"), " ").trim()
        if (speakable.isEmpty()) return extraPauseMs
        val words = speakable.split(' ').count { it.isNotBlank() }
        // ~145 words/min average TTS pacing (~413ms/word) or ~75ms/char for dense scripts
        val wordMs = (words * 415.0)
        val charMs = (speakable.length * 68.0)
        val rawSpeechMs = maxOf(wordMs, charMs) / speed.coerceIn(0.5f, 2.0f)
        return rawSpeechMs.toLong().coerceAtLeast(500L) + extraPauseMs
    }

    fun findPronunciationMatches(
        text: String,
        rules: List<Pair<String, String>>
    ): List<IntRange> {
        if (text.isEmpty() || rules.isEmpty()) return emptyList()
        val ranges = mutableListOf<IntRange>()
        rules.forEach { (word, _) ->
            if (word.isNotBlank()) {
                val pattern = Regex("(?<!\\w)${Regex.escape(word)}(?!\\w)", RegexOption.IGNORE_CASE)
                pattern.findAll(text).forEach { match ->
                    ranges.add(match.range)
                }
            }
        }
        return ranges.sortedBy { it.first }
    }

    fun wrapWithSsmlIfRequested(text: String, enabled: Boolean): String {
        if (!enabled) return text
        val trimmed = text.trim()
        if (trimmed.startsWith("<speak", ignoreCase = true)) return trimmed
        var escaped = trimmed
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        escaped = timedPauseRegex.replace(escaped) { m ->
            val valStr = m.groupValues[1]
            val unit = m.groupValues[2].lowercase()
            "<break time=\"$valStr$unit\"/>"
        }
        escaped = escaped.replace("[pause]", "<break time=\"500ms\"/>")
        return "<speak>$escaped</speak>"
    }

    fun stripExpressionTagsForSubtitle(text: String): String {
        return anyBracketTagRegex.replace(text, " ")
            .replace(Regex("[ \\t]{2,}"), " ")
            .trim()
    }

    fun generateSubtitles(
        chunks: List<Pair<String, Long>>,
        asVtt: Boolean = false
    ): String {
        val sb = StringBuilder()
        if (asVtt) {
            sb.append("WEBVTT\n\n")
        }
        var cursorMs = 0L
        var cueIndex = 1
        chunks.forEach { (rawText, rawDurationMs) ->
            val cleanText = stripExpressionTagsForSubtitle(rawText)
            if (cleanText.isBlank()) {
                cursorMs += rawDurationMs.coerceAtLeast(0L)
                return@forEach
            }
            val totalChunkMs = if (rawDurationMs > 0L) rawDurationMs else estimateSpeechDurationMs(rawText)
            val lines = splitSubtitleCues(cleanText, maxCharsPerCue = 76)
            val totalChars = lines.sumOf { it.length }.coerceAtLeast(1)
            var localOffset = 0L
            lines.forEachIndexed { idx, cueText ->
                val cueDur = if (idx == lines.lastIndex) {
                    (totalChunkMs - localOffset).coerceAtLeast(400L)
                } else {
                    ((totalChunkMs * cueText.length.toDouble()) / totalChars).toLong().coerceAtLeast(450L)
                }
                val startMs = cursorMs + localOffset
                val endMs = (startMs + cueDur).coerceAtLeast(startMs + 300L)
                if (!asVtt) {
                    sb.append(cueIndex++).append('\n')
                }
                sb.append(formatSubtitleTime(startMs, asVtt))
                    .append(" --> ")
                    .append(formatSubtitleTime(endMs, asVtt))
                    .append('\n')
                    .append(cueText)
                    .append("\n\n")
                localOffset += cueDur
            }
            cursorMs += totalChunkMs
        }
        return sb.toString().trimEnd() + "\n"
    }

    private fun splitSubtitleCues(text: String, maxCharsPerCue: Int): List<String> {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.length <= maxCharsPerCue) return listOf(normalized)
        val words = normalized.split(' ')
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (w in words) {
            if (current.isNotEmpty() && current.length + 1 + w.length > maxCharsPerCue) {
                result.add(current.toString())
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(w)
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun formatSubtitleTime(ms: Long, asVtt: Boolean): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        val sep = if (asVtt) '.' else ','
        return String.format(java.util.Locale.US, "%02d:%02d:%02d%c%03d", hours, mins, secs, sep, millis)
    }

    fun computeLineDiff(original: String, enhanced: String): List<DiffLine> {
        val origLines = original.lines()
        val enhLines = enhanced.lines()
        val maxLen = maxOf(origLines.size, enhLines.size)
        val result = mutableListOf<DiffLine>()
        for (i in 0 until maxLen) {
            val o = origLines.getOrNull(i) ?: ""
            val e = enhLines.getOrNull(i) ?: ""
            val changed = o.trim() != e.trim()
            result.add(DiffLine(lineNumber = i + 1, original = o, enhanced = e, isChanged = changed))
        }
        return result
    }
}

data class DiffLine(
    val lineNumber: Int,
    val original: String,
    val enhanced: String,
    val isChanged: Boolean
)
