package com.padlab.studio.audio

import android.util.Log
import com.padlab.studio.model.Sf2Preset

object NativeAudioEngine {
    private const val TAG = "NativeAudioEngine"
    var isLibraryLoaded = false
        private set

    init {
        try {
            // Load transitive deps in topological order for maximum Android compatibility
            listOf(
                "c++_shared",
                "ogg",
                "vorbis",
                "vorbisfile",
                "vorbisenc",
                "FLAC",
                "opus",
                "sndfile",
                "oboe",
                "fluidsynth",
                "padlab_audio"
            ).forEach { lib ->
                try {
                    System.loadLibrary(lib)
                } catch (t: Throwable) {
                    Log.w(TAG, "Optional/dep load warning for $lib: ${t.message}")
                }
            }
            isLibraryLoaded = true
            Log.i(TAG, "Native audio engine libraries loaded successfully")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed loading native libraries", e)
            isLibraryLoaded = false
        }
    }

    fun start(): Boolean = if (isLibraryLoaded) nativeStart() else false
    fun stop() { if (isLibraryLoaded) nativeStop() }
    fun getSampleRate(): Int = if (isLibraryLoaded) nativeGetSampleRate() else 48000

    fun loadSoundFont(path: String): Int = if (isLibraryLoaded) nativeLoadSoundFont(path) else -1
    fun unloadSoundFont(sfId: Int): Boolean = if (isLibraryLoaded) nativeUnloadSoundFont(sfId) else false

    fun getPresets(sfId: Int): List<Sf2Preset> {
        if (!isLibraryLoaded || sfId < 0) return emptyList()
        val raw = nativeGetPresets(sfId) ?: return emptyList()
        return raw.mapNotNull { entry ->
            val parts = entry.split("|", limit = 3)
            if (parts.size == 3) {
                Sf2Preset(
                    bank = parts[0].toIntOrNull() ?: 0,
                    program = parts[1].toIntOrNull() ?: 0,
                    name = parts[2]
                )
            } else null
        }.sortedWith(compareBy({ it.bank }, { it.program }))
    }

    fun selectProgram(channel: Int, sfId: Int, bank: Int, program: Int) {
        if (isLibraryLoaded) nativeSelectProgram(channel, sfId, bank, program)
    }

    fun noteOn(channel: Int, note: Int, velocity: Int) {
        if (isLibraryLoaded) nativeNoteOn(channel, note, velocity)
    }

    fun noteOff(channel: Int, note: Int) {
        if (isLibraryLoaded) nativeNoteOff(channel, note)
    }

    fun cc(channel: Int, cc: Int, value: Int) {
        if (isLibraryLoaded) nativeCC(channel, cc, value)
    }

    fun pitchBend(channel: Int, value14bit: Int) {
        if (isLibraryLoaded) nativePitchBend(channel, value14bit)
    }

    fun allNotesOff() { if (isLibraryLoaded) nativeAllNotesOff() }

    fun setFluidReverb(room: Float, damp: Float, width: Float, level: Float) {
        if (isLibraryLoaded) nativeSetFluidReverb(room, damp, width, level)
    }

    fun setFluidChorus(nr: Int, level: Float, speed: Float, depth: Float) {
        if (isLibraryLoaded) nativeSetFluidChorus(nr, level, speed, depth)
    }

    fun setFluidGain(gain: Float) {
        if (isLibraryLoaded) nativeSetFluidGain(gain)
    }

    // Pads
    fun setPadPlaying(playing: Boolean) { if (isLibraryLoaded) nativeSetPadPlaying(playing) }
    fun setPadKey(key: Int, mode: Int) { if (isLibraryLoaded) nativeSetPadKey(key, mode) }
    fun setPadTexture(texture: Int) { if (isLibraryLoaded) nativeSetPadTexture(texture) }
    fun setPadVolume(vol: Float) { if (isLibraryLoaded) nativeSetPadVolume(vol) }
    fun setPadCutoff(hz: Float) { if (isLibraryLoaded) nativeSetPadCutoff(hz) }
    fun setPadShimmer(shimmer: Float) { if (isLibraryLoaded) nativeSetPadShimmer(shimmer) }
    fun setPadCrossfade(sec: Float) { if (isLibraryLoaded) nativeSetPadCrossfade(sec) }

    // Drums
    fun triggerDrumPad(pad: Int, velocity: Float) { if (isLibraryLoaded) nativeTriggerDrumPad(pad, velocity) }
    fun setDrumKit(kit: Int) { if (isLibraryLoaded) nativeSetDrumKit(kit) }
    fun setDrumMasterVolume(vol: Float) { if (isLibraryLoaded) nativeSetDrumMasterVolume(vol) }
    fun setDrumPadParams(pad: Int, vol: Float, pan: Float, pitchSemi: Float) {
        if (isLibraryLoaded) nativeSetDrumPadParams(pad, vol, pan, pitchSemi)
    }
    fun loadDrumWav(pad: Int, path: String): Boolean = if (isLibraryLoaded) nativeLoadDrumWav(pad, path) else false
    fun clearDrumWav(pad: Int) { if (isLibraryLoaded) nativeClearDrumWav(pad) }

    // Metronome
    fun setMetroPlaying(playing: Boolean) { if (isLibraryLoaded) nativeSetMetroPlaying(playing) }
    fun setMetroBpm(bpm: Float) { if (isLibraryLoaded) nativeSetMetroBpm(bpm) }
    fun setMetroTimeSig(beats: Int) { if (isLibraryLoaded) nativeSetMetroTimeSig(beats) }
    fun setMetroSubdivision(sub: Int) { if (isLibraryLoaded) nativeSetMetroSubdivision(sub) }
    fun setMetroVolume(vol: Float) { if (isLibraryLoaded) nativeSetMetroVolume(vol) }
    fun getCurrentBeat(): Int = if (isLibraryLoaded) nativeGetCurrentBeat() else 0

    // Master DSP
    fun setMasterVolume(vol: Float) { if (isLibraryLoaded) nativeSetMasterVolume(vol) }
    fun setMasterGainDb(db: Float) { if (isLibraryLoaded) nativeSetMasterGainDb(db) }
    fun setEqBand(idx: Int, db: Float) { if (isLibraryLoaded) nativeSetEqBand(idx, db) }
    fun setMasterReverb(room: Float, damp: Float, wet: Float) { if (isLibraryLoaded) nativeSetMasterReverb(room, damp, wet) }
    fun setMasterDelay(sec: Float, fb: Float, mix: Float) { if (isLibraryLoaded) nativeSetMasterDelay(sec, fb, mix) }
    fun setMasterChorus(depth: Float, rate: Float, mix: Float) { if (isLibraryLoaded) nativeSetMasterChorus(depth, rate, mix) }
    fun setMasterDrive(drv: Float) { if (isLibraryLoaded) nativeSetMasterDrive(drv) }
    fun getPeakLeft(): Float = if (isLibraryLoaded) nativeGetPeakLeft() else 0f
    fun getPeakRight(): Float = if (isLibraryLoaded) nativeGetPeakRight() else 0f
    fun getActiveVoices(): Int = if (isLibraryLoaded) nativeGetActiveVoices() else 0

    // JNI declarations
    private external fun nativeStart(): Boolean
    private external fun nativeStop()
    private external fun nativeGetSampleRate(): Int
    private external fun nativeLoadSoundFont(path: String): Int
    private external fun nativeUnloadSoundFont(sfId: Int): Boolean
    private external fun nativeGetPresets(sfId: Int): Array<String>?
    private external fun nativeSelectProgram(ch: Int, sfId: Int, bank: Int, prog: Int)
    private external fun nativeNoteOn(ch: Int, note: Int, vel: Int)
    private external fun nativeNoteOff(ch: Int, note: Int)
    private external fun nativeCC(ch: Int, cc: Int, valInt: Int)
    private external fun nativePitchBend(ch: Int, val14: Int)
    private external fun nativeAllNotesOff()
    private external fun nativeSetFluidReverb(room: Float, damp: Float, width: Float, level: Float)
    private external fun nativeSetFluidChorus(nr: Int, level: Float, speed: Float, depth: Float)
    private external fun nativeSetFluidGain(gain: Float)

    private external fun nativeSetPadPlaying(playing: Boolean)
    private external fun nativeSetPadKey(key: Int, mode: Int)
    private external fun nativeSetPadTexture(tex: Int)
    private external fun nativeSetPadVolume(vol: Float)
    private external fun nativeSetPadCutoff(hz: Float)
    private external fun nativeSetPadShimmer(s: Float)
    private external fun nativeSetPadCrossfade(sec: Float)

    private external fun nativeTriggerDrumPad(pad: Int, vel: Float)
    private external fun nativeSetDrumKit(kit: Int)
    private external fun nativeSetDrumMasterVolume(vol: Float)
    private external fun nativeSetDrumPadParams(pad: Int, vol: Float, pan: Float, pitch: Float)
    private external fun nativeLoadDrumWav(pad: Int, path: String): Boolean
    private external fun nativeClearDrumWav(pad: Int)

    private external fun nativeSetMetroPlaying(playing: Boolean)
    private external fun nativeSetMetroBpm(bpm: Float)
    private external fun nativeSetMetroTimeSig(beats: Int)
    private external fun nativeSetMetroSubdivision(sub: Int)
    private external fun nativeSetMetroVolume(vol: Float)
    private external fun nativeGetCurrentBeat(): Int

    private external fun nativeSetMasterVolume(vol: Float)
    private external fun nativeSetMasterGainDb(db: Float)
    private external fun nativeSetEqBand(idx: Int, db: Float)
    private external fun nativeSetMasterReverb(room: Float, damp: Float, wet: Float)
    private external fun nativeSetMasterDelay(sec: Float, fb: Float, mix: Float)
    private external fun nativeSetMasterChorus(depth: Float, rate: Float, mix: Float)
    private external fun nativeSetMasterDrive(drv: Float)
    private external fun nativeGetPeakLeft(): Float
    private external fun nativeGetPeakRight(): Float
    private external fun nativeGetActiveVoices(): Int
}
