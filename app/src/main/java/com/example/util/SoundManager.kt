package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.local.ItemRarity
import com.example.data.model.PlayerProfileEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundEffect {
    TAP, COMPLETE, LEVEL_UP, ACHIEVEMENT, ITEM_DROP, BOSS_VICTORY, EVOLUTION, ERROR, ALARM
}

enum class MusicMood(val label: String, val rootHz: Double) {
    AMBIENT("System Ambient", 110.0),
    FOCUS("Deep Focus Drone", 130.81),
    CALM("Calm Atmosphere", 146.83),
    DUNGEON("Gate Tension", 98.0);

    companion object {
        fun fromName(name: String): MusicMood = entries.firstOrNull { it.name == name } ?: AMBIENT
    }
}

/**
 * Lightweight, 100% offline procedural audio engine using Android's AudioTrack.
 * Generates clean minimalist UI chimes and optional ambient synthesis without external audio files.
 */
object SoundManager {

    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var soundEnabled = true
    @Volatile private var musicEnabled = false
    @Volatile private var isMuted = false
    @Volatile private var masterVolume = 0.8f
    @Volatile private var sfxVolume = 0.8f
    @Volatile private var musicVolume = 0.4f
    @Volatile private var currentMood = MusicMood.AMBIENT
    @Volatile private var lastSfxMs = 0L

    private var musicJob: Job? = null
    private var musicTrack: AudioTrack? = null

    fun applySettings(player: PlayerProfileEntity) {
        soundEnabled = player.soundEnabled
        isMuted = player.isMuted
        masterVolume = player.masterVolume.coerceIn(0f, 1f)
        sfxVolume = player.sfxVolume.coerceIn(0f, 1f)
        musicVolume = player.musicVolume.coerceIn(0f, 1f)
        val newMood = MusicMood.fromName(player.musicMood)
        val moodChanged = newMood != currentMood
        currentMood = newMood
        val shouldPlayMusic = player.musicEnabled && !isMuted && masterVolume * musicVolume > 0.01f
        musicEnabled = player.musicEnabled

        if (shouldPlayMusic && (musicJob?.isActive != true || moodChanged)) {
            startAmbientMusic()
        } else if (!shouldPlayMusic) {
            stopAmbientMusic()
        }
    }

    fun playSfx(effect: SoundEffect, rarity: ItemRarity? = null) {
        if (!soundEnabled || isMuted) return
        val vol = (masterVolume * sfxVolume).coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        val now = System.currentTimeMillis()
        if (effect == SoundEffect.TAP && now - lastSfxMs < 90L) return
        lastSfxMs = now

        scope.launch {
            val notes: List<Pair<Double, Int>> = when (effect) {
                SoundEffect.TAP -> listOf(660.0 to 45)
                SoundEffect.COMPLETE -> listOf(523.25 to 90, 659.25 to 120)
                SoundEffect.LEVEL_UP -> listOf(440.0 to 90, 554.37 to 90, 659.25 to 100, 880.0 to 220)
                SoundEffect.ACHIEVEMENT -> listOf(587.33 to 100, 739.99 to 100, 880.0 to 200)
                SoundEffect.EVOLUTION -> listOf(329.63 to 120, 440.0 to 120, 659.25 to 140, 987.77 to 280)
                SoundEffect.BOSS_VICTORY -> listOf(293.66 to 110, 392.0 to 110, 587.33 to 140, 783.99 to 260)
                SoundEffect.ERROR -> listOf(240.0 to 110, 190.0 to 130)
                SoundEffect.ALARM -> listOf(784.0 to 140, 0.0 to 70, 784.0 to 140, 0.0 to 70, 1046.5 to 220)
                SoundEffect.ITEM_DROP -> when (rarity) {
                    ItemRarity.MYTHIC, ItemRarity.UNIQUE -> listOf(523.25 to 90, 659.25 to 90, 783.99 to 100, 1046.5 to 120, 1318.5 to 240)
                    ItemRarity.LEGENDARY -> listOf(523.25 to 90, 659.25 to 90, 783.99 to 100, 1046.5 to 200)
                    ItemRarity.EPIC -> listOf(493.88 to 90, 659.25 to 100, 987.77 to 180)
                    ItemRarity.RARE -> listOf(440.0 to 90, 659.25 to 150)
                    else -> listOf(523.25 to 80, 659.25 to 100)
                }
            }
            playNotes(notes, vol * 0.45f)
        }
    }

    private fun playNotes(notes: List<Pair<Double, Int>>, gain: Float) {
        try {
            val samplesList = mutableListOf<Short>()
            notes.forEach { (freq, ms) ->
                val count = (SAMPLE_RATE * ms) / 1000
                for (i in 0 until count) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val sample = if (freq <= 0.0) {
                        0.0
                    } else {
                        val env = (1.0 - exp(-i / 180.0)) * exp(-3.5 * i / count)
                        val wave = sin(2.0 * PI * freq * t) * 0.8 + sin(4.0 * PI * freq * t) * 0.2
                        wave * env * gain
                    }
                    samplesList.add((sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort())
                }
            }
            val pcm = samplesList.toShortArray()
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferBytes = maxOf(minBuf, pcm.size * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val totalMs = notes.sumOf { it.second }.toLong() + 80L
            Thread.sleep(totalMs)
            track.release()
        } catch (_: Throwable) {
            // AudioTrack may be unavailable in headless unit tests
        }
    }

    fun startAmbientMusic() {
        stopAmbientMusic()
        if (!musicEnabled || isMuted) return
        val mood = currentMood
        musicJob = scope.launch {
            try {
                val bufferSamples = SAMPLE_RATE / 2
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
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
                    .setBufferSizeInBytes(maxOf(minBuf, bufferSamples * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                musicTrack = track
                track.play()

                val pcm = ShortArray(bufferSamples)
                var sampleIndex = 0L
                val root = mood.rootHz
                val fifth = root * 1.4983
                val octave = root * 2.0

                while (isActive && musicEnabled && !isMuted) {
                    val gain = (masterVolume * musicVolume * 0.14f).coerceIn(0f, 0.25f)
                    for (i in 0 until bufferSamples) {
                        val t = (sampleIndex + i).toDouble() / SAMPLE_RATE
                        val slowLfo = 0.65 + 0.35 * sin(2.0 * PI * 0.08 * t)
                        val wave = sin(2.0 * PI * root * t) * 0.55 +
                            sin(2.0 * PI * fifth * t) * 0.30 * slowLfo +
                            sin(2.0 * PI * octave * t) * 0.15 * (1.0 - slowLfo * 0.5)
                        pcm[i] = (wave * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    sampleIndex += bufferSamples
                    track.write(pcm, 0, bufferSamples)
                }
            } catch (_: Throwable) {
                // Safe fallback if audio device unavailable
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
    }

    fun onResume(player: PlayerProfileEntity?) {
        if (player != null) applySettings(player)
    }
}
