package com.xrtm8.atharmotion.engine

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodecInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.xrtm8.atharmotion.MainActivity
import com.xrtm8.atharmotion.R
import com.xrtm8.atharmotion.UpscaleApp
import com.xrtm8.atharmotion.data.PreferencesStore
import com.xrtm8.atharmotion.model.AppError
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.BatchItemStatus
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.ExportState
import com.xrtm8.atharmotion.model.LocalizedExportException
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.stringsFor
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@UnstableApi
class ExportForegroundService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val cancelled = AtomicBoolean(false)
    private val finalizing = AtomicBoolean(false)
    private val activeSession = AtomicBoolean(false)
    private val sessionToken = java.util.concurrent.atomic.AtomicLong(0L)

    private var wakeLock: PowerManager.WakeLock? = null
    private var transformer: Transformer? = null
    private var tempFile: File? = null
    private var activeRequest: ActiveExportRequest? = null
    private var currentOutputName: String = ""
    private var currentDurationMs: Long = 1L
    private var currentStartedAtMs: Long = 0L
    private var batchMode = false
    private var batchTotalCount = 0
    private var batchCompletedOrProcessed = 0
    @Volatile
    private var cachedLanguage: AppLanguage = AppLanguage.AR
    @Volatile
    private var cachedBatchCaps: DeviceCapabilities? = null

    private val progressPoller = object : Runnable {
        override fun run() {
            val active = transformer ?: return
            val req = activeRequest ?: return
            if (cancelled.get()) return
            val holder = ProgressHolder()
            if (active.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                val pct = (holder.progress / 100f).coerceIn(0f, 0.97f)
                ExportRepository.setState(
                    ExportState.Running(
                        jobId = req.jobId,
                        progress = pct,
                        processedMs = (currentDurationMs * pct).toLong(),
                        totalMs = currentDurationMs,
                        outputName = currentOutputName,
                        startedAtMs = currentStartedAtMs,
                        batchIndex = req.batchIndex,
                        batchTotal = req.batchTotal,
                    ),
                )
                updateNotification((pct * 100).toInt(), currentOutputName, req.batchIndex, req.batchTotal)
            }
            handler.postDelayed(this, 250L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                cancelExport()
                return START_NOT_STICKY
            }
            ACTION_START_JOB -> {
                val jobId = intent.getStringExtra(EXTRA_JOB_ID)
                if (!activeSession.compareAndSet(false, true)) {
                    jobId?.let { ExportRepository.takeSingleJob(it) }
                    return START_NOT_STICKY
                }
                val request = jobId?.let { ExportRepository.takeSingleJob(it) }
                if (request == null) {
                    activeSession.set(false)
                    startForegroundInternal(buildNotification(0, "", 0, 0))
                    stopSelf()
                    return START_NOT_STICKY
                }
                batchMode = false
                batchTotalCount = 0
                batchCompletedOrProcessed = 0
                cachedBatchCaps = null
                cancelled.set(false)
                finalizing.set(false)
                acquireWakeLock()
                startForegroundInternal(buildNotification(0, request.source.name, 0, 0))
                startExportJob(request)
                return START_NOT_STICKY
            }
            ACTION_START_BATCH -> {
                if (!activeSession.compareAndSet(false, true)) {
                    return START_NOT_STICKY
                }
                cancelled.set(false)
                finalizing.set(false)
                cachedBatchCaps = null
                ExportRepository.initFromPrefs(applicationContext)
                val queuedCount = ExportRepository.batchQueue.value.count { it.status == BatchItemStatus.QUEUED }
                if (queuedCount == 0) {
                    activeSession.set(false)
                    startForegroundInternal(buildNotification(0, "", 0, 0))
                    ExportRepository.setBatchRunning(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                batchMode = true
                batchTotalCount = queuedCount
                batchCompletedOrProcessed = 0
                ExportRepository.setBatchRunning(true)
                acquireWakeLock()
                startForegroundInternal(buildNotification(0, "", 1, batchTotalCount))
                startNextBatchItem()
                return START_NOT_STICKY
            }
            else -> {
                startForegroundInternal(buildNotification(0, "", 0, 0))
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        cancelled.set(true)
        handler.removeCallbacks(progressPoller)
        transformer?.cancel()
        transformer = null
        if (batchMode) {
            ExportRepository.markPendingBatchCancelled(applicationContext)
            ExportRepository.setBatchRunning(false)
        }
        // If finalizeExport is actively reading tempFile on ioExecutor, let its completion handler
        // clean up tempFile and stop the service instead of deleting tempFile out from under it.
        if (!finalizing.get()) {
            failExport(AppError.ExportTimedOut)
        }
    }

    private fun startForegroundInternal(notification: Notification) {
        cachedLanguage = PreferencesStore(this).loadLanguage()
        UpscaleApp.syncNotificationChannel(applicationContext, cachedLanguage)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startNextBatchItem() {
        if (cancelled.get()) {
            finishBatchCancelled()
            return
        }
        val nextItem = ExportRepository.batchQueue.value.firstOrNull { it.status == BatchItemStatus.QUEUED }
        if (nextItem == null) {
            ExportRepository.setBatchRunning(false)
            ExportRepository.registerCancel(null)
            stopForegroundAndSelf()
            return
        }

        batchCompletedOrProcessed += 1
        val currentIndex = batchCompletedOrProcessed.coerceAtMost(batchTotalCount)
        val baseOptions = ExportRepository.getActiveBatchOptions()

        val token = sessionToken.get()
        ioExecutor.execute {
            val resolvedBaseOptions = baseOptions ?: PreferencesStore(applicationContext).loadOptions()
            val caps = cachedBatchCaps ?: MediaInspector.inspectDeviceCapabilities(applicationContext).also {
                cachedBatchCaps = it
            }
            val itemBase = nextItem.presetOverride?.let { resolvedBaseOptions.withPreset(it) } ?: resolvedBaseOptions
            val itemOptions = itemBase.copy(
                postFormat = nextItem.postFormatOverride ?: itemBase.postFormat,
                cropOffsetX = nextItem.cropOffsetXOverride ?: 0f,
                cropOffsetY = nextItem.cropOffsetYOverride ?: 0f,
                rotationDegrees = nextItem.rotationDegreesOverride ?: 0,
                trimStartMs = nextItem.trimStartMsOverride ?: 0L,
                trimEndMs = nextItem.trimEndMsOverride ?: nextItem.metadata.durationMs,
            ).normalizedForPlatform(caps)

            val planResult = ExportPlanCalculator.buildPlan(nextItem.metadata, itemOptions, caps)
            handler.post {
                if (cancelled.get() || sessionToken.get() != token) {
                    if (sessionToken.get() == token) finishBatchCancelled()
                    return@post
                }
                planResult.onFailure { err ->
                    val appError = (err as? LocalizedExportException)?.appError
                        ?: AppError.UnableToPrepareExport(err.message)
                    val localized = stringsFor(cachedLanguage).formatError(appError)
                    ExportRepository.updateBatchQueue(applicationContext) { list ->
                        list.map {
                            if (it.id == nextItem.id) {
                                it.copy(status = BatchItemStatus.FAILED, error = appError, errorMessage = localized)
                            } else {
                                it
                            }
                        }
                    }
                    startNextBatchItem()
                }.onSuccess { plan ->
                    ExportRepository.updateBatchQueue(applicationContext) { list ->
                        list.map {
                            if (it.id == nextItem.id) it.copy(status = BatchItemStatus.RUNNING, error = null, errorMessage = null) else it
                        }
                    }
                    val req = ActiveExportRequest(
                        jobId = UUID.randomUUID().toString(),
                        source = nextItem.metadata,
                        options = itemOptions,
                        plan = plan,
                        batchItemId = nextItem.id,
                        batchIndex = currentIndex,
                        batchTotal = batchTotalCount,
                    )
                    startExportJob(req)
                }
            }
        }
    }

    private fun startExportJob(request: ActiveExportRequest) {
        acquireWakeLock()
        activeRequest = request
        val jobId = request.jobId
        val outputName = ExportPlanCalculator.buildSmartOutputName(request.source.name, request.options)
        currentOutputName = outputName
        currentDurationMs = request.plan.effectiveDurationMs.coerceAtLeast(1L)
        currentStartedAtMs = System.currentTimeMillis()

        updateNotification(0, outputName, request.batchIndex, request.batchTotal)
        ExportRepository.registerCancel { cancelExport() }
        ExportRepository.setState(
            ExportState.Running(
                jobId = jobId,
                progress = 0f,
                processedMs = 0L,
                totalMs = currentDurationMs,
                outputName = outputName,
                startedAtMs = currentStartedAtMs,
                batchIndex = request.batchIndex,
                batchTotal = request.batchTotal,
            ),
        )

        val outDir = File(cacheDir, "upscale-exports").apply { mkdirs() }
        val file = File(outDir, "result-$jobId.mp4")
        tempFile = file

        val videoMime = if (request.plan.useHevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264
        val encoderFactoryBuilder = DefaultEncoderFactory.Builder(this)
            .setEnableFallback(true)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(request.plan.bitrateBps)
                    .setBitrateMode(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
                    .setiFrameIntervalSeconds(2.0f)
                    .build(),
            )
        if (!request.plan.muteAudio && request.plan.audioBitrateBps > 0) {
            encoderFactoryBuilder.setRequestedAudioEncoderSettings(
                AudioEncoderSettings.Builder()
                    .setBitrate(request.plan.audioBitrateBps)
                    .build(),
            )
        }
        val encoderFactory = encoderFactoryBuilder.build()

        val activeTransformer = Transformer.Builder(this)
            .setEncoderFactory(encoderFactory)
            .setVideoMimeType(videoMime)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    handler.removeCallbacks(progressPoller)
                    transformer = null
                    if (cancelled.get()) {
                        finishCancelled()
                        return
                    }
                    ExportRepository.setState(
                        ExportState.Running(
                            jobId = jobId,
                            progress = 0.98f,
                            processedMs = currentDurationMs,
                            totalMs = currentDurationMs,
                            outputName = outputName,
                            startedAtMs = currentStartedAtMs,
                            batchIndex = request.batchIndex,
                            batchTotal = request.batchTotal,
                        ),
                    )
                    updateNotification(98, outputName, request.batchIndex, request.batchTotal)
                    finalizeExport(file, outputName, request)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exception: ExportException,
                ) {
                    handler.removeCallbacks(progressPoller)
                    transformer = null
                    if (cancelled.get()) {
                        finishCancelled()
                    } else {
                        val detail = "${exception.errorCodeName}: ${exception.message ?: "Device video encoder failed."}"
                        handleJobFailure(request, AppError.GenericFailure(detail))
                    }
                }
            })
            .build()

        val token = sessionToken.incrementAndGet()
        ioExecutor.execute {
            val compResult = runCatching {
                ExportCompositionFactory.buildComposition(
                    context = applicationContext,
                    source = request.source,
                    plan = request.plan,
                    options = request.options,
                )
            }
            handler.post {
                if (cancelled.get() || sessionToken.get() != token) {
                    if (sessionToken.get() == token) finishCancelled()
                    return@post
                }
                compResult.onSuccess { composition ->
                    try {
                        transformer = activeTransformer
                        activeTransformer.start(composition, file.absolutePath)
                        handler.postDelayed(progressPoller, 250L)
                    } catch (error: Exception) {
                        handler.removeCallbacks(progressPoller)
                        transformer = null
                        handleJobFailure(request, AppError.UnableToPrepareExport(error.message))
                    }
                }.onFailure { error ->
                    handler.removeCallbacks(progressPoller)
                    transformer = null
                    handleJobFailure(request, AppError.UnableToPrepareExport(error.message))
                }
            }
        }
    }

    private fun finalizeExport(
        file: File,
        outputName: String,
        request: ActiveExportRequest,
    ) {
        finalizing.set(true)
        val expectAudio = (request.source.hasAudio ||
            request.plan.extraClips.any { it.hasAudio } ||
            request.plan.addedAudioUriString != null) && !request.plan.muteAudio
        ioExecutor.execute {
            val published = ExportRepository.publishVerifiedExport(
                context = applicationContext,
                tempFile = file,
                outputName = outputName,
                plan = request.plan,
                hadAudio = expectAudio,
                isCancelled = { cancelled.get() },
            )
            file.delete()
            handler.post {
                finalizing.set(false)
                tempFile = null
                if (cancelled.get()) {
                    finishCancelled()
                    return@post
                }
                published.onSuccess { (uri, meta) ->
                    ExportRepository.setState(
                        ExportState.Completed(
                            jobId = request.jobId,
                            outputUriString = uri.toString(),
                            outputName = outputName,
                            metadata = meta,
                        ),
                    )
                    if (request.batchItemId != null) {
                        ExportRepository.updateBatchQueue(applicationContext) { list ->
                            list.map {
                                if (it.id == request.batchItemId) {
                                    it.copy(
                                        status = BatchItemStatus.COMPLETED,
                                        outputUriString = uri.toString(),
                                        outputSizeBytes = meta.sizeBytes,
                                        error = null,
                                        errorMessage = null,
                                    )
                                } else {
                                    it
                                }
                            }
                        }
                        startNextBatchItem()
                    } else {
                        ExportRepository.registerCancel(null)
                        stopForegroundAndSelf()
                    }
                }.onFailure { error ->
                    val appError = (error as? LocalizedExportException)?.appError
                        ?: AppError.GenericFailure(error.message ?: "Export verification failed.")
                    handleJobFailure(request, appError)
                }
            }
        }
    }

    private fun handleJobFailure(request: ActiveExportRequest, error: AppError) {
        tempFile?.delete()
        tempFile = null
        if (request.batchItemId != null) {
            val localized = stringsFor(cachedLanguage).formatError(error)
            ExportRepository.updateBatchQueue(applicationContext) { list ->
                list.map {
                    if (it.id == request.batchItemId) {
                        it.copy(status = BatchItemStatus.FAILED, error = error, errorMessage = localized)
                    } else {
                        it
                    }
                }
            }
            startNextBatchItem()
        } else {
            failExport(error)
        }
    }

    private fun cancelExport() {
        if (!cancelled.compareAndSet(false, true)) return
        handler.removeCallbacks(progressPoller)
        transformer?.cancel()
        transformer = null
        if (!finalizing.get()) {
            finishCancelled()
        }
    }

    private fun finishCancelled() {
        tempFile?.delete()
        tempFile = null
        if (batchMode) {
            finishBatchCancelled()
        } else {
            ExportRepository.registerCancel(null)
            ExportRepository.setState(ExportState.Cancelled)
            stopForegroundAndSelf()
        }
    }

    private fun finishBatchCancelled() {
        ExportRepository.markPendingBatchCancelled(applicationContext)
        ExportRepository.setBatchRunning(false)
        ExportRepository.registerCancel(null)
        ExportRepository.setState(ExportState.Cancelled)
        stopForegroundAndSelf()
    }

    private fun failExport(error: AppError) {
        tempFile?.delete()
        tempFile = null
        ExportRepository.registerCancel(null)
        ExportRepository.setState(ExportState.Failed(error))
        stopForegroundAndSelf()
    }

    private fun stopForegroundAndSelf() {
        activeRequest = null
        cachedBatchCaps = null
        activeSession.set(false)
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        runCatching {
            val existing = wakeLock
            if (existing?.isHeld == true) {
                // Renew for another 60 minutes per job so long batches never lose CPU lock.
                existing.acquire(60L * 60L * 1000L)
                return
            }
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "athar_motion:ExportWakeLock")?.apply {
                setReferenceCounted(false)
                acquire(60L * 60L * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun updateNotification(progressPercent: Int, outputName: String, batchIndex: Int, batchTotal: Int) {
        getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(progressPercent, outputName, batchIndex, batchTotal))
    }

    private fun buildNotification(
        progressPercent: Int,
        outputName: String,
        batchIndex: Int,
        batchTotal: Int,
    ): Notification {
        val strings = stringsFor(cachedLanguage)
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ExportForegroundService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val batchPrefix = if (batchTotal > 0) "${strings.batchProgressLabel.format(batchIndex, batchTotal)} · " else ""
        val title = "$batchPrefix${strings.exporting} · $progressPercent%"
        return NotificationCompat.Builder(this, ExportRepository.EXPORT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_upscale)
            .setContentTitle(title)
            .setContentText(outputName.ifBlank { strings.preparing })
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, strings.cancel, cancelIntent)
            .build()
    }

    override fun onDestroy() {
        cancelled.set(true)
        activeSession.set(false)
        cachedBatchCaps = null
        handler.removeCallbacks(progressPoller)
        runCatching { transformer?.cancel() }
        transformer = null
        runCatching { tempFile?.delete() }
        tempFile = null
        releaseWakeLock()
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4001
        private const val ACTION_START_JOB = "com.xrtm8.atharmotion.action.START_EXPORT"
        private const val ACTION_START_BATCH = "com.xrtm8.atharmotion.action.START_BATCH_EXPORT"
        private const val ACTION_CANCEL = "com.xrtm8.atharmotion.action.CANCEL_EXPORT"
        private const val EXTRA_JOB_ID = "extra_job_id"

        fun start(
            context: Context,
            source: VideoMetadata,
            options: ExportOptions,
            plan: ExportPlan,
        ): Boolean {
            val jobId = UUID.randomUUID().toString()
            val req = ActiveExportRequest(jobId = jobId, source = source, options = options, plan = plan)
            ExportRepository.enqueueSingleJob(req)
            return runCatching {
                val intent = Intent(context, ExportForegroundService::class.java)
                    .setAction(ACTION_START_JOB)
                    .putExtra(EXTRA_JOB_ID, jobId)
                context.startForegroundService(intent)
                true
            }.getOrElse { error ->
                ExportRepository.takeSingleJob(jobId)
                ExportRepository.setState(
                    ExportState.Failed(AppError.UnableToPrepareExport(error.message)),
                )
                false
            }
        }

        fun startBatch(context: Context, options: ExportOptions): Boolean {
            ExportRepository.setActiveBatchOptions(options)
            return runCatching {
                val intent = Intent(context, ExportForegroundService::class.java)
                    .setAction(ACTION_START_BATCH)
                context.startForegroundService(intent)
                true
            }.getOrElse { error ->
                ExportRepository.setBatchRunning(false)
                ExportRepository.setState(
                    ExportState.Failed(AppError.UnableToPrepareExport(error.message)),
                )
                false
            }
        }

        fun cancelPendingIfPreparing() {
            ExportRepository.clearPendingSingleJobs()
            ExportRepository.setState(ExportState.Cancelled)
        }
    }
}
