package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.SoundPool
import android.net.Uri
import android.os.Build
import com.example.data.model.AlarmTone
import com.example.data.model.UserProfileEntity
import com.example.data.repository.ImportedSound
import com.example.data.repository.SoundCatalog
import com.example.data.repository.SoundInteractionType
import com.example.data.repository.SoundPreferences
import com.example.data.repository.SoundPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Legacy sound effect names kept for backward compatibility across existing screens;
 * internally routed through the new premium SoundPool / WAV interaction engine.
 */
enum class SoundEffect {
    TAP, COMPLETE, ERROR, ALARM, REST_DONE, BEDTIME, SLEEP_START, SLEEP_COMPLETE
}

enum class MusicMood(val label: String, val chordRoots: List<Double>) {
    CALM("Calm Atmosphere", listOf(146.83, 130.81, 116.54, 130.81)),
    FOCUS("Focus Ambient", listOf(130.81, 164.81, 146.83, 110.00)),
    SOFT("Soft Warmth", listOf(174.61, 146.83, 196.00, 130.81));

    companion object {
        fun fromName(name: String): MusicMood = entries.firstOrNull { it.name == name } ?: CALM
    }
}

/**
 * Centralized, offline-first premium audio engine for System.
 *
 * - Short UI interaction sounds play instantaneously via [SoundPool] with rate limiting
 *   so rapid interactions never clip, distort, or pile up.
 * - Previews play via [MediaPlayer] (or [Ringtone] for device default alarms) and expose
 *   [previewingSoundId] so Play / Stop controls stay accurate and previews stop on exit.
 * - Alarm audio uses USAGE_ALARM and is strictly independent of UI sound toggles and UI volume.
 *   While an alarm is actively ringing ([isAlarmRinging]), UI sounds are suppressed.
 */
object SoundManager {

    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var appContext: Context? = null
    @Volatile private var soundPool: SoundPool? = null
    private val loadedBuiltInIds = ConcurrentHashMap<String, Int>()
    private val loadedImportedPaths = ConcurrentHashMap<String, Int>()
    private val loadedSampleReady = ConcurrentHashMap<Int, Boolean>()
    private val lastPlayedByType = ConcurrentHashMap<String, Long>()

    @Volatile private var soundPrefs: SoundPreferences = SoundPreferences()
    @Volatile private var musicEnabled = false
    @Volatile private var legacyMuted = false
    @Volatile private var legacyMasterVolume = 0.8f
    @Volatile private var musicVolume = 0.4f
    @Volatile private var currentMood = MusicMood.CALM

    @Volatile private var isAlarmRinging = false
    @Volatile private var activeAlarmPlayer: MediaPlayer? = null
    @Volatile private var activeAlarmRingtone: Ringtone? = null
    @Volatile private var previewPlayer: MediaPlayer? = null
    @Volatile private var previewRingtone: Ringtone? = null

    private val _previewingSoundId = MutableStateFlow<String?>(null)
    val previewingSoundId: StateFlow<String?> = _previewingSoundId.asStateFlow()

    private var musicJob: Job? = null
    private var musicTrack: AudioTrack? = null

    /** Initializes SoundPool and loads all built-in UI audio assets for zero-latency playback. */
    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        soundPrefs = SoundPreferencesStore.loadPreferences(ctx)
        ensureSoundPool(ctx)
    }

    private fun ensureSoundPool(context: Context): SoundPool? {
        soundPool?.let { return it }
        return synchronized(this) {
            soundPool?.let { return it }
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(3)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedSampleReady[sampleId] = true
                    }
                }
                soundPool = pool
                // Preload all 21 short UI / Nav / Confirm / Error WAV files asynchronously on IO
                scope.launch {
                    SoundCatalog.uiSounds.forEach { sound ->
                        if (!loadedBuiltInIds.containsKey(sound.id)) {
                            runCatching {
                                val sid = pool.load(context, sound.rawResId, 1)
                                if (sid > 0) loadedBuiltInIds[sound.id] = sid
                            }
                        }
                    }
                }
                pool
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun applySoundPreferences(prefs: SoundPreferences) {
        soundPrefs = prefs
        val ctx = appContext ?: return
        // Preload any newly imported short UI sounds so they feel crisp
        val pool = ensureSoundPool(ctx) ?: return
        scope.launch {
            prefs.importedSounds.forEach { imported ->
                if (imported.durationMs in 1..2000 && !loadedImportedPaths.containsKey(imported.filePath)) {
                    val file = File(imported.filePath)
                    if (file.exists()) {
                        runCatching {
                            val sid = pool.load(file.absolutePath, 1)
                            if (sid > 0) loadedImportedPaths[imported.filePath] = sid
                        }
                    }
                }
            }
        }
    }

    fun evictImportedSample(filePath: String) {
        val pool = soundPool
        val sid = loadedImportedPaths.remove(filePath)
        if (sid != null) {
            loadedSampleReady.remove(sid)
            runCatching { pool?.unload(sid) }
        }
    }

    fun applySettings(profile: UserProfileEntity) {
        legacyMuted = profile.isMuted
        legacyMasterVolume = profile.masterVolume.coerceIn(0f, 1f)
        musicVolume = profile.musicVolume.coerceIn(0f, 1f)
        val newMood = MusicMood.fromName(profile.musicMood)
        val moodChanged = newMood != currentMood
        currentMood = newMood
        val shouldPlayMusic = profile.musicEnabled && !legacyMuted && legacyMasterVolume * musicVolume > 0.01f
        musicEnabled = profile.musicEnabled
        if (shouldPlayMusic && (musicJob?.isActive != true || moodChanged)) {
            startAmbientMusic()
        } else if (!shouldPlayMusic) {
            stopAmbientMusic()
        }
    }

    /** Plays the user's selected sound for a specific UI interaction (independent of alarms). */
    fun playInteraction(type: SoundInteractionType) {
        if (isAlarmRinging) return // Never interrupt an active alarm
        val prefs = soundPrefs
        if (!prefs.masterUiSoundsEnabled) return

        val now = System.currentTimeMillis()
        if (prefs.singleUiSoundMode) {
            val volume = prefs.uiVolume.coerceIn(0f, 1f)
            if (volume <= 0.01f) return
            val prev = lastPlayedByType[SINGLE_UI_KEY] ?: 0L
            if (now - prev < 50L) return
            lastPlayedByType[SINGLE_UI_KEY] = now
            playShortSound(prefs.effectiveSoundIdFor(type), volume)
            return
        }

        if (!prefs.isInteractionEnabled(type)) return

        val volume = (prefs.uiVolume * prefs.volumeFor(type)).coerceIn(0f, 1f)
        if (volume <= 0.01f) return

        val minIntervalMs = when (type) {
            SoundInteractionType.CLOCK_TIME, SoundInteractionType.CALENDAR_DATE -> 55L
            SoundInteractionType.BUTTON, SoundInteractionType.SELECT_OPTION,
            SoundInteractionType.TOGGLE, SoundInteractionType.CHECKBOX -> 50L
            else -> 65L
        }
        val prev = lastPlayedByType[type.id] ?: 0L
        if (now - prev < minIntervalMs) return
        lastPlayedByType[type.id] = now

        val soundId = prefs.soundIdFor(type)
        playShortSound(soundId, volume)
    }

    private const val SINGLE_UI_KEY = "__SINGLE_UI__"

    private fun playShortSound(soundId: String, volume: Float) {
        val ctx = appContext ?: return
        val pool = ensureSoundPool(ctx)

        if (ImportedSound.isImportedRef(soundId)) {
            val imported = soundPrefs.findImported(soundId) ?: return
            val file = File(imported.filePath)
            if (!file.exists()) return
            val cached = loadedImportedPaths[file.absolutePath]
            if (pool != null && cached != null && loadedSampleReady[cached] == true) {
                runCatching { pool.play(cached, volume, volume, 1, 0, 1.0f) }
                return
            }
            // Fallback for longer imported files or first-play before SoundPool finishes decoding
            playOneShotMediaPlayer(file.absolutePath, volume, useAlarmUsage = false)
            if (pool != null && imported.durationMs in 1..2000 && cached == null) {
                scope.launch {
                    runCatching {
                        val sid = pool.load(file.absolutePath, 1)
                        if (sid > 0) loadedImportedPaths[file.absolutePath] = sid
                    }
                }
            }
            return
        }

        val builtIn = SoundCatalog.findById(soundId) ?: return
        val sid = loadedBuiltInIds[builtIn.id]
        if (pool != null && sid != null && loadedSampleReady[sid] == true) {
            runCatching { pool.play(sid, volume, volume, 1, 0, 1.0f) }
            return
        }

        // First-frame fallback before async preload finishes
        if (pool != null && sid == null) {
            scope.launch {
                runCatching {
                    val loaded = pool.load(ctx, builtIn.rawResId, 1)
                    if (loaded > 0) loadedBuiltInIds[builtIn.id] = loaded
                }
            }
        }
        playRawOneShot(ctx, builtIn.rawResId, volume, useAlarmUsage = false)
    }

    /** Legacy SoundEffect routing so existing callers seamlessly use the new premium WAV library. */
    fun playSfx(effect: SoundEffect) {
        when (effect) {
            SoundEffect.TAP -> playInteraction(SoundInteractionType.BUTTON)
            SoundEffect.COMPLETE -> playInteraction(SoundInteractionType.SUCCESS)
            SoundEffect.ERROR -> playInteraction(SoundInteractionType.ERROR)
            SoundEffect.REST_DONE -> playInteraction(SoundInteractionType.SUCCESS)
            SoundEffect.BEDTIME -> playInteraction(SoundInteractionType.MENU_OPEN)
            SoundEffect.SLEEP_START -> playInteraction(SoundInteractionType.TIMER_START)
            SoundEffect.SLEEP_COMPLETE -> playInteraction(SoundInteractionType.COMPLETE_HABIT)
            SoundEffect.ALARM -> {
                val ctx = appContext ?: return
                playPreview(ctx, soundPrefs.defaultAlarmSoundId)
            }
        }
    }

    /**
     * Previews ANY sound (built-in UI, built-in Alarm, Phone Default Alarm, or Imported file).
     * Never modifies or selects any user preference. Stops any prior preview before starting.
     */
    fun playPreview(
        context: Context,
        soundId: String,
        volumeOverride: Float? = null,
        customUriString: String = ""
    ) {
        val ctx = context.applicationContext
        stopPreview()
        val builtIn = SoundCatalog.findById(soundId)
        val isAlarmPreview = builtIn?.isAlarm == true ||
            soundId == SoundPreferences.DEVICE_ALARM_SOUND_ID ||
            customUriString.isNotBlank()
        val vol = (volumeOverride ?: soundPrefs.previewVolume).coerceIn(0.1f, 1.0f)

        _previewingSoundId.value = soundId

        if (customUriString.isNotBlank()) {
            if (playPreviewRingtoneUri(ctx, Uri.parse(customUriString), vol)) return
        }

        if (soundId == SoundPreferences.DEVICE_ALARM_SOUND_ID) {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            if (uri != null && playPreviewRingtoneUri(ctx, uri, vol)) return
            _previewingSoundId.value = null
            return
        }

        if (ImportedSound.isImportedRef(soundId)) {
            val imported = soundPrefs.findImported(soundId)
                ?: SoundPreferencesStore.loadPreferences(ctx).findImported(soundId)
            val path = imported?.filePath
            if (path.isNullOrBlank() || !File(path).exists()) {
                _previewingSoundId.value = null
                return
            }
            playPreviewFromPath(path, vol, useAlarmUsage = false, trackId = soundId)
            return
        }

        if (builtIn != null) {
            playPreviewFromRaw(ctx, builtIn.rawResId, vol, useAlarmUsage = isAlarmPreview, trackId = soundId)
            return
        }

        _previewingSoundId.value = null
    }

    fun stopPreview() {
        try {
            previewPlayer?.stop()
        } catch (_: Throwable) {}
        try {
            previewPlayer?.release()
        } catch (_: Throwable) {}
        previewPlayer = null
        try {
            previewRingtone?.stop()
        } catch (_: Throwable) {}
        previewRingtone = null
        _previewingSoundId.value = null
    }

    private fun playPreviewFromRaw(
        context: Context,
        rawResId: Int,
        volume: Float,
        useAlarmUsage: Boolean,
        trackId: String
    ) {
        try {
            val afd = context.resources.openRawResourceFd(rawResId) ?: run {
                _previewingSoundId.value = null
                return
            }
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(if (useAlarmUsage) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            afd.use {
                mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            mp.setVolume(volume, volume)
            mp.setOnCompletionListener { finished ->
                runCatching { finished.release() }
                if (previewPlayer === finished) {
                    previewPlayer = null
                    if (_previewingSoundId.value == trackId) _previewingSoundId.value = null
                }
            }
            mp.setOnErrorListener { failed, _, _ ->
                runCatching { failed.release() }
                if (previewPlayer === failed) {
                    previewPlayer = null
                    if (_previewingSoundId.value == trackId) _previewingSoundId.value = null
                }
                true
            }
            mp.prepare()
            previewPlayer = mp
            mp.start()
        } catch (_: Throwable) {
            if (_previewingSoundId.value == trackId) _previewingSoundId.value = null
        }
    }

    private fun playPreviewFromPath(
        filePath: String,
        volume: Float,
        useAlarmUsage: Boolean,
        trackId: String
    ) {
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(if (useAlarmUsage) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(filePath)
            mp.setVolume(volume, volume)
            mp.setOnCompletionListener { finished ->
                runCatching { finished.release() }
                if (previewPlayer === finished) {
                    previewPlayer = null
                    if (_previewingSoundId.value == trackId) _previewingSoundId.value = null
                }
            }
            mp.setOnErrorListener { failed, _, _ ->
                runCatching { failed.release() }
                if (previewPlayer === failed) {
                    previewPlayer = null
                    if (_previewingSoundId.value == trackId) _previewingSoundId.value = null
                }
                true
            }
            mp.prepare()
            previewPlayer = mp
            mp.start()
        } catch (_: Throwable) {
            if (_previewingSoundId.value == trackId) _previewingSoundId.value = null
        }
    }

    private fun playPreviewRingtoneUri(context: Context, uri: Uri, volume: Float): Boolean {
        return try {
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = false
                ringtone.volume = volume.coerceIn(0.1f, 1.0f)
            }
            previewRingtone = ringtone
            ringtone.play()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun playRawOneShot(context: Context, rawResId: Int, volume: Float, useAlarmUsage: Boolean) {
        scope.launch {
            try {
                val afd = context.resources.openRawResourceFd(rawResId) ?: return@launch
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (useAlarmUsage) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                afd.use {
                    mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                mp.setVolume(volume, volume)
                mp.setOnCompletionListener { runCatching { it.release() } }
                mp.setOnErrorListener { failed, _, _ -> runCatching { failed.release() }; true }
                mp.prepare()
                mp.start()
            } catch (_: Throwable) {}
        }
    }

    private fun playOneShotMediaPlayer(filePath: String, volume: Float, useAlarmUsage: Boolean) {
        scope.launch {
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (useAlarmUsage) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                mp.setDataSource(filePath)
                mp.setVolume(volume, volume)
                mp.setOnCompletionListener { runCatching { it.release() } }
                mp.setOnErrorListener { failed, _, _ -> runCatching { failed.release() }; true }
                mp.prepare()
                mp.start()
            } catch (_: Throwable) {}
        }
    }

    /** Backward-compatible preview helper for legacy AlarmTone callers. */
    fun playAlarmPreview(context: Context, tone: AlarmTone, customSoundUri: String = "") {
        val mapped = SoundCatalog.mapLegacyAlarmToneId(tone.id)
        playPreview(context, mapped, volumeOverride = soundPrefs.alarmVolume, customUriString = customSoundUri)
    }

    fun playDeviceAlarm(context: Context) {
        playPreview(context, SoundPreferences.DEVICE_ALARM_SOUND_ID, volumeOverride = soundPrefs.alarmVolume)
    }

    /**
     * Looping alarm playback strictly independent of UI sound toggle & UI volume.
     * Supports built-in res/raw alarms, locally imported MP3/WAV/OGG files, and device URIs.
     */
    fun playLoopingAlarm(
        context: Context,
        tone: AlarmTone,
        volume: Float = -1f,
        customSoundUri: String = "",
        soundIdOverride: String = ""
    ) {
        stopLoopingAlarm()
        stopPreview()
        stopAmbientMusic()

        val ctx = context.applicationContext
        val prefs = SoundPreferencesStore.loadPreferences(ctx)
        val effectiveVol = (if (volume > 0f) volume else prefs.alarmVolume).coerceIn(0.15f, 1.0f)
        val effectiveSoundId = soundIdOverride.ifBlank {
            if (tone == AlarmTone.DEVICE_ALARM) SoundPreferences.DEVICE_ALARM_SOUND_ID
            else SoundCatalog.mapLegacyAlarmToneId(tone.id)
        }

        isAlarmRinging = true

        // 1. Custom system ringtone picker URI
        if (customSoundUri.isNotBlank()) {
            if (startLoopingRingtoneUri(ctx, Uri.parse(customSoundUri), effectiveVol)) return
        }

        // 2. Imported local audio file
        if (ImportedSound.isImportedRef(effectiveSoundId)) {
            val imported = prefs.findImported(effectiveSoundId)
            val path = imported?.filePath
            if (!path.isNullOrBlank() && File(path).exists()) {
                if (startLoopingFile(path, effectiveVol)) return
            }
        }

        // 3. Phone Default Alarm
        if (effectiveSoundId == SoundPreferences.DEVICE_ALARM_SOUND_ID) {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            if (uri != null && startLoopingRingtoneUri(ctx, uri, effectiveVol)) return
        }

        // 4. Built-in bundled WAV alarm (or safe fallback to Gentle Morning)
        val builtIn = SoundCatalog.findById(effectiveSoundId)?.takeIf { it.isAlarm }
            ?: SoundCatalog.findById(prefs.defaultAlarmSoundId)?.takeIf { it.isAlarm }
            ?: SoundCatalog.alarmSounds.first()

        if (!startLoopingRaw(ctx, builtIn.rawResId, effectiveVol)) {
            // Final fallback to device default alarm if raw playback somehow fails
            val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            if (fallbackUri != null) {
                startLoopingRingtoneUri(ctx, fallbackUri, effectiveVol)
            }
        }
    }

    private fun startLoopingRaw(context: Context, rawResId: Int, volume: Float): Boolean {
        return try {
            val afd = context.resources.openRawResourceFd(rawResId) ?: return false
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            afd.use {
                mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            mp.isLooping = true
            mp.setVolume(volume, volume)
            mp.setOnErrorListener { failed, _, _ ->
                runCatching { failed.release() }
                if (activeAlarmPlayer === failed) activeAlarmPlayer = null
                true
            }
            mp.prepare()
            activeAlarmPlayer = mp
            mp.start()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun startLoopingFile(filePath: String, volume: Float): Boolean {
        return try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(filePath)
            mp.isLooping = true
            mp.setVolume(volume, volume)
            mp.setOnErrorListener { failed, _, _ ->
                runCatching { failed.release() }
                if (activeAlarmPlayer === failed) activeAlarmPlayer = null
                true
            }
            mp.prepare()
            activeAlarmPlayer = mp
            mp.start()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun startLoopingRingtoneUri(context: Context, uri: Uri, volume: Float): Boolean {
        return try {
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
                ringtone.volume = volume.coerceIn(0.15f, 1.0f)
            }
            activeAlarmRingtone = ringtone
            ringtone.play()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun stopLoopingAlarm() {
        isAlarmRinging = false
        try {
            activeAlarmPlayer?.stop()
        } catch (_: Throwable) {}
        try {
            activeAlarmPlayer?.release()
        } catch (_: Throwable) {}
        activeAlarmPlayer = null
        stopActiveAlarmSound()
    }

    fun stopActiveAlarmSound() {
        try {
            activeAlarmRingtone?.stop()
        } catch (_: Throwable) {}
        activeAlarmRingtone = null
        stopPreview()
    }

    fun startAmbientMusic() {
        stopAmbientMusic()
        if (!musicEnabled || legacyMuted || isAlarmRinging) return
        val mood = currentMood
        musicJob = scope.launch {
            try {
                val chunkSamples = SAMPLE_RATE / 4
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, chunkSamples * 2 * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                musicTrack = track
                track.play()

                val pcm = ShortArray(chunkSamples)
                val chordDurationSec = 7.5
                var sampleIndex = 0L

                while (isActive && musicEnabled && !legacyMuted && !isAlarmRinging) {
                    val gain = (legacyMasterVolume * musicVolume * 0.12f).coerceIn(0f, 0.20f)
                    for (i in 0 until chunkSamples) {
                        val t = (sampleIndex + i).toDouble() / SAMPLE_RATE
                        val chordPos = t / chordDurationSec
                        val chordIdx = chordPos.toInt() % mood.chordRoots.size
                        val nextIdx = (chordIdx + 1) % mood.chordRoots.size
                        val frac = chordPos - chordPos.toInt()
                        val fade = if (frac > 0.75) 0.5 * (1.0 - cos(PI * (frac - 0.75) / 0.25)) else 0.0
                        val r1 = mood.chordRoots[chordIdx]
                        val r2 = mood.chordRoots[nextIdx]
                        fun pad(root: Double): Double {
                            val breathe = 0.72 + 0.28 * sin(2.0 * PI * 0.11 * t)
                            return sin(2.0 * PI * root * t) * 0.45 +
                                sin(2.0 * PI * (root * 1.498) * t) * 0.26 * breathe +
                                sin(2.0 * PI * (root * 2.0) * t) * 0.12
                        }
                        val wave = pad(r1) * (1.0 - fade) + pad(r2) * fade
                        pcm[i] = (wave * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    sampleIndex += chunkSamples
                    track.write(pcm, 0, chunkSamples)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    musicTrack?.stop()
                    musicTrack?.release()
                } catch (_: Throwable) {}
                musicTrack = null
            }
        }
    }

    fun stopAmbientMusic() {
        musicJob?.cancel()
        musicJob = null
        try {
            musicTrack?.stop()
            musicTrack?.release()
        } catch (_: Throwable) {}
        musicTrack = null
    }

    fun onPause() {
        stopAmbientMusic()
        stopPreview()
    }

    fun onResume(profile: UserProfileEntity?) {
        if (profile != null) applySettings(profile)
    }
}
