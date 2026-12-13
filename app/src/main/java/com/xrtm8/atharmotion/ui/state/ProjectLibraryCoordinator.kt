package com.xrtm8.atharmotion.ui.state

import com.xrtm8.atharmotion.di.PreferencesGateway
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.SavedProjectEntry
import com.xrtm8.atharmotion.model.VideoMetadata
import java.util.UUID

/**
 * Coordinates saved project library & custom preset persistence independently of Android ViewModel.
 */
class ProjectLibraryCoordinator(
    private val prefs: PreferencesGateway,
) {
    fun buildCustomPreset(rawName: String, opts: ExportOptions): CustomPreset? {
        val name = rawName.trim().take(24)
        if (name.isBlank()) return null
        return CustomPreset(
            id = UUID.randomUUID().toString(),
            name = name,
            deblockStrength = opts.deblockStrength,
            denoiseStrength = opts.denoiseStrength,
            detailStrength = opts.detailStrength,
            clarityStrength = opts.clarityStrength,
            vibranceStrength = opts.vibranceStrength,
            exposureStrength = opts.exposureStrength,
            warmthStrength = opts.warmthStrength,
            contrastStrength = opts.contrastStrength,
            shadowsStrength = opts.shadowsStrength,
            filmGrainStrength = opts.filmGrainStrength,
            opticalGlowStrength = opts.opticalGlowStrength,
            vignetteStrength = opts.vignetteStrength,
            glitchStrength = opts.glitchStrength,
            flutedGlassStrength = opts.flutedGlassStrength,
            splitToneWarmth = opts.splitToneWarmth,
        )
    }

    fun addCustomPreset(current: List<CustomPreset>, preset: CustomPreset): List<CustomPreset> {
        val next = (listOf(preset) + current).take(12)
        prefs.saveCustomPresets(next)
        return next
    }

    fun deleteCustomPreset(current: List<CustomPreset>, id: String): List<CustomPreset> {
        val next = current.filterNot { it.id == id }
        prefs.saveCustomPresets(next)
        return next
    }

    fun renameProject(current: List<SavedProjectEntry>, projectId: String, newTitle: String): List<SavedProjectEntry>? {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return null
        val updated = current.map { entry ->
            if (entry.id == projectId) entry.copy(title = trimmed, updatedAtMs = System.currentTimeMillis()) else entry
        }
        prefs.saveSavedProjects(updated)
        return updated
    }

    fun duplicateProject(current: List<SavedProjectEntry>, projectId: String, language: AppLanguage): List<SavedProjectEntry>? {
        val target = current.firstOrNull { it.id == projectId } ?: return null
        val suffix = if (language == AppLanguage.AR) " (نسخة)" else " (Copy)"
        val copyEntry = target.copy(
            id = UUID.randomUUID().toString(),
            title = "${target.title}$suffix",
            updatedAtMs = System.currentTimeMillis(),
        )
        val updated = (listOf(copyEntry) + current).take(24)
        prefs.saveSavedProjects(updated)
        return updated
    }

    fun deleteProject(current: List<SavedProjectEntry>, projectId: String): List<SavedProjectEntry> {
        val updated = current.filterNot { it.id == projectId }
        prefs.saveSavedProjects(updated)
        return updated
    }

    fun upsertProjectForSource(
        current: List<SavedProjectEntry>,
        activeProjectId: String?,
        source: VideoMetadata,
        options: ExportOptions,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<String, List<SavedProjectEntry>> {
        val existingEntry = activeProjectId?.let { id -> current.firstOrNull { it.id == id } }
            ?: current.firstOrNull { it.uriString == source.uriString }
        val entry = SavedProjectEntry(
            id = existingEntry?.id ?: UUID.randomUUID().toString(),
            title = existingEntry?.title ?: source.name,
            uriString = source.uriString,
            updatedAtMs = nowMs,
            postFormat = options.postFormat,
            preset = options.preset,
            textLayerCount = options.textLayers.size,
            isImageSource = source.isImageSource,
            optionsSnapshotJson = prefs.encodeOptionsSnapshot(options),
        )
        val remaining = if (existingEntry != null) {
            current.filterNot { it.id == existingEntry.id }
        } else {
            current
        }
        val updated = (listOf(entry) + remaining).take(24)
        prefs.saveSavedProjects(updated)
        return entry.id to updated
    }

    fun updateExistingProjectSnapshot(
        current: List<SavedProjectEntry>,
        activeProjectId: String?,
        source: VideoMetadata,
        options: ExportOptions,
        nowMs: Long = System.currentTimeMillis(),
    ): List<SavedProjectEntry> {
        val idx = activeProjectId?.let { aid -> current.indexOfFirst { it.id == aid } }
            ?.takeIf { it >= 0 }
            ?: current.indexOfFirst { it.uriString == source.uriString }
        if (idx < 0) return current
        val snapshot = prefs.encodeOptionsSnapshot(options)
        val updated = current.mapIndexed { i, entry ->
            if (i == idx) {
                entry.copy(
                    updatedAtMs = nowMs,
                    postFormat = options.postFormat,
                    preset = options.preset,
                    textLayerCount = options.textLayers.size,
                    isImageSource = source.isImageSource,
                    optionsSnapshotJson = snapshot,
                )
            } else {
                entry
            }
        }
        prefs.saveSavedProjects(updated)
        return updated
    }
}
