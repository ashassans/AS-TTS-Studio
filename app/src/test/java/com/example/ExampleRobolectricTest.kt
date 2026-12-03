package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.network.GatewayAdapter
import com.example.data.network.TtsAudioPayload
import com.example.domain.model.FieldMappingConfig
import com.example.domain.model.GatewayConfig
import com.example.domain.model.ModelType
import com.example.domain.model.TtsGenerationParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("As Studio", appName)
    }

    @Test
    fun `gateway adapter parses providers models voices and responses dynamically`() {
        val mapping = FieldMappingConfig()

        val providersJson = """
            {"providers": [{"id": "eleven", "name": "ElevenLabs"}, {"id": "openai", "name": "OpenAI"}]}
        """.trimIndent()
        val providers = GatewayAdapter.parseProviders(providersJson, mapping)
        assertEquals(2, providers.size)
        assertEquals("eleven", providers[0].id)

        val modelsJson = """
            {
              "models": [
                {
                  "id": "tts-hd-1",
                  "provider": "eleven",
                  "name": "Multilingual HD",
                  "type": "tts",
                  "supported_parameters": ["speed", "stability", "similarity"],
                  "output_formats": ["mp3", "wav"]
                },
                {
                  "id": "enhancer-llm",
                  "provider": "openai",
                  "name": "Text Enhancer",
                  "type": "text"
                }
              ]
            }
        """.trimIndent()
        val models = GatewayAdapter.parseModels(modelsJson, mapping)
        assertEquals(2, models.size)
        assertEquals(ModelType.TTS, models[0].type)
        assertEquals(3, models[0].supportedParams.size)
        assertEquals(listOf("mp3", "wav"), models[0].outputFormats)
        assertEquals(ModelType.TEXT, models[1].type)

        val voicesJson = """
            {
              "voices": [
                {"voice_id": "v1", "name": "Aria", "provider": "eleven", "language": "bn-BD", "gender": "Female"}
              ]
            }
        """.trimIndent()
        val voices = GatewayAdapter.parseVoices(voicesJson, mapping)
        assertEquals(1, voices.size)
        assertEquals("v1", voices[0].id)
        assertEquals("bn-BD", voices[0].language)
        assertEquals("Female", voices[0].gender)

        val ttsPayload = GatewayAdapter.buildTtsPayload(
            config = GatewayConfig(),
            text = "[happy] আজ আমার খুব ভালো লাগছে।",
            providerId = "eleven",
            modelInfo = models[0],
            voiceId = "v1",
            params = TtsGenerationParams(speed = 1.1f, stability = 0.6f, pitch = 2.0f, outputFormat = "wav")
        )
        assertTrue(ttsPayload.has("speed"))
        assertTrue(ttsPayload.has("stability"))
        // pitch is NOT in models[0].supportedParams so it must be omitted!
        assertTrue(!ttsPayload.has("pitch"))

        val textResp = GatewayAdapter.parseTextResponse("""{"output": "[angry] তুমি এখানে কেন এসেছ?"}""", mapping)
        assertEquals("[angry] তুমি এখানে কেন এসেছ?", textResp)

        val audioResp = GatewayAdapter.parseTtsJsonResponse("""{"audio_base64": "AQID", "format": "mp3"}""", mapping, "mp3")
        assertTrue(audioResp is TtsAudioPayload.Bytes)
        assertEquals(3, (audioResp as TtsAudioPayload.Bytes).data.size)
    }
}
