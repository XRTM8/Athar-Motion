package com.xrtm8.atharmotion.engine

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.core.net.toUri
import androidx.media3.common.MimeTypes
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.VideoMetadata
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class RecentExportItem(
    val uriString: String,
    val name: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
)

data class VideoVisualProfile(
    val averageLuma: Float,
)

object MediaInspector {

    private val waveformCache = LruCache<String, List<Float>>(8)

    internal fun computePcm16Rms(buffer: ByteBuffer): Float {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val samples = dup.remaining() / 2
        if (samples <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until samples) {
            val s = dup.getShort().toDouble() / 32768.0
            sumSq += s * s
        }
        return sqrt(sumSq / samples.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    internal fun computePcmFloatRms(buffer: ByteBuffer): Float {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val samples = dup.remaining() / 4
        if (samples <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until samples) {
            val s = dup.getFloat().toDouble().coerceIn(-1.0, 1.0)
            sumSq += s * s
        }
        return sqrt(sumSq / samples.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun inspectImageUri(context: Context, uri: Uri, defaultDurationMs: Long = 5_000L): Result<VideoMetadata> = runCatching {
        val resolver = context.contentResolver
        var displayName = "Image.png"
        var sizeBytes = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0) displayName = c.getString(nIdx) ?: displayName
                if (sIdx >= 0) sizeBytes = c.getLong(sIdx)
            }
        }
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        requireNotNull(resolver.openInputStream(uri)) { "Unable to open image URI." }.use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream, null, opts)
        }
        val rawW = opts.outWidth
        val rawH = opts.outHeight
        require(rawW > 0 && rawH > 0) { "Invalid image dimensions." }
        val rotated = runCatching {
            resolver.openInputStream(uri)?.use { exifStream ->
                val exif = android.media.ExifInterface(exifStream)
                val orient = exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL,
                )
                orient == android.media.ExifInterface.ORIENTATION_ROTATE_90 ||
                    orient == android.media.ExifInterface.ORIENTATION_ROTATE_270 ||
                    orient == android.media.ExifInterface.ORIENTATION_TRANSPOSE ||
                    orient == android.media.ExifInterface.ORIENTATION_TRANSVERSE
            } ?: false
        }.getOrDefault(false)
        val dispW = if (rotated) rawH else rawW
        val dispH = if (rotated) rawW else rawH
        val mime = resolver.getType(uri) ?: "image/png"
        VideoMetadata(
            uriString = uri.toString(),
            name = displayName,
            width = rawW,
            height = rawH,
            displayWidth = dispW,
            displayHeight = dispH,
            durationMs = defaultDurationMs.coerceIn(1_000L, 60_000L),
            frameRate = 30.0,
            mimeType = mime,
            hasAudio = false,
            isHdr = false,
            sizeBytes = sizeBytes,
            isImageSource = true,
        )
    }

    fun inspectUri(context: Context, uri: Uri): Result<VideoMetadata> = runCatching {
        val resolver = context.contentResolver
        var displayName = "video.mp4"
        var sizeBytes = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        try {
            extractor.setDataSource(context, uri, null)
            retriever.setDataSource(context, uri)
            extractMetadata(extractor, retriever, uri.toString(), displayName, sizeBytes)
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    fun inspectFile(path: String, name: String, sizeBytes: Long): Result<VideoMetadata> = runCatching {
        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        try {
            extractor.setDataSource(path)
            retriever.setDataSource(path)
            extractMetadata(extractor, retriever, path, name, sizeBytes)
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    private fun extractMetadata(
        extractor: MediaExtractor,
        retriever: MediaMetadataRetriever,
        uriString: String,
        name: String,
        sizeBytes: Long,
    ): VideoMetadata {
        val tracks = (0 until extractor.trackCount).map { extractor.getTrackFormat(it) }
        val video = requireNotNull(
            tracks.firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true },
        ) { "No supported video track was found." }

        val width = if (video.containsKey(MediaFormat.KEY_WIDTH)) {
            video.getInteger(MediaFormat.KEY_WIDTH)
        } else {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        }
        val height = if (video.containsKey(MediaFormat.KEY_HEIGHT)) {
            video.getInteger(MediaFormat.KEY_HEIGHT)
        } else {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        }
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        val rotated = rotation % 180 != 0
        val trackDurMs = if (video.containsKey(MediaFormat.KEY_DURATION)) {
            video.getLong(MediaFormat.KEY_DURATION) / 1_000L
        } else {
            0L
        }
        val durationMs = if (trackDurMs > 0L) {
            trackDurMs
        } else {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }
        require(width > 0 && height > 0 && durationMs > 0L) {
            "Invalid video dimensions or duration."
        }
        val fps = runCatching { video.getInteger(MediaFormat.KEY_FRAME_RATE).toDouble() }
            .getOrElse {
                runCatching { video.getFloat(MediaFormat.KEY_FRAME_RATE).toDouble() }.getOrDefault(0.0)
            }
            .let { if (it.isFinite() && it > 0.0) it else 30.0 }

        val transfer = if (video.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
            video.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
        } else {
            0
        }
        val isHdr = transfer == MediaFormat.COLOR_TRANSFER_ST2084 ||
            transfer == MediaFormat.COLOR_TRANSFER_HLG
        val hasAudio = tracks.any { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
        val mime = video.getString(MediaFormat.KEY_MIME) ?: "video/avc"

        return VideoMetadata(
            uriString = uriString,
            name = name,
            width = width,
            height = height,
            displayWidth = if (rotated) height else width,
            displayHeight = if (rotated) width else height,
            durationMs = durationMs,
            frameRate = fps,
            mimeType = mime,
            hasAudio = hasAudio,
            isHdr = isHdr,
            sizeBytes = sizeBytes,
        )
    }

    fun inspectDeviceCapabilities(context: Context): DeviceCapabilities {
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        val h264All = codecs.filter { it.isEncoder && MimeTypes.VIDEO_H264 in it.supportedTypes }
        val h264Hw = h264All.filter { it.isHardwareAccelerated }
        val h264Encoders = h264Hw.ifEmpty { h264All }

        // Require hardware-accelerated HEVC encoder for practical mobile video export speeds.
        val hevcEncoders = codecs.filter {
            it.isEncoder && it.isHardwareAccelerated && MimeTypes.VIDEO_H265 in it.supportedTypes
        }

        val supports1080pH264 = h264Encoders.any { supportsSize(it, MimeTypes.VIDEO_H264, 1080, 1920) }
        val supports1080pHevc = hevcEncoders.any { supportsSize(it, MimeTypes.VIDEO_H265, 1080, 1920) }
        val supports4kH264 = h264Hw.any { supportsSize(it, MimeTypes.VIDEO_H264, 2160, 3840) }
        val supports4kHevc = hevcEncoders.any { supportsSize(it, MimeTypes.VIDEO_H265, 2160, 3840) }

        val thermal = runCatching {
            context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: 0
        }.getOrDefault(0)

        val cacheFree = runCatching {
            StatFs(context.cacheDir.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)

        val externalFree = runCatching {
            val publicMovies = Environment.getExternalStorageDirectory()
            StatFs(publicMovies.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)

        return DeviceCapabilities(
            supports1080pH264 = supports1080pH264,
            supports1080pHevc = supports1080pHevc,
            supports4kH264 = supports4kH264,
            supports4kHevc = supports4kHevc,
            thermalStatus = thermal,
            freeStorageBytes = minOf(cacheFree, externalFree),
        )
    }

    private fun supportsSize(
        info: MediaCodecInfo,
        mime: String,
        width: Int,
        height: Int,
    ): Boolean = runCatching {
        val videoCaps = info.getCapabilitiesForType(mime).videoCapabilities
        videoCaps?.isSizeSupported(width, height) == true ||
            videoCaps?.isSizeSupported(height, width) == true
    }.getOrDefault(false)

    fun queryRecentExports(context: Context, limit: Int = 12): List<RecentExportItem> = runCatching {
        val results = mutableListOf<RecentExportItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
        )
        val selection = "(${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?) AND ${MediaStore.Video.Media.IS_PENDING} = 0"
        val args = arrayOf("%AtharMotion%", "%UPSCALE%")
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            args,
            sortOrder,
        )?.use { cursor ->
            while (cursor.moveToNext() && results.size < limit) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)) ?: "UPSCALE.mp4"
                val w = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH))
                val h = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT))
                val dur = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION))
                val size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE))
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                if (size > 0L) {
                    results += RecentExportItem(
                        uriString = uri.toString(),
                        name = name,
                        width = w,
                        height = h,
                        durationMs = dur,
                        sizeBytes = size,
                    )
                }
            }
        }
        results
    }.getOrDefault(emptyList())

    fun deleteRecentExport(context: Context, uriString: String): Boolean = runCatching {
        context.contentResolver.delete(uriString.toUri(), null, null) > 0
    }.getOrDefault(false)

    fun extractTrimThumbnails(
        context: Context,
        uriString: String,
        durationMs: Long,
        count: Int = 9,
        onProgress: ((List<Bitmap>) -> Unit)? = null,
    ): List<Bitmap> = runCatching {
        if (durationMs <= 0L || count <= 0) return emptyList()
        val retriever = MediaMetadataRetriever()
        val bitmaps = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uriString.toUri())
            for (i in 0 until count) {
                val fraction = if (count == 1) 0.5f else i.toFloat() / (count - 1).toFloat()
                val timeUs = (durationMs * 1_000L * fraction).toLong().coerceAtLeast(0L)
                val frame = retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    120,
                    180,
                ) ?: run {
                    val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    raw?.let { bmp ->
                        val maxEdge = maxOf(bmp.width, bmp.height).coerceAtLeast(1)
                        if (maxEdge > 180) {
                            val scale = 180f / maxEdge.toFloat()
                            val scaled = Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * scale).toInt().coerceAtLeast(2),
                                (bmp.height * scale).toInt().coerceAtLeast(2),
                                true,
                            )
                            if (scaled !== bmp) bmp.recycle()
                            scaled
                        } else {
                            bmp
                        }
                    }
                }
                if (frame != null) {
                    bitmaps += frame
                    onProgress?.invoke(bitmaps.toList())
                }
            }
        } catch (t: Throwable) {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            bitmaps.clear()
            throw t
        } finally {
            runCatching { retriever.release() }
        }
        bitmaps
    }.getOrDefault(emptyList())

    fun analyzeVideoProfile(
        context: Context,
        uriString: String,
        durationMs: Long,
    ): VideoVisualProfile? = runCatching {
        if (durationMs <= 0L) return null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uriString.toUri())
            val samplePoints = listOf(0.25f, 0.65f)
            var totalLuma = 0.0
            var totalPixels = 0L
            for (fraction in samplePoints) {
                val timeUs = (durationMs * 1_000L * fraction).toLong().coerceAtLeast(0L)
                val bmp = retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    64,
                    64,
                ) ?: continue
                try {
                    val w = bmp.width
                    val h = bmp.height
                    val pixels = IntArray(w * h)
                    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                    for (px in pixels) {
                        val r = ((px shr 16) and 0xFF) / 255.0
                        val g = ((px shr 8) and 0xFF) / 255.0
                        val b = (px and 0xFF) / 255.0
                        totalLuma += 0.2126 * r + 0.7152 * g + 0.0722 * b
                    }
                    totalPixels += pixels.size
                } finally {
                    bmp.recycle()
                }
            }
            if (totalPixels <= 0L) return null
            VideoVisualProfile(averageLuma = (totalLuma / totalPixels).toFloat().coerceIn(0f, 1f))
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    fun extractAudioWaveform(
        context: Context,
        uriString: String,
        durationMs: Long,
        barCount: Int = 42,
    ): List<Float> {
        if (durationMs <= 0L || barCount <= 0) return emptyList()
        val cacheKey = "$uriString:$barCount"
        waveformCache.get(cacheKey)?.let { return it }

        val computed = runCatching {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uriString.toUri(), null)
                val audioTrackIdx = (0 until extractor.trackCount).firstOrNull { idx ->
                    extractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                } ?: return@runCatching emptyList()
                val format = extractor.getTrackFormat(audioTrackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return@runCatching emptyList()
                extractor.selectTrack(audioTrackIdx)

                val raw = decodePcmWaveform(extractor, format, mime, durationMs, barCount)
                    ?: sampleCompressedPacketWaveform(extractor, durationMs, barCount)

                val maxEnergy = (raw.maxOrNull() ?: 0f).coerceAtLeast(0.001f)
                val minEnergy = raw.minOrNull() ?: 0f
                val span = (maxEnergy - minEnergy).coerceAtLeast(0.001f)
                List(barCount) { idx ->
                    ((raw[idx] - minEnergy) / span).coerceIn(0.08f, 1f)
                }
            } finally {
                runCatching { extractor.release() }
            }
        }.getOrDefault(emptyList())

        if (computed.isNotEmpty()) {
            waveformCache.put(cacheKey, computed)
        }
        return computed
    }

    private fun decodePcmWaveform(
        extractor: MediaExtractor,
        format: MediaFormat,
        mime: String,
        durationMs: Long,
        barCount: Int,
    ): FloatArray? = runCatching {
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            val raw = FloatArray(barCount)
            val info = MediaCodec.BufferInfo()
            var isFloatPcm = false

            for (i in 0 until barCount) {
                val timeUs = (durationMs * 1_000L * i.toFloat() / barCount.toFloat()).toLong().coerceAtLeast(0L)
                extractor.seekTo(timeUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var rmsSum = 0f
                var rmsCount = 0
                var fedPackets = 0
                var eosSent = false
                var attempts = 0
                while (rmsCount < 1 && attempts < 8) {
                    attempts++
                    if (fedPackets < 3 && !eosSent) {
                        val inIdx = codec.dequeueInputBuffer(1_500L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            if (sampleSize > 0) {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime.coerceAtLeast(0L), 0)
                                extractor.advance()
                                fedPackets++
                            } else {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                eosSent = true
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 1_500L)
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            isFloatPcm = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            rmsSum += if (isFloatPcm) computePcmFloatRms(outBuf) else computePcm16Rms(outBuf)
                            rmsCount++
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }
                }
                raw[i] = if (rmsCount > 0) rmsSum / rmsCount.toFloat() else 0f
            }
            raw
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
        }
    }.getOrNull()

    private fun sampleCompressedPacketWaveform(
        extractor: MediaExtractor,
        durationMs: Long,
        barCount: Int,
    ): FloatArray {
        val raw = FloatArray(barCount)
        for (i in 0 until barCount) {
            val timeUs = (durationMs * 1_000L * i.toFloat() / barCount.toFloat()).toLong().coerceAtLeast(0L)
            extractor.seekTo(timeUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            var sumBytes = 0L
            var count = 0
            for (p in 0 until 4) {
                val sampleSize = extractor.sampleSize
                if (sampleSize <= 0) break
                sumBytes += sampleSize
                count++
                if (!extractor.advance()) break
            }
            raw[i] = if (count > 0) sumBytes.toFloat() / count.toFloat() else 0f
        }
        return raw
    }
}
