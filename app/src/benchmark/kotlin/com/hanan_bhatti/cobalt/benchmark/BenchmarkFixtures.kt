package com.hanan_bhatti.cobalt.benchmark

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.room.withTransaction
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.local.CustomFolderEntity
import com.hanan_bhatti.cobalt.data.local.SavedItemEntity
import com.hanan_bhatti.cobalt.data.model.SavedItem
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.notes.NotePersistence
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object BenchmarkFixtures {
    const val noteId = "cobalt-benchmark-large-note"
    const val noteTitle = "Benchmark large Markdown"
    private const val epoch = 1_780_000_000_000L
    private const val size = 5 * 1024 * 1024
    private const val version = 4

    suspend fun seed(context: Context) = withContext(Dispatchers.IO) {
        check(context.packageName == "com.hanan_bhatti.cobalt.bench")
        val database = AppDatabase.getDatabase(context)
        val marker = context.getSharedPreferences("benchmark_fixture", Context.MODE_PRIVATE)
        val hasSeededNotes = marker.getInt("version", 0) > 0 &&
            database.savedItemDao().getItemById(noteId)?.byteLength == size.toLong()
        val audio = File(context.filesDir, "benchmark-audio.wav")
        val video = File(context.filesDir, "benchmark-video.mp4")
        val artwork = File(context.filesDir, "benchmark-artwork.png")
        if (marker.getInt("version", 0) == version && hasSeededNotes &&
            listOf(audio, video, artwork).all { it.length() > 0L }
        ) return@withContext

        val folders = List(20) { "Benchmark folder ${(it + 1).toString().padStart(2, '0')}" }
        writePcmWav(audio, durationSeconds = 5)
        writeH264Mp4(video, width = 320, height = 240, fps = 30, frameCount = 90)
        val bitmap = Bitmap.createBitmap(480, 320, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(0xff5e557f.toInt())
            artwork.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }

        val types = SavedItemType.entries.filter { it != SavedItemType.MEDIA }
        val captures = List(500) { index ->
            val type = types[index % types.size]
            val content = when (type) {
                SavedItemType.LINK -> "https://example.invalid/benchmark/$index"
                SavedItemType.TEXT -> "## Fixture $index\n\nA saved note with **formatted text**."
                SavedItemType.CODE -> "fun fixture() = $index"
                SavedItemType.IMAGE -> artwork.absolutePath
                SavedItemType.VIDEO -> video.absolutePath
                else -> ""
            }
            SavedItem(
                id = "cobalt-benchmark-capture-$index",
                type = type,
                title = "Benchmark capture $index",
                content = content,
                timestamp = epoch + index * 60_000L,
                folders = listOf(folders[index % folders.size]),
                linkTitle = if (type == SavedItemType.LINK) "Benchmark link $index" else null,
                linkDescription = if (type == SavedItemType.LINK) "Offline preview fixture" else null,
                thumbnailPath = when (type) {
                    SavedItemType.IMAGE, SavedItemType.VIDEO -> artwork.absolutePath
                    SavedItemType.AUDIO -> audio.absolutePath
                    else -> null
                },
            )
        }
        val media = List(100) { index ->
            SavedItem(
                id = "cobalt-benchmark-media-$index",
                type = SavedItemType.MEDIA,
                title = "Benchmark screening $index",
                content = "",
                timestamp = epoch + index * 60_000L,
                mediaType = if (index % 2 == 0) "movie" else "tv",
                inWatchlist = index % 3 == 0,
                releaseYear = (1980 + index % 45).toString(),
                genres = listOf(if (index % 3 == 0) "Drama" else "Comedy"),
            )
        }

        val persistence = NotePersistence(context)
        val (notes, otherCaptures) = captures.partition { NotePersistence.isNote(it) }
        database.withTransaction {
            folders.forEach { database.customFolderDao().insertFolder(CustomFolderEntity(it)) }
            database.savedItemDao().insertItems((otherCaptures + media).map { SavedItemEntity.fromDomainModel(it) })
        }
        if (!hasSeededNotes) seedNotes(persistence, notes, folders.first())
        check(marker.edit().putInt("version", version).commit())
    }

    private suspend fun seedNotes(persistence: NotePersistence, notes: List<SavedItem>, firstFolder: String) {
        for (note in notes) {
            note.content.byteInputStream().use { persistence.importMarkdown(note, it) }
        }
        val markdown = buildString(size) {
            var section = 0
            while (length + 512 < size) {
                append("## Section ${section++}\n\n| Item | Result |\n| --- | --- |\n| Sample | Ready |\n\n")
                append("```kotlin\nfun sample() = listOf(1, 2, 3)\n```\n\n")
                append("- [x] Prepared\n- [ ] Reviewed\n\n")
            }
            append("x".repeat(size - length))
        }
        markdown.byteInputStream().use { content ->
            persistence.importMarkdown(
                SavedItem(
                    id = noteId,
                    type = SavedItemType.TEXT,
                    title = noteTitle,
                    content = "",
                    timestamp = epoch + 501 * 60_000L,
                    folders = listOf(firstFolder),
                ),
                content,
            )
        }
    }

    private fun writePcmWav(output: File, durationSeconds: Int, sampleRate: Int = 16_000) {
        val sampleCount = durationSeconds * sampleRate
        val dataSize = sampleCount * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2) // block align
            putShort(16) // bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val sample = (sin(2.0 * PI * 440.0 * i / sampleRate) * 4_000.0).toInt().toShort()
            body.putShort(sample)
        }
        val tmp = File(output.parentFile, "${output.name}.tmp")
        tmp.outputStream().use { stream ->
            stream.write(header.array())
            stream.write(body.array())
        }
        check(tmp.renameTo(output)) { "Could not write ${output.name}" }
    }

    private fun writeH264Mp4(output: File, width: Int, height: Int, fps: Int, frameCount: Int) {
        val tmp = File(output.parentFile, "${output.name}.tmp")
        tmp.delete()
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 250_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var surface: android.view.Surface? = null
        val bufferInfo = MediaCodec.BufferInfo()
        val paint = Paint().apply { color = Color.WHITE }

        fun drain(endOfStream: Boolean) {
            if (endOfStream) codec.signalEndOfInputStream()
            val timeoutUs = if (endOfStream) 10_000L else 0L
            var emptyPolls = 0
            while (true) {
                val index = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                when {
                    index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream || ++emptyPolls > 200) break
                    }
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        check(!muxerStarted)
                        trackIndex = checkNotNull(muxer).addTrack(codec.outputFormat)
                        checkNotNull(muxer).start()
                        muxerStarted = true
                    }
                    index >= 0 -> {
                        val encoded = checkNotNull(codec.getOutputBuffer(index))
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0 && muxerStarted) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            checkNotNull(muxer).writeSampleData(trackIndex, encoded, bufferInfo)
                        }
                        codec.releaseOutputBuffer(index, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            surface = codec.createInputSurface()
            muxer = MediaMuxer(tmp.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            codec.start()
            for (frame in 0 until frameCount) {
                val canvas = surface.lockCanvas(null)
                try {
                    canvas.drawColor(0xFF1F2330.toInt())
                    val x = ((frame * 6) % (width - 48)).toFloat()
                    canvas.drawRect(x, 80f, x + 48f, 160f, paint)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drain(endOfStream = false)
                if (frame + 1 < frameCount) Thread.sleep(1_000L / fps)
            }
            drain(endOfStream = true)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { surface?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
        check(tmp.length() > 0L && tmp.renameTo(output)) { "Could not write ${output.name}" }
    }
}
