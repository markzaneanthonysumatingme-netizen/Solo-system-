package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.AlarmMeta
import com.example.data.repository.ClockPreferencesStore
import com.example.data.repository.ImportedSound
import com.example.data.repository.SoundCatalog
import com.example.data.repository.SoundCategory
import com.example.data.repository.SoundInteractionType
import com.example.data.repository.SoundPreferences
import com.example.data.repository.SoundPreferencesStore
import com.example.ui.components.SoundPickerDialog
import com.example.ui.theme.SystemTheme
import com.example.util.SoundImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PremiumSoundSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("system_sound_preferences_v2", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun catalogHas31UniqueBuiltInSoundsWithExpectedCategoryCounts() {
        val all = SoundCatalog.builtInSounds
        assertEquals(31, all.size)
        assertEquals(31, all.map { it.id }.toSet().size)
        assertEquals(8, SoundCatalog.byCategory(SoundCategory.UI_CLICK).size)
        assertEquals(5, SoundCatalog.byCategory(SoundCategory.NAVIGATION).size)
        assertEquals(5, SoundCatalog.byCategory(SoundCategory.CONFIRMATION).size)
        assertEquals(3, SoundCatalog.byCategory(SoundCategory.ERROR).size)
        assertEquals(10, SoundCatalog.byCategory(SoundCategory.ALARM).size)
        assertEquals(21, SoundCatalog.uiSounds.size)
        assertEquals(10, SoundCatalog.alarmSounds.size)
    }

    @Test
    fun allBuiltInRawAudioResourcesAreValidNonEmptyWavFiles() {
        val resources = context.resources
        SoundCatalog.builtInSounds.forEach { sound ->
            val bytes = resources.openRawResource(sound.rawResId).use { input ->
                val out = ByteArrayOutputStream()
                input.copyTo(out)
                out.toByteArray()
            }
            assertTrue("${sound.id} WAV too small (${bytes.size})", bytes.size > 1000)
            assertTrue("${sound.id} missing RIFF/WAVE header", SoundImporter.hasValidHeaderBytes(bytes, bytes.size, "wav"))
            // Check sample rate = 44100 (LE uint32 at offset 24) and mono PCM header
            val sampleRate = (bytes[24].toInt() and 0xFF) or
                ((bytes[25].toInt() and 0xFF) shl 8) or
                ((bytes[26].toInt() and 0xFF) shl 16) or
                ((bytes[27].toInt() and 0xFF) shl 24)
            assertEquals("${sound.id} unexpected sample rate", 44100, sampleRate)
        }
    }

    @Test
    fun all21InteractionTypesDefaultToValidBuiltInUiSounds() {
        assertEquals(21, SoundInteractionType.entries.size)
        SoundInteractionType.entries.forEach { type ->
            val sound = SoundCatalog.findById(type.defaultSoundId)
            assertNotNull("Missing default sound for ${type.name}: ${type.defaultSoundId}", sound)
            assertFalse("${type.name} should not default to an alarm sound", sound!!.isAlarm)
        }
    }

    @Test
    fun soundPreferencesPersistAcrossReloadAndKeepAlarmsIndependent() {
        val store1 = SoundPreferencesStore(context)
        store1.updateMasterUiSoundsEnabled(false)
        store1.updateUiVolume(0.0f)
        store1.updateAlarmVolume(0.95f)
        store1.updateDefaultAlarmSound("alarm_soft_piano")
        store1.setInteractionSound(SoundInteractionType.SAVE, "conf_crystal_confirmation")
        store1.setInteractionVolume(SoundInteractionType.SAVE, 0.42f)
        store1.setInteractionEnabled(SoundInteractionType.DELETE, false)

        val imported = ImportedSound(
            id = "custom_1",
            displayName = "My Click",
            filePath = "/tmp/my_click.wav",
            extension = "wav",
            fileSizeBytes = 2048L,
            durationMs = 180
        )
        store1.addImportedSound(imported)

        // Reload in a brand new store instance
        val store2 = SoundPreferencesStore(context)
        val prefs = store2.preferences.value
        assertFalse(prefs.masterUiSoundsEnabled)
        assertEquals(0.0f, prefs.uiVolume, 0.001f)
        // Alarm volume and sound remain completely independent of UI mute/volume
        assertEquals(0.95f, prefs.alarmVolume, 0.001f)
        assertEquals("alarm_soft_piano", prefs.defaultAlarmSoundId)
        assertEquals("conf_crystal_confirmation", prefs.soundIdFor(SoundInteractionType.SAVE))
        assertEquals(0.42f, prefs.volumeFor(SoundInteractionType.SAVE), 0.001f)
        assertFalse(prefs.isInteractionEnabled(SoundInteractionType.DELETE))
        assertEquals(1, prefs.importedSounds.size)
        assertEquals("My Click", SoundCatalog.resolveLabel(imported.soundRefId, prefs.importedSounds))

        // Restore defaults keeps imported files
        store2.restoreDefaults(keepImportedFiles = true)
        val reset = store2.preferences.value
        assertTrue(reset.masterUiSoundsEnabled)
        assertEquals(SoundPreferences.DEFAULT_ALARM_SOUND_ID, reset.defaultAlarmSoundId)
        assertEquals(1, reset.importedSounds.size)

        // Removing imported sound clears references safely
        store2.setInteractionSound(SoundInteractionType.BUTTON, imported.soundRefId)
        assertNotNull(store2.removeImportedSound(imported.id))
        assertEquals(SoundInteractionType.BUTTON.defaultSoundId, store2.preferences.value.soundIdFor(SoundInteractionType.BUTTON))
    }

    @Test
    fun soundImporterValidatesExtensionsAndHeaders() {
        assertEquals("mp3", SoundImporter.detectExtension("tone.mp3", ""))
        assertEquals("wav", SoundImporter.detectExtension("tone.WAV", ""))
        assertEquals("ogg", SoundImporter.detectExtension("tone", "application/ogg"))
        assertNull(SoundImporter.detectExtension("script.txt", "text/plain"))

        val validWav = ByteArray(16).apply {
            "RIFF".toByteArray().copyInto(this, 0)
            "WAVE".toByteArray().copyInto(this, 8)
        }
        val validOgg = ByteArray(16).apply { "OggS".toByteArray().copyInto(this, 0) }
        val validMp3Id3 = ByteArray(16).apply { "ID3\u0003".toByteArray().copyInto(this, 0) }
        val validMp3Sync = ByteArray(16).apply { this[0] = 0xFF.toByte(); this[1] = 0xFB.toByte() }
        val garbage = ByteArray(16) { 0x41 }

        assertTrue(SoundImporter.hasValidHeaderBytes(validWav, validWav.size, "wav"))
        assertTrue(SoundImporter.hasValidHeaderBytes(validOgg, validOgg.size, "ogg"))
        assertTrue(SoundImporter.hasValidHeaderBytes(validMp3Id3, validMp3Id3.size, "mp3"))
        assertTrue(SoundImporter.hasValidHeaderBytes(validMp3Sync, validMp3Sync.size, "mp3"))

        assertFalse(SoundImporter.hasValidHeaderBytes(garbage, garbage.size, "wav"))
        assertFalse(SoundImporter.hasValidHeaderBytes(garbage, garbage.size, "ogg"))
        assertFalse(SoundImporter.hasValidHeaderBytes(garbage, garbage.size, "mp3"))
    }

    @Test
    fun clockStorePersistsAlarmSoundIdAndVolume() {
        val clockStore = ClockPreferencesStore(context)
        val meta = AlarmMeta(
            snoozeMinutes = 15,
            soundId = "alarm_bell",
            volume = 0.72f
        )
        clockStore.saveAlarmMeta(42L, meta)

        val reloaded = ClockPreferencesStore(context).getAlarmMeta(42L)
        assertEquals(15, reloaded.snoozeMinutes)
        assertEquals("alarm_bell", reloaded.soundId)
        assertEquals(0.72f, reloaded.volume, 0.001f)
    }

    @Test
    fun legacyAlarmToneMappingReturnsValidBuiltInAlarmIds() {
        assertEquals("alarm_gentle_morning", SoundCatalog.mapLegacyAlarmToneId("SYSTEM_CHIME"))
        assertEquals("alarm_bell", SoundCatalog.mapLegacyAlarmToneId("SOFT_BELL"))
        assertEquals("alarm_gradual_wakeup", SoundCatalog.mapLegacyAlarmToneId("RISE_TONE"))
        assertEquals(SoundPreferences.DEVICE_ALARM_SOUND_ID, SoundCatalog.mapLegacyAlarmToneId("DEVICE_ALARM"))
        assertEquals("alarm_water", SoundCatalog.mapLegacyAlarmToneId("alarm_water"))
        assertEquals(SoundPreferences.DEFAULT_ALARM_SOUND_ID, SoundCatalog.mapLegacyAlarmToneId("unknown_tone"))
    }

    @Test
    fun soundPickerPreviewNeverAutoSelectsAndStopWorks() {
        var previewedId: String? = null
        var stoppedCount = 0
        var selectedId: String? = null

        composeTestRule.setContent {
            SystemTheme {
                SoundPickerDialog(
                    title = "Select Alarm Sound",
                    subtitle = "Preview first, then select",
                    selectedSoundId = "alarm_gentle_morning",
                    previewingSoundId = "alarm_gentle_morning",
                    importedSounds = emptyList(),
                    alarmMode = true,
                    onPreview = { previewedId = it },
                    onStopPreview = { stoppedCount++ },
                    onSelect = { selectedId = it },
                    onDismiss = {}
                )
            }
        }

        // Preview on Classic Digital Alarm must NOT select it
        composeTestRule.onNodeWithTag("picker_alarm_classic_digital_play")
            .assertIsDisplayed()
            .performClick()
        assertEquals("alarm_classic_digital", previewedId)
        assertNull("Preview must never auto-select a sound", selectedId)

        // Stop on currently playing alarm_gentle_morning calls onStopPreview
        composeTestRule.onNodeWithTag("picker_alarm_gentle_morning_stop")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, stoppedCount)
        assertNull(selectedId)

        // Explicit Select applies the chosen sound
        composeTestRule.onNodeWithTag("picker_alarm_classic_digital_select")
            .assertIsDisplayed()
            .performClick()
        assertEquals("alarm_classic_digital", selectedId)
    }

    @Test
    fun singleUiSoundModeOverridesAllInteractionsWhilePreservingIndividualChoices() {
        val store = SoundPreferencesStore(context)
        store.setInteractionSound(SoundInteractionType.SAVE, "conf_gentle_chime")
        store.setSingleUiSound("ui_glass_tap", enableSingleMode = true)

        val reloaded = SoundPreferencesStore(context).preferences.value
        assertTrue(reloaded.singleUiSoundMode)
        assertEquals("ui_glass_tap", reloaded.singleUiSoundId)
        SoundInteractionType.entries.forEach { type ->
            assertEquals("ui_glass_tap", reloaded.effectiveSoundIdFor(type))
        }
        // Per-interaction custom selection is preserved when toggling back off
        assertEquals("conf_gentle_chime", reloaded.soundIdFor(SoundInteractionType.SAVE))

        val imp = ImportedSound("u1", "Tap", "/tmp/tap.wav", "wav", 1024L, 120)
        store.addImportedSound(imp)
        store.setSingleUiSound(imp.soundRefId, enableSingleMode = true)
        assertEquals(imp.soundRefId, store.preferences.value.singleUiSoundId)

        // Removing imported sound safely restores default single UI sound
        store.removeImportedSound(imp.id)
        assertEquals(SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID, store.preferences.value.singleUiSoundId)
    }
}
