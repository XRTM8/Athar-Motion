package com.xrtm8.atharmotion.ui.components

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.xrtm8.atharmotion.engine.AudioEnhancerProcessor
import com.xrtm8.atharmotion.engine.LiveShaderParams
import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.engine.VideoEffectsFactory
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.FramingMode
import com.xrtm8.atharmotion.model.PlatformPreset
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.StudioStrings
import com.xrtm8.atharmotion.ui.components.preview.EmptyPreviewHeroCard
import com.xrtm8.atharmotion.ui.components.preview.PreviewGestureLayer
import com.xrtm8.atharmotion.ui.components.preview.PreviewOverlayPill
import com.xrtm8.atharmotion.ui.components.preview.PreviewScrubberBar
import com.xrtm8.atharmotion.ui.components.preview.SplitCompareOverlay
import com.xrtm8.atharmotion.ui.components.preview.TextCanvasOverlay
import com.xrtm8.atharmotion.ui.components.preview.SafeZonesOverlay
import com.xrtm8.atharmotion.ui.theme.LocalAmoledWhite
import com.xrtm8.atharmotion.ui.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoPreviewStage(
    previewUri: String?,
    metadata: VideoMetadata?,
    options: ExportOptions,
    shaderParamsRef: AtomicReference<LiveShaderParams>,
    splitCompareEnabled: Boolean,
    splitPosition: Float,
    isHoldComparingOriginal: Boolean,
    showSafeZones: Boolean,
    previewZoom: Float,
    showResultPreview: Boolean,
    isLocked: Boolean,
    seekRequest: Pair<Long, Long>?,
    recentExport: RecentExportItem?,
    strings: StudioStrings,
    onPickVideo: () -> Unit,
    onSelectQuickFormat: (PostFormat) -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onHoldCompareOriginal: (Boolean) -> Unit,
    onCropOffsetChange: (Float, Float) -> Unit,
    onZoomChange: (Float) -> Unit,
    onOpenRecent: (RecentExportItem) -> Unit,
    onShareRecent: (RecentExportItem) -> Unit,
    onCaptureActionReady: ((() -> Unit)?) -> Unit,
    onSaveSnapshot: (Bitmap) -> Unit,
    onSnapshotFailed: () -> Unit,
    selectedTextLayerId: String? = null,
    onSelectTextLayer: (String?) -> Unit = {},
    onMoveTextLayer: (String, Float, Float) -> Unit = { _, _, _ -> },
    onDoubleTapTextLayer: (String) -> Unit = {},
    onTapStage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isAmoledWhite = LocalAmoledWhite.current
    val accentFill = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyAccent
    val accentText = if (isAmoledWhite) StudioColors.BurgundyDeep else StudioColors.BurgundyTextDark
    val primaryText = if (isAmoledWhite) StudioColors.DarkText else StudioColors.PureWhite
    val secondaryText = if (isAmoledWhite) StudioColors.DarkTextMuted else StudioColors.MutedWhite
    val cardBg = if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioSurface
    val cardBorder = if (isAmoledWhite) StudioColors.WhiteBorder else StudioColors.StudioBorder

    val rotatedSourceW = metadata?.let { if (options.rotationDegrees % 180 != 0) it.displayHeight else it.displayWidth } ?: 0
    val rotatedSourceH = metadata?.let { if (options.rotationDegrees % 180 != 0) it.displayWidth else it.displayHeight } ?: 0

    val (targetW, targetH) = ExportPlanCalculator.targetDimensions(
        format = options.postFormat,
        resolution = options.resolution,
        sourceWidth = rotatedSourceW,
        sourceHeight = rotatedSourceH,
    )
    val targetRatio = if (options.postFormat == PostFormat.ORIGINAL) {
        if (rotatedSourceW > 0 && rotatedSourceH > 0) {
            rotatedSourceW.toFloat() / rotatedSourceH.toFloat()
        } else {
            9f / 16f
        }
    } else {
        options.postFormat.ratioWidth.toFloat() / options.postFormat.ratioHeight.toFloat()
    }
    val cropRect = remember(
        rotatedSourceW, rotatedSourceH, options.framing, options.cropOffsetX, options.cropOffsetY,
        targetW, targetH, showResultPreview,
    ) {
        if (rotatedSourceW > 0 && rotatedSourceH > 0 && !showResultPreview && options.framing == FramingMode.COVER) {
            ExportPlanCalculator.computeCoverCrop(
                sourceWidth = rotatedSourceW,
                sourceHeight = rotatedSourceH,
                targetWidth = targetW,
                targetHeight = targetH,
                offsetX = options.cropOffsetX,
                offsetY = options.cropOffsetY,
            )
        } else {
            null
        }
    }
    val previewTargetFps = remember(metadata, options.targetFps, showResultPreview) {
        val req = options.targetFps.fps
        if (!showResultPreview && metadata != null && req != null && metadata.frameRate > req + 1.0) {
            req
        } else {
            null
        }
    }

    val latestAddedAudioUri by rememberUpdatedState(options.addedAudioUriString)
    val latestShowResult by rememberUpdatedState(showResultPreview)
    val latestAudioNormalize by rememberUpdatedState(options.audioNormalize && !showResultPreview)

    val exoPlayer = remember(context) {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(AudioEnhancerProcessor { latestAudioNormalize }))
                .build()
        }
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    val addedAudioPlayer = remember(context) {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(AudioEnhancerProcessor { latestAudioNormalize }))
                .build()
        }
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var zoomPanX by remember(previewUri) { mutableFloatStateOf(0f) }
    var zoomPanY by remember(previewUri) { mutableFloatStateOf(0f) }
    var lastLoadedUri by remember { mutableStateOf<String?>(null) }
    var textClockMs by remember(previewUri) { mutableLongStateOf(0L) }

    val hasTimedTextLayers = remember(options.textLayers) {
        options.textLayers.any {
            it.startMs > 0L || it.endMs != null || it.animationMode != com.xrtm8.atharmotion.model.TextAnimationMode.NONE
        }
    }
    LaunchedEffect(exoPlayer, isPlaying, previewUri, hasTimedTextLayers) {
        while (previewUri != null && hasTimedTextLayers) {
            textClockMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            kotlinx.coroutines.delay(if (isPlaying) 120L else 350L)
        }
    }

    LaunchedEffect(previewZoom) {
        if (previewZoom <= 1.01f) {
            zoomPanX = 0f
            zoomPanY = 0f
        }
    }

    LaunchedEffect(seekRequest) {
        val req = seekRequest ?: return@LaunchedEffect
        if (previewUri != null) {
            exoPlayer.pause()
            addedAudioPlayer.pause()
            val pos = req.first.coerceAtLeast(0L)
            exoPlayer.seekTo(pos)
            val aDur = addedAudioPlayer.duration
            val audioSeek = if (aDur > 0L) (pos % aDur) else pos
            addedAudioPlayer.seekTo(audioSeek)
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.playWhenReady = false
                exoPlayer.pause()
                addedAudioPlayer.playWhenReady = false
                addedAudioPlayer.pause()
                onHoldCompareOriginal(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!latestAddedAudioUri.isNullOrBlank() && !latestShowResult) {
                    addedAudioPlayer.playWhenReady = playing
                    if (playing) {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val audioDur = addedAudioPlayer.duration
                        val wrappedPos = if (audioDur > 0L) pos % audioDur else pos
                        addedAudioPlayer.seekTo(wrappedPos)
                        addedAudioPlayer.play()
                    } else {
                        addedAudioPlayer.pause()
                    }
                } else {
                    addedAudioPlayer.playWhenReady = false
                    addedAudioPlayer.pause()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                    !latestAddedAudioUri.isNullOrBlank() &&
                    !latestShowResult &&
                    exoPlayer.isPlaying
                ) {
                    addedAudioPlayer.seekTo(0L)
                    addedAudioPlayer.playWhenReady = true
                    addedAudioPlayer.play()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val d = exoPlayer.duration
                if (d > 0) durationMs = d
                if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                    addedAudioPlayer.playWhenReady = false
                    addedAudioPlayer.pause()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onCaptureActionReady(null)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            addedAudioPlayer.playWhenReady = false
            addedAudioPlayer.stop()
            addedAudioPlayer.release()
        }
    }

    LaunchedEffect(
        options.addedAudioUriString,
        options.addedAudioStartMs,
        showResultPreview,
        metadata?.durationMs,
        options.trimStartMs,
        options.trimEndMs,
    ) {
        val uri = options.addedAudioUriString
        if (uri.isNullOrBlank() || showResultPreview) {
            addedAudioPlayer.playWhenReady = false
            addedAudioPlayer.pause()
            addedAudioPlayer.clearMediaItems()
        } else {
            val totalDur = metadata?.durationMs ?: 0L
            val trimStart = options.trimStartMs.coerceAtLeast(0L)
            val trimEnd = (options.trimEndMs ?: totalDur).coerceAtLeast(trimStart)
            val effectiveDur = (trimEnd - trimStart).coerceAtLeast(0L)
            val audioStart = options.addedAudioStartMs.coerceAtLeast(0L)
            val audioItemBuilder = MediaItem.Builder().setUri(uri.toUri())
            if (effectiveDur > 500L) {
                audioItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(audioStart)
                        .setEndPositionMs(audioStart + effectiveDur)
                        .build(),
                )
            } else if (audioStart > 0L) {
                audioItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(audioStart)
                        .build(),
                )
            }
            addedAudioPlayer.setMediaItem(audioItemBuilder.build())
            addedAudioPlayer.prepare()
            addedAudioPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
            addedAudioPlayer.playWhenReady = exoPlayer.isPlaying
        }
    }

    var lastEffectsKey by remember { mutableStateOf<Any?>(null) }

    LaunchedEffect(
        previewUri, cropRect, options.rotationDegrees, options.flipHorizontal, targetW, targetH,
        previewTargetFps, options.atharOverlayPath, options.atharOverlayEnabled, options.kenBurnsMode,
        options.atmosphereMask, options.atmosphereMaskOpacity, options.proceduralPattern, options.proceduralPatternAlpha,
        options.trimStartMs, options.trimEndMs, options.playbackSpeed,
        metadata?.durationMs, showResultPreview,
    ) {
        if (previewUri == null) {
            lastEffectsKey = null
            return@LaunchedEffect
        }
        val overlayPath = if (!showResultPreview && options.atharOverlayEnabled) options.atharOverlayPath else null
        val flipH = if (showResultPreview) false else options.flipHorizontal
        val kbMode = if (showResultPreview) com.xrtm8.atharmotion.model.KenBurnsMode.NONE else options.kenBurnsMode
        val atmMask = if (showResultPreview) com.xrtm8.atharmotion.model.AtmosphereMask.NONE else options.atmosphereMask
        val procPattern = if (showResultPreview) com.xrtm8.atharmotion.model.ProceduralPattern.NONE else options.proceduralPattern
        val rawEffDur = (options.trimEndMs ?: metadata?.durationMs ?: 5_000L) - options.trimStartMs
        val effDur = (rawEffDur / options.playbackSpeed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(1_000L)
        val effectsKey = listOf(
            cropRect,
            if (showResultPreview) 0 else options.rotationDegrees,
            flipH,
            targetW,
            targetH,
            previewTargetFps,
            overlayPath,
            kbMode,
            atmMask,
            options.atmosphereMaskOpacity,
            procPattern,
            options.proceduralPatternAlpha,
            effDur,
        )
        if (effectsKey != lastEffectsKey) {
            lastEffectsKey = effectsKey
            val effects = withContext(Dispatchers.IO) {
                VideoEffectsFactory.buildPreviewEffects(
                    context = context,
                    paramsRef = shaderParamsRef,
                    cropRect = cropRect,
                    rotationDegrees = if (showResultPreview) 0 else options.rotationDegrees,
                    flipHorizontal = flipH,
                    targetWidth = targetW,
                    targetHeight = targetH,
                    previewTargetFps = previewTargetFps,
                    atharOverlayPath = overlayPath,
                    kenBurnsMode = kbMode,
                    durationMs = effDur.coerceAtLeast(1_000L),
                    atmosphereMask = atmMask,
                    atmosphereMaskOpacity = options.atmosphereMaskOpacity,
                    proceduralPattern = procPattern,
                    proceduralPatternAlpha = options.proceduralPatternAlpha,
                )
            }
            exoPlayer.setVideoEffects(effects)
            if (exoPlayer.playbackState != Player.STATE_IDLE) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val play = exoPlayer.playWhenReady
                exoPlayer.prepare()
                if (pos > 0L) exoPlayer.seekTo(pos)
                exoPlayer.playWhenReady = play
            }
        }
    }

    LaunchedEffect(previewUri, options.trimStartMs, options.trimEndMs, metadata?.durationMs, showResultPreview) {
        if (previewUri == null) {
            lastLoadedUri = null
            exoPlayer.playWhenReady = false
            exoPlayer.clearMediaItems()
            addedAudioPlayer.playWhenReady = false
            addedAudioPlayer.pause()
            addedAudioPlayer.clearMediaItems()
            isPlaying = false
            durationMs = 0L
            onCaptureActionReady(null)
            return@LaunchedEffect
        }

        val isSameSource = lastLoadedUri == previewUri
        val resumePos = if (isSameSource) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
        val shouldPlay = if (isSameSource) exoPlayer.playWhenReady else true
        lastLoadedUri = previewUri

        val itemBuilder = MediaItem.Builder().setUri(previewUri.toUri())
        if (!showResultPreview && metadata != null && metadata.isImageSource) {
            val imgDur = (options.trimEndMs ?: metadata.durationMs).coerceIn(1_000L, 60_000L)
            itemBuilder.setImageDurationMs(imgDur)
        } else if (!showResultPreview && metadata != null &&
            (options.trimStartMs > 0L || (options.trimEndMs != null && options.trimEndMs < metadata.durationMs))
        ) {
            val end = (options.trimEndMs ?: metadata.durationMs).coerceAtLeast(options.trimStartMs + 500L)
            itemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(options.trimStartMs)
                    .setEndPositionMs(end)
                    .build(),
            )
        }
        exoPlayer.setMediaItem(itemBuilder.build())
        if (resumePos > 0L) {
            exoPlayer.seekTo(resumePos)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = shouldPlay
    }

    LaunchedEffect(previewUri, playerViewRef) {
        val view = playerViewRef
        if (previewUri == null || view == null) {
            onCaptureActionReady(null)
        } else {
            onCaptureActionReady {
                val layersToBake = if (showResultPreview) emptyList() else options.textLayers
                val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                fun deliverCaptured(bmp: Bitmap) {
                    if (layersToBake.isNotEmpty()) {
                        val overlay = runCatching {
                            com.xrtm8.atharmotion.engine.TextOverlayRenderer.renderFrameBitmap(
                                context,
                                layersToBake,
                                bmp.width,
                                bmp.height,
                                posMs,
                            )
                        }.getOrNull()
                        if (overlay != null) {
                            android.graphics.Canvas(bmp).drawBitmap(overlay, 0f, 0f, null)
                            overlay.recycle()
                        }
                    }
                    onSaveSnapshot(bmp)
                }
                val textureView = view.videoSurfaceView as? android.view.TextureView
                val surfaceView = view.videoSurfaceView as? SurfaceView
                if (textureView != null && textureView.width > 0 && textureView.height > 0 && textureView.isAvailable) {
                    val bitmap = createBitmap(textureView.width, textureView.height, Bitmap.Config.ARGB_8888)
                    val captured = textureView.getBitmap(bitmap)
                    if (captured != null) {
                        deliverCaptured(captured)
                    } else {
                        bitmap.recycle()
                        onSnapshotFailed()
                    }
                } else if (surfaceView == null || surfaceView.width <= 0 || surfaceView.height <= 0 || !surfaceView.holder.surface.isValid) {
                    onSnapshotFailed()
                } else {
                    val bitmap = createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(
                        surfaceView,
                        bitmap,
                        { copyResult ->
                            if (copyResult == PixelCopy.SUCCESS) {
                                deliverCaptured(bitmap)
                            } else {
                                bitmap.recycle()
                                onSnapshotFailed()
                            }
                        },
                        Handler(Looper.getMainLooper()),
                    )
                }
            }
        }
    }

    LaunchedEffect(options.playbackSpeed, showResultPreview, exoPlayer, addedAudioPlayer) {
        val speed = if (showResultPreview) 1.0f else options.playbackSpeed.coerceIn(0.5f, 2.0f)
        exoPlayer.setPlaybackSpeed(speed)
        addedAudioPlayer.setPlaybackSpeed(speed)
    }

    LaunchedEffect(
        options.muteAudio, options.addedAudioUriString, options.replaceOriginalAudio,
        options.originalAudioVolume, options.addedAudioVolume, showResultPreview,
        exoPlayer, addedAudioPlayer,
    ) {
        val hasAdded = !options.addedAudioUriString.isNullOrBlank() && !showResultPreview
        exoPlayer.volume = when {
            options.muteAudio -> 0f
            hasAdded && options.replaceOriginalAudio -> 0f
            else -> options.originalAudioVolume.coerceIn(0f, 1f)
        }
        addedAudioPlayer.volume = if (options.muteAudio || !hasAdded) 0f else options.addedAudioVolume.coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        if (previewUri == null) {
            EmptyPreviewHeroCard(
                options = options,
                recentExport = recentExport,
                isLocked = isLocked,
                strings = strings,
                onPickVideo = onPickVideo,
                onSelectQuickFormat = onSelectQuickFormat,
                onOpenRecent = onOpenRecent,
                onShareRecent = onShareRecent,
            )
        } else {
            val resizeMode = if (!showResultPreview && options.framing == FramingMode.COVER && cropRect == null) {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            } else {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(targetRatio, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioColors.AmoledBlack)
                        .border(
                            0.8.dp,
                            if (splitCompareEnabled || isHoldComparingOriginal) StudioColors.BurgundyBorderActive else cardBorder,
                            RoundedCornerShape(16.dp),
                        ),
                ) {
                    val density = LocalDensity.current
                    val stageWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                    val handleHalfPx = with(density) { 21.dp.roundToPx() }
                    val layoutDirection = LocalLayoutDirection.current

                    var dragCropX by remember(options.cropOffsetX, previewUri) { mutableFloatStateOf(options.cropOffsetX) }
                    var dragCropY by remember(options.cropOffsetY, previewUri) { mutableFloatStateOf(options.cropOffsetY) }
                    var isDraggingCrop by remember { mutableStateOf(false) }

                    val (pendingVisualShiftX, pendingVisualShiftY) = remember(
                        isDraggingCrop, dragCropX, dragCropY, options.cropOffsetX, options.cropOffsetY,
                        rotatedSourceW, rotatedSourceH, stageWidthPx, stageHeightPx,
                    ) {
                        if (!isDraggingCrop || rotatedSourceW <= 0 || rotatedSourceH <= 0) {
                            0f to 0f
                        } else {
                            val srcAspect = rotatedSourceW.toFloat() / rotatedSourceH.toFloat()
                            val stageAspect = stageWidthPx / stageHeightPx.coerceAtLeast(1f)
                            if (srcAspect > stageAspect) {
                                val scaledW = stageHeightPx * srcAspect
                                val maxShiftPx = ((scaledW - stageWidthPx) * 0.5f).coerceAtLeast(0f)
                                (-(dragCropX - options.cropOffsetX) * maxShiftPx) to 0f
                            } else {
                                val scaledH = stageWidthPx / srcAspect.coerceAtLeast(0.01f)
                                val maxShiftPx = ((scaledH - stageHeightPx) * 0.5f).coerceAtLeast(0f)
                                0f to ((dragCropY - options.cropOffsetY) * maxShiftPx)
                            }
                        }
                    }

                    val (videoLeftPx, videoTopPx, videoWidthPx, videoHeightPx) = remember(
                        rotatedSourceW, rotatedSourceH, options.framing, showResultPreview,
                        stageWidthPx, stageHeightPx, targetRatio,
                    ) {
                        if (options.framing == FramingMode.COVER || showResultPreview || rotatedSourceW <= 0 || rotatedSourceH <= 0) {
                            listOf(0f, 0f, stageWidthPx, stageHeightPx)
                        } else {
                            val srcAspect = rotatedSourceW.toFloat() / rotatedSourceH.toFloat().coerceAtLeast(1f)
                            if (srcAspect > targetRatio) {
                                val vh = stageWidthPx / srcAspect
                                listOf(0f, (stageHeightPx - vh) * 0.5f, stageWidthPx, vh)
                            } else {
                                val vw = stageHeightPx * srcAspect
                                listOf((stageWidthPx - vw) * 0.5f, 0f, vw, stageHeightPx)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = previewZoom,
                                scaleY = previewZoom,
                                translationX = zoomPanX,
                                translationY = zoomPanY,
                            ),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                (android.view.LayoutInflater.from(ctx)
                                    .inflate(com.xrtm8.atharmotion.R.layout.preview_player_view, null, false) as PlayerView).apply {
                                    useController = false
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    player = exoPlayer
                                    var lastSurfaceW = 0
                                    var lastSurfaceH = 0
                                    addOnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
                                        val tv = (v as? PlayerView)?.videoSurfaceView as? android.view.TextureView ?: return@addOnLayoutChangeListener
                                        val w = right - left
                                        val h = bottom - top
                                        if (w > 0 && h > 0 && (w != lastSurfaceW || h != lastSurfaceH)) {
                                            lastSurfaceW = w
                                            lastSurfaceH = h
                                            v.post {
                                                val tvW = tv.width.takeIf { it > 0 } ?: w
                                                val tvH = tv.height.takeIf { it > 0 } ?: h
                                                tv.surfaceTexture?.setDefaultBufferSize(tvW, tvH)
                                                exoPlayer.clearVideoTextureView(tv)
                                                exoPlayer.setVideoTextureView(tv)
                                                if (!exoPlayer.isPlaying && exoPlayer.playbackState == Player.STATE_READY) {
                                                    exoPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
                                                }
                                            }
                                        }
                                    }
                                    playerViewRef = this
                                }
                            },
                            update = { view ->
                                view.resizeMode = resizeMode
                                playerViewRef = view
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    translationX = pendingVisualShiftX,
                                    translationY = pendingVisualShiftY,
                                ),
                        )

                        PreviewGestureLayer(
                            previewZoom = previewZoom,
                            hasCropRect = cropRect != null,
                            options = options,
                            showResultPreview = showResultPreview,
                            splitCompareEnabled = splitCompareEnabled,
                            isLocked = isLocked,
                            stageWidthPx = stageWidthPx,
                            stageHeightPx = stageHeightPx,
                            onHoldCompareOriginal = onHoldCompareOriginal,
                            onTapStage = onTapStage,
                            onZoomChange = onZoomChange,
                            onPanChange = { panX, panY ->
                                val maxPanX = stageWidthPx * (previewZoom - 1f) * 0.5f
                                val maxPanY = stageHeightPx * (previewZoom - 1f) * 0.5f
                                zoomPanX = (zoomPanX + panX).coerceIn(-maxPanX, maxPanX)
                                zoomPanY = (zoomPanY + panY).coerceIn(-maxPanY, maxPanY)
                            },
                            onDragCropUpdate = { dragging, cx, cy ->
                                isDraggingCrop = dragging
                                dragCropX = cx
                                dragCropY = cy
                            },
                            onCropOffsetCommit = onCropOffsetChange,
                        )

                        if (!showResultPreview && options.textLayers.isNotEmpty()) {
                            TextCanvasOverlay(
                                layers = options.textLayers,
                                selectedLayerId = selectedTextLayerId,
                                currentPositionMs = if (hasTimedTextLayers) textClockMs else 0L,
                                videoLeftPx = videoLeftPx,
                                videoTopPx = videoTopPx,
                                videoWidthPx = videoWidthPx,
                                videoHeightPx = videoHeightPx,
                                isInteractive = !isLocked,
                                onSelectLayer = { id -> onSelectTextLayer(id) },
                                onMoveLayer = onMoveTextLayer,
                                onDoubleTapLayer = onDoubleTapTextLayer,
                            )
                        }

                        if (splitCompareEnabled && !showResultPreview && !isHoldComparingOriginal) {
                            SplitCompareOverlay(
                                videoLeftPx = videoLeftPx,
                                videoTopPx = videoTopPx,
                                videoWidthPx = videoWidthPx,
                                videoHeightPx = videoHeightPx,
                                splitPosition = splitPosition,
                                strings = strings,
                                onSplitPositionChange = onSplitPositionChange,
                            )
                        }
                    }

                    if (isHoldComparingOriginal && !showResultPreview) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp),
                        ) {
                            PreviewOverlayPill(strings.before)
                        }
                    } else if (!showResultPreview && options.framing == FramingMode.COVER && !isLocked && previewZoom <= 1.05f &&
                        cropRect != null && options.cropOffsetX == 0f && options.cropOffsetY == 0f
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                        ) {
                            PreviewOverlayPill(strings.dragCropHint)
                        }
                    }

                    if (showSafeZones) {
                        SafeZonesOverlay(platform = options.platform, postFormat = options.postFormat)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                PreviewScrubberBar(
                    exoPlayer = exoPlayer,
                    addedAudioPlayer = addedAudioPlayer,
                    previewUri = previewUri,
                    hasAddedAudio = !options.addedAudioUriString.isNullOrBlank() && !showResultPreview,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    seekRequest = seekRequest,
                    isAmoledWhite = isAmoledWhite,
                    secondaryText = secondaryText,
                    accentText = accentText,
                    accentFill = accentFill,
                    strings = strings,
                    onDurationUpdate = { d -> durationMs = d },
                )
            }
        }
    }
}

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(java.util.Locale.US, min, sec)
}

fun formatSizeMb(bytes: Long): String {
    val mb = (bytes / (1024.0 * 1024.0)).coerceAtLeast(0.1)
    return "%.1f MB".format(java.util.Locale.US, mb)
}
