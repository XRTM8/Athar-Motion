package com.xrtm8.atharmotion

import com.xrtm8.atharmotion.data.OptionsJsonCodec
import com.xrtm8.atharmotion.data.SavedProjectSession
import com.xrtm8.atharmotion.di.PreferencesGateway
import com.xrtm8.atharmotion.model.AppLanguage
import com.xrtm8.atharmotion.model.AtmosphereMask
import com.xrtm8.atharmotion.model.CustomPreset
import com.xrtm8.atharmotion.model.DeviceCapabilities
import com.xrtm8.atharmotion.model.EnhancementPreset
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlanCalculator
import com.xrtm8.atharmotion.model.KenBurnsMode
import com.xrtm8.atharmotion.model.OutputResolution
import com.xrtm8.atharmotion.model.PlatformPreset
import com.xrtm8.atharmotion.model.PostFormat
import com.xrtm8.atharmotion.model.ProceduralPattern
import com.xrtm8.atharmotion.model.SavedProjectEntry
import com.xrtm8.atharmotion.model.VideoCodecChoice
import com.xrtm8.atharmotion.model.VideoMetadata
import com.xrtm8.atharmotion.ui.state.ProjectLibraryCoordinator
import com.xrtm8.atharmotion.ui.state.UndoHistoryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePreferencesGateway : PreferencesGateway {
    var savedProjects: List<SavedProjectEntry> = emptyList()
    var savedPresets: List<CustomPreset> = emptyList()
    override suspend fun preload() = Unit
    override fun loadLanguage() = AppLanguage.AR
    override fun saveLanguage(language: AppLanguage) = Unit
    override fun loadAmoledWhite() = false
    override fun saveAmoledWhite(enabled: Boolean) = Unit
    override fun loadOptions() = ExportOptions()
    override fun saveOptions(options: ExportOptions) = Unit
    override fun loadProjectSession(): SavedProjectSession? = null
    override fun saveProjectSession(session: SavedProjectSession?) = Unit
    override fun loadCustomPresets() = savedPresets
    override fun saveCustomPresets(presets: List<CustomPreset>) { savedPresets = presets }
    override fun loadSavedProjects() = savedProjects
    override fun saveSavedProjects(entries: List<SavedProjectEntry>) { savedProjects = entries }
    override fun encodeOptionsSnapshot(options: ExportOptions) = OptionsJsonCodec.encode(options)
    override fun decodeOptionsSnapshot(json: String?, fallback: ExportOptions) = OptionsJsonCodec.decode(json, fallback)
    override fun lastUpdateCheckMs() = 0L
}

class OverhaulArchitectureTest {

    @Test
    fun undoHistoryManagerRespectsCapacityAndClearsRedoOnNewEdit() {
        val history = UndoHistoryManager<Int>(maxEntries = 3)
        history.record(1)
        history.record(2)
        history.record(3)
        history.record(4) // evicts 1
        assertEquals(4, history.undo(5))
        assertEquals(3, history.undo(4))
        assertEquals(2, history.undo(3))
        assertNull(history.undo(2)) // 1 was evicted
        assertEquals(3, history.redo(2))
        history.record(99) // clears redo
        assertFalse(history.canRedo)
    }

    @Test
    fun optionsJsonCodecPreservesThreeWayColorAndMotion() {
        val opts = ExportOptions(
            shadowWarmth = 0.42f,
            midtoneTint = -0.25f,
            highlightWarmth = 0.33f,
            kenBurnsMode = KenBurnsMode.ZOOM_IN,
            atmosphereMask = AtmosphereMask.OLIVE,
            proceduralPattern = ProceduralPattern.ISLAMIC_STAR,
        )
        val encoded = OptionsJsonCodec.encode(opts)
        val decoded = OptionsJsonCodec.decode(encoded, ExportOptions())
        assertNotNull(decoded)
        assertEquals(0.42f, decoded!!.shadowWarmth, 0.001f)
        assertEquals(-0.25f, decoded.midtoneTint, 0.001f)
        assertEquals(0.33f, decoded.highlightWarmth, 0.001f)
        assertEquals(KenBurnsMode.ZOOM_IN, decoded.kenBurnsMode)
        assertEquals(AtmosphereMask.OLIVE, decoded.atmosphereMask)
        assertEquals(ProceduralPattern.ISLAMIC_STAR, decoded.proceduralPattern)
    }

    @Test
    fun projectLibraryCoordinatorPreservesDuplicatesAndRejectsBlankRename() {
        val fakePrefs = FakePreferencesGateway()
        val coordinator = ProjectLibraryCoordinator(fakePrefs)
        val meta = VideoMetadata("content://vid/1", "clip.mp4", 1080, 1920, 1080, 1920, 5000L, 30.0, "video/mp4", true, false, 1_000_000L)
        val (id1, list1) = coordinator.upsertProjectForSource(emptyList(), null, meta, ExportOptions())
        val list2 = coordinator.duplicateProject(list1, id1, AppLanguage.EN)!!
        assertEquals(2, list2.size)
        assertNull(coordinator.renameProject(list2, id1, "   "))
        val list3 = coordinator.renameProject(list2, id1, "My Cut")!!
        assertEquals("My Cut", list3.first { it.id == id1 }.title)
        assertTrue(list3.any { it.id != id1 && it.title.contains("(Copy)") })
    }

    @Test
    fun exportPlanCaps4kSourceOnInstagramAndForcesHevcForHdr() {
        val hdr4k = VideoMetadata("content://vid/4k", "hdr.mp4", 2160, 3840, 2160, 3840, 5000L, 30.0, "video/hevc", true, true, 5_000_000L)
        val caps = DeviceCapabilities(supports1080pH264 = true, supports1080pHevc = true, supports4kH264 = true, supports4kHevc = true)
        val opts = ExportOptions(
            platform = PlatformPreset.INSTAGRAM,
            postFormat = PostFormat.REEL,
            resolution = OutputResolution.SOURCE,
            codec = VideoCodecChoice.H264,
            keepHdr = true,
        )
        val plan = ExportPlanCalculator.buildPlan(hdr4k, opts, caps).getOrThrow()
        assertEquals(1080, plan.targetWidth)
        assertTrue(plan.useHevc)
    }
}
