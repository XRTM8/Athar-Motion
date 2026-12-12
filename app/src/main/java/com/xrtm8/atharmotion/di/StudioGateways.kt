package com.xrtm8.atharmotion.di

import com.xrtm8.atharmotion.data.SavedProjectSession
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.SavedProjectEntry

interface PreferencesGateway {
    suspend fun preload()
    fun loadLanguage(): AppLanguage
    fun saveLanguage(language: AppLanguage)
    fun loadAmoledWhite(): Boolean
    fun saveAmoledWhite(enabled: Boolean)
    fun loadOptions(): ExportOptions
    fun saveOptions(options: ExportOptions)
    fun loadProjectSession(): SavedProjectSession?
    fun saveProjectSession(session: SavedProjectSession?)
    fun loadCustomPresets(): List<CustomPreset>
    fun saveCustomPresets(presets: List<CustomPreset>)
    fun loadSavedProjects(): List<SavedProjectEntry>
    fun saveSavedProjects(entries: List<SavedProjectEntry>)
    fun encodeOptionsSnapshot(options: ExportOptions): String
    fun decodeOptionsSnapshot(json: String?, fallback: ExportOptions): ExportOptions?
    fun lastUpdateCheckMs(): Long
}
