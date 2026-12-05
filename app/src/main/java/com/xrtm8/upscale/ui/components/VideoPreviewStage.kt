package com.xrtm8.upscale.ui.components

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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.xrtm8.upscale.engine.LiveShaderParams
import com.xrtm8.upscale.engine.RecentExportItem
import com.xrtm8.upscale.engine.VideoEffectsFactory
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.ExportPlanCalculator
import com.xrtm8.upscale.model.FramingMode
import com.xrtm8.upscale.model.PlatformPreset
import com.xrtm8.upscale.model.PostFormat
import com.xrtm8.upscale.model.VideoMetadata
import com.xrtm8.upscale.ui.StudioStrings
import com.xrtm8.upscale.ui.theme.LocalAmoledWhite
import com.xrtm8.upscale.ui.theme.StudioColors
import kotlinx.coroutines.delay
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

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    val addedAudioPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var zoomPanX by remember(previewUri) { mutableFloatStateOf(0f) }
    var zoomPanY by remember(previewUri) { mutableFloatStateOf(0f) }
    var lastLoadedUri by remember { mutableStateOf<String?>(null) }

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
            addedAudioPlayer.seekTo(pos)
            positionMs = pos
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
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
                if (!options.addedAudioUriString.isNullOrBlank() && !showResultPreview) {
                    if (playing) {
                        addedAudioPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
                        addedAudioPlayer.play()
                    } else {
                        addedAudioPlayer.pause()
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val d = exoPlayer.duration
                if (d > 0) durationMs = d
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onCaptureActionReady(null)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            addedAudioPlayer.release()
        }
    }

    LaunchedEffect(options.addedAudioUriString, showResultPreview) {
        val uri = options.addedAudioUriString
        if (uri.isNullOrBlank() || showResultPreview) {
            addedAudioPlayer.pause()
            addedAudioPlayer.clearMediaItems()
        } else {
            addedAudioPlayer.setMediaItem(MediaItem.fromUri(uri.toUri()))
            addedAudioPlayer.prepare()
            addedAudioPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
            addedAudioPlayer.playWhenReady = exoPlayer.isPlaying
        }
    }

    LaunchedEffect(
        previewUri, cropRect, options.rotationDegrees, targetW, targetH,
        previewTargetFps, options.trimStartMs, options.trimEndMs,
        options.atharOverlayPath, options.atharOverlayEnabled, showResultPreview,
    ) {
        if (previewUri == null) {
            lastLoadedUri = null
            exoPlayer.clearMediaItems()
            isPlaying = false
            positionMs = 0L
            durationMs = 0L
            onCaptureActionReady(null)
            return@LaunchedEffect
        }

        val isSameSource = lastLoadedUri == previewUri
        val resumePos = if (isSameSource) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
        val shouldPlay = if (isSameSource) exoPlayer.playWhenReady else true
        lastLoadedUri = previewUri

        val effects = VideoEffectsFactory.buildPreviewEffects(
            paramsRef = shaderParamsRef,
            cropRect = cropRect,
            rotationDegrees = if (showResultPreview) 0 else options.rotationDegrees,
            targetWidth = targetW,
            targetHeight = targetH,
            previewTargetFps = previewTargetFps,
            atharOverlayPath = if (!showResultPreview && options.atharOverlayEnabled) options.atharOverlayPath else null,
        )
        exoPlayer.setVideoEffects(effects)

        val itemBuilder = MediaItem.Builder().setUri(previewUri.toUri())
        if (!showResultPreview && metadata != null &&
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
                val surfaceView = view.videoSurfaceView as? SurfaceView
                if (surfaceView == null || surfaceView.width <= 0 || surfaceView.height <= 0 || !surfaceView.holder.surface.isValid) {
                    onSnapshotFailed()
                } else {
                    val bitmap = createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(
                        surfaceView,
                        bitmap,
                        { copyResult ->
                            if (copyResult == PixelCopy.SUCCESS) {
                                onSaveSnapshot(bitmap)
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

    LaunchedEffect(exoPlayer, isPlaying, previewUri) {
        while (previewUri != null) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val d = exoPlayer.duration
            if (d > 0) durationMs = d
            delay(if (isPlaying) 100L else 350L)
        }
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
            val heroGrad = if (isAmoledWhite) {
                Brush.verticalGradient(listOf(StudioColors.WhiteSurface, StudioColors.WhiteSurfaceElevated))
            } else {
                Brush.verticalGradient(listOf(StudioColors.BurgundyGlow, StudioColors.StudioSurface))
            }
            val heroBorder = if (isAmoledWhite) {
                Brush.horizontalGradient(listOf(accentFill.copy(alpha = 0.45f), StudioColors.WhiteBorder))
            } else {
                Brush.horizontalGradient(listOf(accentFill.copy(alpha = 0.7f), Color(0x33E02447)))
            }

            Column(
                modifier = Modifier.fillMaxWidth(0.94f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(heroGrad)
                        .border(1.dp, heroBorder, RoundedCornerShape(22.dp))
                        .padding(20.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accentFill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = StudioColors.PureWhite,
                                modifier = Modifier.size(25.dp),
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = strings.heroTitle,
                                color = primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = strings.heroSubtitle,
                                color = secondaryText,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                            )
                        }

                        val quickFormats = ExportOptions.allowedFormats(options.platform)
                            .filter { it != PostFormat.STORY }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickFormats.forEach { format ->
                                val selected = options.postFormat == format
                                val label = when (format) {
                                    PostFormat.ORIGINAL -> strings.originalFormat
                                    PostFormat.REEL -> "${strings.reel} · \u20669:16\u2069"
                                    PostFormat.FEED -> "${strings.feed} · \u20664:5\u2069"
                                    PostFormat.LANDSCAPE -> strings.landscape
                                    PostFormat.STORY -> strings.story
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) accentFill else if (isAmoledWhite) StudioColors.WhiteSurface else StudioColors.StudioBackground,
                                        )
                                        .border(
                                            0.5.dp,
                                            if (selected) accentFill else cardBorder,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectQuickFormat(format)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) StudioColors.PureWhite else primaryText,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPickVideo()
                            },
                            enabled = !isLocked,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentFill,
                                contentColor = StudioColors.PureWhite,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(
                                text = strings.chooseVideo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = StudioColors.PureWhite,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                if (recentExport != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(0.5.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.latestExport,
                                color = accentText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${recentExport.name} · \u2066${recentExport.width}×${recentExport.height}\u2069 · \u2066${formatSizeMb(recentExport.sizeBytes)}\u2069",
                                color = secondaryText,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { onOpenRecent(recentExport) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = strings.openInGallery,
                                    tint = primaryText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onShareRecent(recentExport) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = strings.shareVideo,
                                    tint = accentText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val resizeMode = if (!showResultPreview && options.framing == FramingMode.COVER) {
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

                    val pendingVisualShiftX = if (isDraggingCrop) {
                        -(dragCropX - options.cropOffsetX) * stageWidthPx * 0.18f
                    } else {
                        0f
                    }
                    val pendingVisualShiftY = if (isDraggingCrop) {
                        (dragCropY - options.cropOffsetY) * stageHeightPx * 0.18f
                    } else {
                        0f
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
                                translationX = zoomPanX + pendingVisualShiftX,
                                translationY = zoomPanY + pendingVisualShiftY,
                            ),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    player = exoPlayer
                                    playerViewRef = this
                                }
                            },
                            update = { view ->
                                view.resizeMode = resizeMode
                                playerViewRef = view
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(
                                    previewZoom,
                                    cropRect != null,
                                    options.framing,
                                    showResultPreview,
                                    splitCompareEnabled,
                                    isLocked,
                                    stageWidthPx,
                                    stageHeightPx,
                                    layoutDirection,
                                ) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val downPos = down.position
                                        val downTime = System.currentTimeMillis()
                                        var activeCropX = options.cropOffsetX
                                        var activeCropY = options.cropOffsetY
                                        var didDragCrop = false
                                        var holdingOriginal = false
                                        var movedFar = false

                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            val canDragCrop = pressedCount == 1 &&
                                                previewZoom <= 1.05f &&
                                                !showResultPreview &&
                                                options.framing == FramingMode.COVER &&
                                                !isLocked &&
                                                cropRect != null

                                            if (pressedCount == 1 && !movedFar) {
                                                val currentPos = event.changes.firstOrNull()?.position ?: downPos
                                                if ((currentPos - downPos).getDistance() > viewConfiguration.touchSlop) {
                                                    movedFar = true
                                                    if (holdingOriginal) {
                                                        holdingOriginal = false
                                                        onHoldCompareOriginal(false)
                                                    }
                                                } else if (!holdingOriginal &&
                                                    !showResultPreview &&
                                                    !splitCompareEnabled &&
                                                    !isLocked &&
                                                    System.currentTimeMillis() - downTime >= 160L
                                                ) {
                                                    holdingOriginal = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onHoldCompareOriginal(true)
                                                }
                                            }

                                            if (pressedCount >= 2 || previewZoom > 1.05f) {
                                                if (holdingOriginal) {
                                                    holdingOriginal = false
                                                    onHoldCompareOriginal(false)
                                                }
                                                val zoomChange = event.calculateZoom()
                                                val pan = event.calculatePan()
                                                if (abs(zoomChange - 1f) > 0.002f || (previewZoom > 1.05f && pan != Offset.Zero)) {
                                                    val nextZoom = (previewZoom * zoomChange).coerceIn(1f, 3f)
                                                    if (nextZoom != previewZoom) {
                                                        onZoomChange(nextZoom)
                                                    }
                                                    if (nextZoom > 1.02f) {
                                                        val maxPanX = stageWidthPx * (nextZoom - 1f) * 0.5f
                                                        val maxPanY = stageHeightPx * (nextZoom - 1f) * 0.5f
                                                        zoomPanX = (zoomPanX + pan.x).coerceIn(-maxPanX, maxPanX)
                                                        zoomPanY = (zoomPanY + pan.y).coerceIn(-maxPanY, maxPanY)
                                                    }
                                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                }
                                            } else if (canDragCrop && !holdingOriginal) {
                                                val pan = event.calculatePan()
                                                if (pan != Offset.Zero) {
                                                    isDraggingCrop = true
                                                    didDragCrop = true
                                                    val dirSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                                                    val dx = -(pan.x * dirSign) / (stageWidthPx * 0.45f)
                                                    val dy = pan.y / (stageHeightPx * 0.45f)
                                                    activeCropX = (activeCropX + dx).coerceIn(-1f, 1f)
                                                    activeCropY = (activeCropY + dy).coerceIn(-1f, 1f)
                                                    dragCropX = activeCropX
                                                    dragCropY = activeCropY
                                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })

                                        if (holdingOriginal) {
                                            onHoldCompareOriginal(false)
                                        }
                                        if (didDragCrop) {
                                            isDraggingCrop = false
                                            onCropOffsetChange(activeCropX, activeCropY)
                                        }
                                    }
                                },
                        )

                        if (splitCompareEnabled && !showResultPreview && !isHoldComparingOriginal) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                val splitXPx = (videoLeftPx + videoWidthPx * splitPosition).roundToInt()
                                val videoWdp = with(density) { videoWidthPx.toDp() }
                                val videoHdp = with(density) { videoHeightPx.toDp() }
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(splitXPx - 1, videoTopPx.roundToInt()) }
                                            .width(2.dp)
                                            .height(videoHdp)
                                            .background(StudioColors.BurgundyAccent),
                                    )

                                    Row(
                                        modifier = Modifier
                                            .offset { IntOffset(videoLeftPx.roundToInt(), videoTopPx.roundToInt()) }
                                            .width(videoWdp)
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        OverlayPill(strings.before)
                                        OverlayPill(strings.after)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .offset { IntOffset(splitXPx - handleHalfPx, 0) }
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(StudioColors.GlassBackground)
                                            .border(1.dp, StudioColors.BurgundyAccent, CircleShape)
                                            .pointerInput(videoWidthPx) {
                                                detectDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    onSplitPositionChange(splitPosition + dragAmount.x / videoWidthPx.coerceAtLeast(1f))
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                                            contentDescription = strings.compare,
                                            tint = StudioColors.PureWhite,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isHoldComparingOriginal && !showResultPreview) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp),
                        ) {
                            OverlayPill(strings.before)
                        }
                    } else if (!showResultPreview && options.framing == FramingMode.COVER && !isLocked && previewZoom <= 1.05f &&
                        cropRect != null && options.cropOffsetX == 0f && options.cropOffsetY == 0f
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                        ) {
                            OverlayPill(strings.dragCropHint)
                        }
                    }

                    if (showSafeZones) {
                        SafeZonesOverlay(platform = options.platform, postFormat = options.postFormat)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val total = durationMs.coerceAtLeast(1L)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth(0.96f)
                            .height(36.dp),
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val target = (exoPlayer.currentPosition - 1_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                addedAudioPlayer.seekTo(target)
                                positionMs = target
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastRewind,
                                contentDescription = strings.stepBack,
                                tint = secondaryText,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                    addedAudioPlayer.pause()
                                } else {
                                    exoPlayer.play()
                                    if (!options.addedAudioUriString.isNullOrBlank() && !showResultPreview) {
                                        addedAudioPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
                                        addedAudioPlayer.play()
                                    }
                                }
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) strings.pause else strings.play,
                                tint = accentText,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val target = (exoPlayer.currentPosition + 1_000L).coerceAtMost(total)
                                exoPlayer.seekTo(target)
                                addedAudioPlayer.seekTo(target)
                                positionMs = target
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = strings.stepForward,
                                tint = secondaryText,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        val progressFrac = (positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        val trackInactive = if (isAmoledWhite) StudioColors.WhiteSurfaceElevated else StudioColors.StudioSurfaceElevated
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                                .pointerInput(total) {
                                    detectTapGestures { pos ->
                                        val f = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        val seekMs = (f * total).toLong()
                                        positionMs = seekMs
                                        exoPlayer.seekTo(seekMs)
                                        addedAudioPlayer.seekTo(seekMs)
                                    }
                                }
                                .pointerInput(total) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                        val seekMs = (f * total).toLong()
                                        positionMs = seekMs
                                        exoPlayer.seekTo(seekMs)
                                        addedAudioPlayer.seekTo(seekMs)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
                                val y = size.height * 0.5f
                                val pad = 6.dp.toPx()
                                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                val thumbX = pad + progressFrac * usableW
                                val trackH = 3.dp.toPx()
                                drawLine(trackInactive, Offset(pad, y), Offset(pad + usableW, y), trackH, StrokeCap.Round)
                                drawLine(accentFill, Offset(pad, y), Offset(thumbX, y), trackH, StrokeCap.Round)
                                drawCircle(accentFill, 5.5.dp.toPx(), Offset(thumbX, y))
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${formatMs(positionMs)} / ${formatMs(total)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayPill(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = StudioColors.PureWhite,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioColors.GlassBackground)
            .border(0.5.dp, StudioColors.StudioBorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun SafeZonesOverlay(platform: PlatformPreset, postFormat: PostFormat) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        val stroke = Color(0xAAF5F6F8)
        when (postFormat) {
            PostFormat.REEL -> {
                val (topPct, bottomPct, rightPct) = when (platform) {
                    PlatformPreset.TIKTOK -> Triple(0.13f, 0.70f, 0.82f)
                    PlatformPreset.YOUTUBE -> Triple(0.12f, 0.74f, 0.84f)
                    PlatformPreset.INSTAGRAM, PlatformPreset.FACEBOOK -> Triple(0.14f, 0.72f, 0.84f)
                }
                val topSafe = size.height * topPct
                val bottomSafe = size.height * bottomPct
                val rightSafe = size.width * rightPct
                drawLine(stroke, Offset(0f, topSafe), Offset(size.width, topSafe), 2f, pathEffect = dash)
                drawLine(stroke, Offset(0f, bottomSafe), Offset(size.width, bottomSafe), 2f, pathEffect = dash)
                drawLine(stroke, Offset(rightSafe, topSafe), Offset(rightSafe, bottomSafe), 2f, pathEffect = dash)
            }
            PostFormat.STORY -> {
                val topSafe = size.height * 0.14f
                val bottomSafe = size.height * 0.84f
                drawLine(stroke, Offset(0f, topSafe), Offset(size.width, topSafe), 2f, pathEffect = dash)
                drawLine(stroke, Offset(0f, bottomSafe), Offset(size.width, bottomSafe), 2f, pathEffect = dash)
            }
            PostFormat.ORIGINAL, PostFormat.FEED, PostFormat.LANDSCAPE -> {
                val insetX = size.width * 0.06f
                val insetY = size.height * 0.08f
                drawLine(stroke, Offset(insetX, insetY), Offset(size.width - insetX, insetY), 2f, pathEffect = dash)
                drawLine(stroke, Offset(insetX, size.height - insetY), Offset(size.width - insetX, size.height - insetY), 2f, pathEffect = dash)
            }
        }
    }
}

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}

fun formatSizeMb(bytes: Long): String {
    val mb = (bytes / (1024.0 * 1024.0)).coerceAtLeast(0.1)
    return "%.1f MB".format(mb)
}
