package com.xrtm8.atharmotion.ui.state

import com.xrtm8.atharmotion.engine.RecentExportItem
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.ui.StudioSheet

/**
 * Unified action contract for StudioScreen -> StudioViewModel dispatch.
 */
sealed interface StudioAction {
    data object NavigateHome : StudioAction
    data object ToggleTheme : StudioAction
    data object Undo : StudioAction
    data object Redo : StudioAction
    data object ToggleSafeZones : StudioAction
    data object ToggleSplitCompare : StudioAction
    data object ToggleSimulateCompression : StudioAction
    data object ToggleZoom : StudioAction
    data class SetShowResult(val show: Boolean) : StudioAction
    data class SelectDockTab(val tab: Int) : StudioAction
    data object CloseDrawer : StudioAction
    data class OpenSheet(val sheet: StudioSheet) : StudioAction
    data object DismissSheet : StudioAction
    data object DismissError : StudioAction
    data class UpdateOptions(val transform: (ExportOptions) -> ExportOptions) : StudioAction
    data class ApplyPreset(val preset: EnhancementPreset) : StudioAction
    data class ApplyCustomPreset(val custom: CustomPreset) : StudioAction
    data class SaveCustomPreset(val name: String) : StudioAction
    data class DeleteCustomPreset(val id: String) : StudioAction
    data object ResetFilters : StudioAction
    data object StartExport : StudioAction
    data object CancelExport : StudioAction
    data object ExportBundle : StudioAction
    data class SelectTextLayer(val id: String?) : StudioAction
    data class MoveTextLayer(val id: String, val normX: Float, val normY: Float) : StudioAction
    data object RotateFrame : StudioAction
    data object ClearAudioTrack : StudioAction
    data class SeekPreview(val positionMs: Long) : StudioAction
    data class SetImageDurationMs(val durationMs: Long) : StudioAction
    data class RemoveExtraClip(val index: Int) : StudioAction
    data object DetachAtharOverlay : StudioAction
    data class OpenRecent(val item: RecentExportItem) : StudioAction
    data class ShareRecent(val item: RecentExportItem) : StudioAction
}
