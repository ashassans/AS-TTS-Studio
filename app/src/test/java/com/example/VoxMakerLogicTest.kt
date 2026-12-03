package com.example

import com.example.domain.model.ScriptTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxMakerLogicTest {

    @Test
    fun `script chunker preserves order expression tags and speakers`() {
        val script = """
            [angry] তুমি এখানে কেন এসেছ?

            [sad] আমি তোমাকে অনেকদিন ধরে খুঁজছি।

            [happy] আজ আমার খুব ভালো লাগছে।
        """.trimIndent()

        val chunks = ScriptTools.chunkScript(script, maxChunkChars = 120, multiSpeakerMode = false)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.first().text.contains("[angry]"))
        assertTrue(chunks.last().text.contains("[happy]"))
    }

    @Test
    fun `multi speaker extraction and chunking splits by speaker`() {
        val dialogue = """
            Arif: Why are you late?
            Maya: Traffic was terrible today.
        """.trimIndent()

        val speakers = ScriptTools.extractSpeakers(dialogue)
        assertEquals(listOf("Arif", "Maya"), speakers)

        val chunks = ScriptTools.chunkScript(dialogue, maxChunkChars = 450, multiSpeakerMode = true)
        assertEquals(2, chunks.size)
        assertEquals("Arif", chunks[0].speakerTag)
        assertEquals("Maya", chunks[1].speakerTag)
    }

    @Test
    fun `pronunciation dictionary and counters work accurately`() {
        val replaced = ScriptTools.applyPronunciationDictionary(
            "Welcome to VoxMaker API.",
            listOf("API" to "A P I")
        )
        assertEquals("Welcome to VoxMaker A P I.", replaced)
        assertEquals(6, ScriptTools.countWords(replaced))
    }

    @Test
    fun `duration estimate accounts for timed pauses and speed`() {
        val base = ScriptTools.estimateSpeechDurationMs("Hello world this is a test.", speed = 1.0f)
        val withPause = ScriptTools.estimateSpeechDurationMs("Hello [pause 2.0s] world this is a test.", speed = 1.0f)
        assertTrue(withPause >= base + 1900L)

        val fast = ScriptTools.estimateSpeechDurationMs("Hello world this is a test.", speed = 2.0f)
        assertTrue(fast < base)
    }

    @Test
    fun `pronunciation highlight matcher and ssml pause tags work`() {
        val text = "Call the API before API shutdown."
        val ranges = ScriptTools.findPronunciationMatches(text, listOf("API" to "A P I"))
        assertEquals(2, ranges.size)
        assertEquals("API", text.substring(ranges[0].first, ranges[0].last + 1))

        val ssml = ScriptTools.wrapWithSsmlIfRequested("Wait [pause 1.5s] now.", enabled = true)
        assertTrue(ssml.contains("<break time=\"1.5s\"/>"))
    }

    @Test
    fun `subtitle generator builds valid srt and vtt cues`() {
        val chunks = listOf(
            "[happy] First line spoken clearly." to 3000L,
            "[pause 1.0s] Second line continues." to 2500L
        )
        val srt = ScriptTools.generateSubtitles(chunks, asVtt = false)
        assertTrue(srt.contains("1\n00:00:00,000 --> 00:00:03,000\nFirst line spoken clearly."))
        assertTrue(srt.contains("2\n00:00:03,000 --> 00:00:05,500\nSecond line continues."))

        val vtt = ScriptTools.generateSubtitles(chunks, asVtt = true)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:00.000 --> 00:00:03.000"))
    }
}

