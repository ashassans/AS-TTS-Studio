package com.example.data.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class AudioFileStore(private val context: Context) {

    private val audioDir: File
        get() = File(context.filesDir, "audio").apply { if (!exists()) mkdirs() }

    private val cloneDir: File
        get() = File(context.filesDir, "clones").apply { if (!exists()) mkdirs() }

    private val shareDir: File
        get() = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    suspend fun saveChunkAudio(
        jobId: String,
        chunkIndex: Int,
        bytes: ByteArray,
        format: String
    ): Pair<String, Long> = withContext(Dispatchers.IO) {
        val ext = format.lowercase().ifBlank { "mp3" }
        val file = File(audioDir, "${jobId}_chunk_${chunkIndex}.$ext")
        FileOutputStream(file).use { it.write(bytes) }
        val durationMs = probeDurationMs(file)
        file.absolutePath to durationMs
    }

    suspend fun probeDurationMs(file: File): Long = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext 0L
        val retriever = MediaMetadataRetriever()
        return@withContext try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun combineChunksToBytes(files: List<File>, format: String): ByteArray = withContext(Dispatchers.IO) {
        val existing = files.filter { it.exists() && it.length() > 0 }
        if (existing.isEmpty()) return@withContext ByteArray(0)
        if (existing.size == 1) return@withContext existing.first().readBytes()

        return@withContext if (format.equals("wav", ignoreCase = true)) {
            concatenateWavFiles(existing)
        } else {
            // Sequential MP3 / raw stream concatenation (strips secondary ID3v2 headers if present)
            val out = ByteArrayOutputStream()
            existing.forEachIndexed { idx, file ->
                val raw = file.readBytes()
                if (idx > 0 && raw.size > 10 && raw[0] == 'I'.code.toByte() && raw[1] == 'D'.code.toByte() && raw[2] == '3'.code.toByte()) {
                    val tagSize = ((raw[6].toInt() and 0x7F) shl 21) or
                        ((raw[7].toInt() and 0x7F) shl 14) or
                        ((raw[8].toInt() and 0x7F) shl 7) or
                        (raw[9].toInt() and 0x7F)
                    val offset = (10 + tagSize).coerceAtMost(raw.size)
                    out.write(raw, offset, raw.size - offset)
                } else {
                    out.write(raw)
                }
            }
            out.toByteArray()
        }
    }

    suspend fun exportCombinedToUri(
        files: List<File>,
        format: String,
        targetUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = combineChunksToBytes(files, format)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Unable to open output stream")
        }
    }

    suspend fun createShareableAudioUri(
        title: String,
        files: List<File>,
        format: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "as_studio_audio" }
            val ext = format.lowercase().ifBlank { "mp3" }
            val exportFile = File(shareDir, "${safeName}_${System.currentTimeMillis()}.$ext")
            val bytes = combineChunksToBytes(files, ext)
            FileOutputStream(exportFile).use { it.write(bytes) }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportFile
            )
        }
    }

    suspend fun saveCustomVoiceSample(voiceId: String, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(sourceUri).orEmpty()
            val ext = when {
                mime.contains("wav") -> "wav"
                mime.contains("ogg") -> "ogg"
                mime.contains("m4a") || mime.contains("mp4") -> "m4a"
                else -> "mp3"
            }
            val dest = File(cloneDir, "clone_${voiceId}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to read selected audio file")
            dest.absolutePath
        }
    }

    suspend fun readFileAsBase64(path: String?): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return@withContext null
        runCatching { Base64.encodeToString(file.readBytes(), Base64.NO_WRAP) }.getOrNull()
    }

    suspend fun deleteFile(path: String?) = withContext(Dispatchers.IO) {
        if (!path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
    }

    suspend fun exportTextToUri(content: String, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(content)
                writer.flush()
            } ?: error("Unable to open output stream")
        }
    }

    suspend fun extractWaveformPeaks(filePath: String, barCount: Int = 56): List<Float> = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return@withContext emptyList()
        if (file.extension.equals("wav", ignoreCase = true)) {
            val wavPeaks = extractWavPeaks(file, barCount)
            if (wavPeaks.isNotEmpty()) return@withContext wavPeaks
        }
        val decoded = extractCompressedAudioPeaks(filePath, barCount)
        if (decoded.isNotEmpty()) return@withContext decoded
        return@withContext extractByteEnvelopeFallback(file, barCount)
    }

    private fun extractWavPeaks(file: File, barCount: Int): List<Float> {
        return runCatching {
            val bytes = file.readBytes()
            val offset = findWavDataOffset(bytes)
            val pcmLen = (bytes.size - offset).coerceAtLeast(0)
            if (pcmLen < 4) return emptyList()
            val sampleCount = pcmLen / 2
            val step = (sampleCount / barCount).coerceAtLeast(1)
            val peaks = FloatArray(barCount)
            var maxAmp = 1f
            for (b in 0 until barCount) {
                val startSample = b * step
                val endSample = ((b + 1) * step).coerceAtMost(sampleCount)
                var barMax = 0f
                var s = startSample
                val sampleStride = ((endSample - startSample) / 32).coerceAtLeast(1)
                while (s < endSample) {
                    val idx = offset + s * 2
                    if (idx + 1 < bytes.size) {
                        val low = bytes[idx].toInt() and 0xFF
                        val high = bytes[idx + 1].toInt()
                        val sample = abs((high shl 8) or low).toFloat()
                        if (sample > barMax) barMax = sample
                    }
                    s += sampleStride
                }
                peaks[b] = barMax
                if (barMax > maxAmp) maxAmp = barMax
            }
            peaks.map { (it / maxAmp).coerceIn(0.12f, 1.0f) }
        }.getOrDefault(emptyList())
    }

    private fun extractCompressedAudioPeaks(filePath: String, barCount: Int): List<Float> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(filePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return emptyList()
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return emptyList()
            extractor.selectTrack(audioTrackIndex)

            val rawPeaks = ArrayList<Float>(128)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var decodedFrames = 0
            while (!outputDone && decodedFrames < 600) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val readSize = extractor.readSampleData(inBuf, 0)
                            if (readSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, readSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 1) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var frameMax = 0f
                        val count = shortBuf.remaining()
                        val stride = (count / 24).coerceAtLeast(1)
                        var idx = 0
                        while (idx < count) {
                            val amp = abs(shortBuf.get(idx).toInt()).toFloat()
                            if (amp > frameMax) frameMax = amp
                            idx += stride
                        }
                        rawPeaks.add(frameMax)
                        decodedFrames++
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
            if (rawPeaks.isEmpty()) return emptyList()
            val maxPeak = rawPeaks.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            List(barCount) { barIdx ->
                val start = (barIdx * rawPeaks.size) / barCount
                val end = (((barIdx + 1) * rawPeaks.size) / barCount).coerceAtLeast(start + 1).coerceAtMost(rawPeaks.size)
                var barPeak = 0f
                for (j in start until end) {
                    if (rawPeaks[j] > barPeak) barPeak = rawPeaks[j]
                }
                (barPeak / maxPeak).coerceIn(0.14f, 1.0f)
            }
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun extractByteEnvelopeFallback(file: File, barCount: Int): List<Float> {
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < barCount) return emptyList()
            val step = (bytes.size / barCount).coerceAtLeast(1)
            val raw = FloatArray(barCount)
            var maxVal = 1f
            for (b in 0 until barCount) {
                val start = b * step
                val end = ((b + 1) * step).coerceAtMost(bytes.size)
                var sum = 0f
                val stride = ((end - start) / 32).coerceAtLeast(1)
                var count = 0
                var i = start
                while (i < end) {
                    sum += abs(bytes[i].toInt())
                    count++
                    i += stride
                }
                val avg = if (count > 0) sum / count else 0f
                raw[b] = avg
                if (avg > maxVal) maxVal = avg
            }
            raw.map { (it / maxVal).coerceIn(0.16f, 1.0f) }
        }.getOrDefault(emptyList())
    }

    suspend fun deleteJobAudioFiles(paths: List<String>) = withContext(Dispatchers.IO) {
        paths.forEach { path ->
            runCatching { File(path).delete() }
        }
    }

    suspend fun getTotalStorageBytes(): Long = withContext(Dispatchers.IO) {
        val audioBytes = audioDir.listFiles()?.sumOf { it.length() } ?: 0L
        val cloneBytes = cloneDir.listFiles()?.sumOf { it.length() } ?: 0L
        val cacheBytes = shareDir.listFiles()?.sumOf { it.length() } ?: 0L
        audioBytes + cloneBytes + cacheBytes
    }

    suspend fun clearAllAudioFiles() = withContext(Dispatchers.IO) {
        audioDir.listFiles()?.forEach { it.delete() }
        shareDir.listFiles()?.forEach { it.delete() }
    }

    private fun concatenateWavFiles(files: List<File>): ByteArray {
        val firstBytes = files.first().readBytes()
        if (firstBytes.size < 44) return firstBytes

        val pcmData = ByteArrayOutputStream()
        files.forEach { file ->
            val data = file.readBytes()
            val dataOffset = findWavDataOffset(data)
            if (dataOffset in 0 until data.size) {
                pcmData.write(data, dataOffset, data.size - dataOffset)
            }
        }
        val combinedPcm = pcmData.toByteArray()
        val header = firstBytes.copyOfRange(0, 44)
        val totalFileSizeMinus8 = 36 + combinedPcm.size
        ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(totalFileSizeMinus8)
        ByteBuffer.wrap(header, 40, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(combinedPcm.size)

        return ByteArrayOutputStream(44 + combinedPcm.size).apply {
            write(header)
            write(combinedPcm)
        }.toByteArray()
    }

    private fun findWavDataOffset(wav: ByteArray): Int {
        var i = 12
        while (i + 8 <= wav.size) {
            val chunkId = String(wav, i, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(wav, i + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (chunkId == "data") {
                return i + 8
            }
            i += 8 + chunkSize.coerceAtLeast(0)
        }
        return 44.coerceAtMost(wav.size)
    }
}
