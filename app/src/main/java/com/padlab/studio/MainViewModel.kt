package com.padlab.studio

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.padlab.studio.audio.NativeAudioEngine
import com.padlab.studio.midi.MidiControllerManager
import com.padlab.studio.midi.MidiEventListener
import com.padlab.studio.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

class MainViewModel(application: Application) : AndroidViewModel(application), MidiEventListener {

    private val ctx: Context get() = getApplication<Application>().applicationContext
    private val prefs = ctx.getSharedPreferences("padlab_studio_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    val midiManager = MidiControllerManager(ctx, this)

    // Navigation & UI
    var selectedTab by mutableStateOf(MainTab.STAGELAB)
    var statusMessage by mutableStateOf<String?>(null)
    var engineStarted by mutableStateOf(false)
    var sampleRate by mutableIntStateOf(48000)
    var keepScreenOn by mutableStateOf(true)
    var useSolfege by mutableStateOf(false) // false: C D E, true: Dó Ré Mi
    var showKeyLabels by mutableStateOf(true)
    var dockKeyboardAlways by mutableStateOf(true)
    var keyboardOctaves by mutableIntStateOf(2) // 1, 2, 3, 4
    var keyboardStartOctave by mutableIntStateOf(3) // C3 default
    var keyboardExpanded by mutableStateOf(true)

    // SoundFonts
    val soundFonts = mutableStateListOf<SoundFontInfo>()
    var isLoadingSf2 by mutableStateOf(false)

    // StageLab Multi-Layer SF2 Mixer (up to 8 layers)
    val layers = mutableStateListOf<StageLayer>()
    var selectedLayerId by mutableIntStateOf(0)

    // Infinite Worship Pads
    var padPlaying by mutableStateOf(false)
    var padKey by mutableIntStateOf(0) // 0=C .. 11=B
    var padMode by mutableIntStateOf(2) // 0=Maj, 1=Min, 2=Open 5th
    var padTexture by mutableIntStateOf(0)
    var padVolume by mutableFloatStateOf(0.55f)
    var padCutoffHz by mutableFloatStateOf(1600f)
    var padShimmer by mutableFloatStateOf(0.45f)
    var padCrossfadeSec by mutableFloatStateOf(2.4f)

    // Drum Pads
    val drumPads = mutableStateListOf<DrumPadModel>().apply { addAll(FactoryContent.defaultDrumPads()) }
    var drumKit by mutableIntStateOf(0)
    var drumMasterVolume by mutableFloatStateOf(0.85f)
    val drumHitPulse = mutableStateListOf<Long>().apply { repeat(16) { add(0L) } }
    var editingDrumPadIndex by mutableStateOf<Int?>(null)

    // Metronome / Click
    var metroPlaying by mutableStateOf(false)
    var bpm by mutableFloatStateOf(120f)
    var beatsPerBar by mutableIntStateOf(4)
    var metroSubdivision by mutableIntStateOf(1)
    var metroVolume by mutableFloatStateOf(0.65f)
    var currentBeat by mutableIntStateOf(0)
    private val tapTimes = mutableListOf<Long>()

    // Arpeggiator & Step Sequencer
    val arpPresets = FactoryContent.arpSeqPresets()
    var arpEnabled by mutableStateOf(false)
    var arpMode by mutableStateOf(ArpMode.UP)
    var arpRateIndex by mutableIntStateOf(1) // 1/8
    var arpOctaves by mutableIntStateOf(2)
    var arpGate by mutableFloatStateOf(0.65f)
    var arpLatch by mutableStateOf(false)
    var arpPresetName by mutableStateOf(arpPresets.first().name)
    val arpSteps = mutableStateListOf<Boolean>().apply { addAll(List(16) { it % 2 == 0 }) }
    val arpStepAccents = mutableStateListOf<Float>().apply { addAll(List(16) { if (it % 4 == 0) 1f else 0.72f }) }
    val arpStepOffsets = mutableStateListOf<Int>().apply { addAll(List(16) { 0 }) }
    var arpCurrentStep by mutableIntStateOf(-1)
    var arpTargetLayerIndex by mutableIntStateOf(0)
    private val arpHeldNotes = mutableSetOf<Int>()
    private var arpJob: Job? = null

    // Master DSP & 8-band EQ
    var masterVolume by mutableFloatStateOf(0.88f)
    var masterGainDb by mutableFloatStateOf(0.0f) // 0..+9 dB
    var masterReverbRoom by mutableFloatStateOf(0.76f)
    var masterReverbDamp by mutableFloatStateOf(0.35f)
    var masterReverbWet by mutableFloatStateOf(0.24f)
    var masterDelaySec by mutableFloatStateOf(0.375f)
    var masterDelayFeedback by mutableFloatStateOf(0.36f)
    var masterDelayMix by mutableFloatStateOf(0.0f)
    var masterChorusDepth by mutableFloatStateOf(0.45f)
    var masterChorusRate by mutableFloatStateOf(0.35f)
    var masterChorusMix by mutableFloatStateOf(0.10f)
    var masterDrive by mutableFloatStateOf(0.0f)
    val eqBands = mutableStateListOf<Float>().apply { repeat(8) { add(0f) } }

    // Telemetry
    var peakL by mutableFloatStateOf(0f)
    var peakR by mutableFloatStateOf(0f)
    var activeVoices by mutableIntStateOf(0)

    // Real-time Virtual Keyboard & Controller State
    var physicalPressedNotes by mutableStateOf(setOf<Int>())
    var virtualPressedNotes by mutableStateOf(setOf<Int>())
    var sustainedNotes by mutableStateOf(setOf<Int>())
    var noteVelocities by mutableStateOf(mapOf<Int, Int>())
    var sustainPedalDown by mutableStateOf(false)
    var pitchBendNorm by mutableFloatStateOf(0f) // -1..+1
    var modWheelNorm by mutableFloatStateOf(0f)  // 0..1

    // MIDI Controller, Monitor & Learn
    var midiDevices by mutableStateOf(listOf<MidiDeviceInfoUi>())
    var midiActivityPulse by mutableLongStateOf(0L)
    val midiLog = mutableStateListOf<MidiLogEntry>()
    val midiMappings = mutableStateListOf<MidiMapping>()
    var midiLearnArmed by mutableStateOf<Pair<MidiLearnTargetType, Int>?>(null)
    private var logCounter = 0L

    // Live Sets / Presets
    val savedSets = mutableStateListOf<LiveSet>()

    private var telemetryJob: Job? = null
    private var nextLayerId = 1

    // Computed keyboard view helpers
    val allActiveNotes: Set<Int>
        get() = physicalPressedNotes + virtualPressedNotes + sustainedNotes

    val detectedChord: String
        get() = MusicTheory.detectChord(allActiveNotes, useSolfege)

    init {
        loadPreferences()
        startEngineAndLoadStarter()
        midiManager.start()
        startTelemetryLoop()
        startArpLoop()
    }

    private fun startEngineAndLoadStarter() {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = NativeAudioEngine.start()
            val sr = NativeAudioEngine.getSampleRate()
            withContext(Dispatchers.Main) {
                engineStarted = ok
                sampleRate = sr
                if (!ok) {
                    showToast("Aviso: motor de áudio AAudio não iniciou")
                }
            }

            // Copy built-in starter SoundFont from assets
            val sfDir = File(ctx.filesDir, "soundfonts").apply { mkdirs() }
            val starterFile = File(sfDir, "starter_worship.sf2")
            if (!starterFile.exists() || starterFile.length() < 10000) {
                try {
                    ctx.assets.open("starter_worship.sf2").use { inp ->
                        FileOutputStream(starterFile).use { out -> inp.copyTo(out) }
                    }
                } catch (e: Throwable) {
                    withContext(Dispatchers.Main) {
                        showToast("Erro ao copiar SF2 inicial: ${e.message}")
                    }
                }
            }

            // Load starter SF2
            var starterSfId = -1
            if (starterFile.exists()) {
                starterSfId = NativeAudioEngine.loadSoundFont(starterFile.absolutePath)
                if (starterSfId >= 0) {
                    val presets = NativeAudioEngine.getPresets(starterSfId)
                    withContext(Dispatchers.Main) {
                        soundFonts.add(
                            SoundFontInfo(
                                sfId = starterSfId,
                                displayName = "PadLab Worship Starter",
                                filePath = starterFile.absolutePath,
                                isBuiltIn = true,
                                presets = presets
                            )
                        )
                    }
                }
            }

            // Load any user-imported SF2 files sitting in filesDir/soundfonts
            sfDir.listFiles()?.filter {
                it.isFile && (it.extension.equals("sf2", true) || it.extension.equals("sf3", true)) &&
                    it.name != "starter_worship.sf2"
            }?.forEach { file ->
                val id = NativeAudioEngine.loadSoundFont(file.absolutePath)
                if (id >= 0) {
                    val presets = NativeAudioEngine.getPresets(id)
                    withContext(Dispatchers.Main) {
                        soundFonts.add(
                            SoundFontInfo(
                                sfId = id,
                                displayName = file.nameWithoutExtension,
                                filePath = file.absolutePath,
                                isBuiltIn = false,
                                presets = presets
                            )
                        )
                    }
                }
            }

            // Create 4 iconic default Worship StageLab layers
            withContext(Dispatchers.Main) {
                setupDefaultLayers(starterSfId)
                syncAllEngineParams()
            }
        }
    }

    private fun setupDefaultLayers(starterSfId: Int) {
        layers.clear()
        val presets = soundFonts.firstOrNull { it.sfId == starterSfId }?.presets.orEmpty()
        fun presetAt(prog: Int, fallback: String) = presets.firstOrNull { it.program == prog }?.name ?: fallback

        layers.addAll(
            listOf(
                StageLayer(
                    id = nextLayerId++, name = "Piano Principal", channel = 0, colorLong = 0xFF00D4FF,
                    enabled = true, sfId = starterSfId, sfName = "Starter", bank = 0, program = 0,
                    presetName = presetAt(0, "Grand Piano"), volume = 0.90f, reverbSend = 0.42f, chorusSend = 0.12f
                ),
                StageLayer(
                    id = nextLayerId++, name = "Warm Worship Pad", channel = 1, colorLong = 0xFF7C4DFF,
                    enabled = true, sfId = starterSfId, sfName = "Starter", bank = 0, program = 2,
                    presetName = presetAt(2, "Warm Worship Pad"), volume = 0.52f, reverbSend = 0.72f, chorusSend = 0.45f,
                    cutoff = 0.62f
                ),
                StageLayer(
                    id = nextLayerId++, name = "Shimmer Pad", channel = 2, colorLong = 0xFF00E676,
                    enabled = false, sfId = starterSfId, sfName = "Starter", bank = 0, program = 3,
                    presetName = presetAt(3, "Shimmer Pad"), volume = 0.45f, reverbSend = 0.85f, chorusSend = 0.55f,
                    octave = 0
                ),
                StageLayer(
                    id = nextLayerId++, name = "Worship Rhodes", channel = 3, colorLong = 0xFFFFB300,
                    enabled = false, sfId = starterSfId, sfName = "Starter", bank = 0, program = 1,
                    presetName = presetAt(1, "Worship Rhodes"), volume = 0.70f, reverbSend = 0.50f, chorusSend = 0.35f
                ),
                StageLayer(
                    id = nextLayerId++, name = "Sub Bass Split", channel = 4, colorLong = 0xFFFF4081,
                    enabled = false, sfId = starterSfId, sfName = "Starter", bank = 0, program = 7,
                    presetName = presetAt(7, "Deep Sub Bass"), volume = 0.75f, minKey = 21, maxKey = 52,
                    reverbSend = 0.08f, chorusSend = 0.05f
                )
            )
        )
        selectedLayerId = layers.firstOrNull()?.id ?: 1
        layers.forEach { applyLayerToEngine(it) }
    }

    private fun applyLayerToEngine(layer: StageLayer) {
        if (layer.sfId >= 0) {
            NativeAudioEngine.selectProgram(layer.channel, layer.sfId, layer.bank, layer.program)
        }
        val effectiveVol = if (isLayerAudible(layer)) layer.volume else 0f
        NativeAudioEngine.cc(layer.channel, 7, (effectiveVol * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 10, (layer.pan * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 11, (layer.expression * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 74, (layer.cutoff * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 91, (layer.reverbSend * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 93, (layer.chorusSend * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 73, (layer.attackCc * 127).toInt().coerceIn(0, 127))
        NativeAudioEngine.cc(layer.channel, 72, (layer.releaseCc * 127).toInt().coerceIn(0, 127))
    }

    private fun isLayerAudible(layer: StageLayer): Boolean {
        if (!layer.enabled || layer.muted) return false
        val anySolo = layers.any { it.solo }
        return !anySolo || layer.solo
    }

    private fun syncAllEngineParams() {
        NativeAudioEngine.setPadKey(padKey, padMode)
        NativeAudioEngine.setPadTexture(padTexture)
        NativeAudioEngine.setPadVolume(padVolume)
        NativeAudioEngine.setPadCutoff(padCutoffHz)
        NativeAudioEngine.setPadShimmer(padShimmer)
        NativeAudioEngine.setPadCrossfade(padCrossfadeSec)
        NativeAudioEngine.setPadPlaying(padPlaying)

        NativeAudioEngine.setDrumKit(drumKit)
        NativeAudioEngine.setDrumMasterVolume(drumMasterVolume)

        NativeAudioEngine.setMetroBpm(bpm)
        NativeAudioEngine.setMetroTimeSig(beatsPerBar)
        NativeAudioEngine.setMetroSubdivision(metroSubdivision)
        NativeAudioEngine.setMetroVolume(metroVolume)
        NativeAudioEngine.setMetroPlaying(metroPlaying)

        NativeAudioEngine.setMasterVolume(masterVolume)
        NativeAudioEngine.setMasterGainDb(masterGainDb)
        NativeAudioEngine.setMasterReverb(masterReverbRoom, masterReverbDamp, masterReverbWet)
        NativeAudioEngine.setMasterDelay(masterDelaySec, masterDelayFeedback, masterDelayMix)
        NativeAudioEngine.setMasterChorus(masterChorusDepth, masterChorusRate, masterChorusMix)
        NativeAudioEngine.setMasterDrive(masterDrive)
        eqBands.forEachIndexed { i, db -> NativeAudioEngine.setEqBand(i, db) }
    }

    // ============================================================
    // Telemetry & ARP/SEQ Loops
    // ============================================================
    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            while (true) {
                delay(33) // ~30 fps
                peakL = NativeAudioEngine.getPeakLeft()
                peakR = NativeAudioEngine.getPeakRight()
                activeVoices = NativeAudioEngine.getActiveVoices()
                if (metroPlaying) {
                    currentBeat = NativeAudioEngine.getCurrentBeat()
                }
                // Decay layer activity bars smoothly
                for (i in layers.indices) {
                    val l = layers[i]
                    if (l.activityLevel > 0.01f) {
                        layers[i] = l.copy(activityLevel = (l.activityLevel * 0.88f).coerceAtLeast(0f))
                    }
                }
            }
        }
    }

    private fun startArpLoop() {
        arpJob?.cancel()
        arpJob = viewModelScope.launch {
            var step = 0
            var upDir = true
            var noteIdx = 0
            while (true) {
                if (!arpEnabled) {
                    arpCurrentStep = -1
                    delay(40)
                    continue
                }
                val div = when (arpRateIndex) {
                    0 -> 1.0
                    1 -> 2.0
                    2 -> 3.0
                    else -> 4.0
                }
                val stepMs = ((60000.0 / bpm.coerceIn(40f, 240f)) / div).toLong().coerceAtLeast(35L)
                val pool = (if (arpLatch) arpHeldNotes else (physicalPressedNotes + virtualPressedNotes)).sorted()

                if (pool.isNotEmpty() && arpSteps.getOrElse(step) { false } && arpMode != ArpMode.OFF) {
                    val targetLayer = layers.getOrNull(arpTargetLayerIndex)
                    val ch = targetLayer?.channel ?: 0
                    val offset = arpStepOffsets.getOrElse(step) { 0 }
                    val accent = arpStepAccents.getOrElse(step) { 0.85f }
                    val vel = (accent * 115f).toInt().coerceIn(30, 127)

                    val expanded = mutableListOf<Int>()
                    for (oct in 0 until arpOctaves.coerceIn(1, 4)) {
                        for (n in pool) {
                            expanded.add((n + oct * 12 + offset).coerceIn(0, 127))
                        }
                    }

                    val notesToPlay: List<Int> = when (arpMode) {
                        ArpMode.UP -> listOf(expanded[noteIdx % expanded.size]).also { noteIdx++ }
                        ArpMode.DOWN -> listOf(expanded[(expanded.size - 1) - (noteIdx % expanded.size)]).also { noteIdx++ }
                        ArpMode.UP_DOWN -> {
                            val n = expanded[noteIdx.coerceIn(0, expanded.lastIndex)]
                            if (expanded.size > 1) {
                                if (upDir) {
                                    noteIdx++
                                    if (noteIdx >= expanded.lastIndex) upDir = false
                                } else {
                                    noteIdx--
                                    if (noteIdx <= 0) upDir = true
                                }
                            }
                            listOf(n)
                        }
                        ArpMode.RANDOM -> listOf(expanded[Random.nextInt(expanded.size)])
                        ArpMode.CHORD -> pool.map { (it + offset).coerceIn(0, 127) }
                        ArpMode.OFF -> emptyList()
                    }

                    notesToPlay.forEach { NativeAudioEngine.noteOn(ch, it, vel) }
                    arpCurrentStep = step
                    val gateMs = (stepMs * arpGate.coerceIn(0.1f, 0.95f)).toLong().coerceAtLeast(20L)
                    delay(gateMs)
                    notesToPlay.forEach { NativeAudioEngine.noteOff(ch, it) }
                    val restMs = (stepMs - gateMs).coerceAtLeast(1L)
                    delay(restMs)
                } else {
                    arpCurrentStep = step
                    delay(stepMs)
                }
                step = (step + 1) % 16
            }
        }
    }

    // ============================================================
    // Note Routing (Physical MIDI & Virtual Keyboard)
    // ============================================================
    private fun triggerNoteOnInternal(midiChannel: Int, note: Int, velocity: Int, isPhysical: Boolean) {
        if (isPhysical) {
            physicalPressedNotes = physicalPressedNotes + note
            midiActivityPulse = System.currentTimeMillis()
        } else {
            virtualPressedNotes = virtualPressedNotes + note
        }
        noteVelocities = noteVelocities + (note to velocity)
        if (sustainPedalDown) {
            sustainedNotes = sustainedNotes - note
        }
        if (arpEnabled && arpLatch) {
            arpHeldNotes.add(note)
        }

        // Route to all matching enabled/audible StageLab SF2 layers!
        for (i in layers.indices) {
            val layer = layers[i]
            if (!isLayerAudible(layer)) continue
            if (isPhysical && layer.midiChannelFilter >= 0 && layer.midiChannelFilter != midiChannel) continue
            if (note < layer.minKey || note > layer.maxKey) continue
            val outNote = (note + layer.octave * 12 + layer.transpose).coerceIn(0, 127)
            NativeAudioEngine.noteOn(layer.channel, outNote, velocity)
            layers[i] = layer.copy(activityLevel = (velocity / 127f).coerceAtLeast(layer.activityLevel))
        }
    }

    private fun triggerNoteOffInternal(midiChannel: Int, note: Int, isPhysical: Boolean) {
        if (isPhysical) {
            physicalPressedNotes = physicalPressedNotes - note
        } else {
            virtualPressedNotes = virtualPressedNotes - note
        }

        if (sustainPedalDown) {
            sustainedNotes = sustainedNotes + note
        } else {
            sustainedNotes = sustainedNotes - note
            if (note !in physicalPressedNotes && note !in virtualPressedNotes) {
                noteVelocities = noteVelocities - note
            }
        }

        for (layer in layers) {
            if (isPhysical && layer.midiChannelFilter >= 0 && layer.midiChannelFilter != midiChannel) continue
            val outNote = (note + layer.octave * 12 + layer.transpose).coerceIn(0, 127)
            NativeAudioEngine.noteOff(layer.channel, outNote)
        }
    }

    fun virtualKeyDown(note: Int, velocity: Int = 104) {
        triggerNoteOnInternal(0, note, velocity, isPhysical = false)
    }

    fun virtualKeyUp(note: Int) {
        triggerNoteOffInternal(0, note, isPhysical = false)
    }

    fun toggleSustainPedal(down: Boolean) {
        sustainPedalDown = down
        val ccVal = if (down) 127 else 0
        layers.forEach { NativeAudioEngine.cc(it.channel, 64, ccVal) }
        if (!down) {
            sustainedNotes.forEach { n ->
                if (n !in physicalPressedNotes && n !in virtualPressedNotes) {
                    noteVelocities = noteVelocities - n
                }
            }
            sustainedNotes = emptySet()
        }
    }

    fun setVirtualPitchBend(norm: Float) {
        pitchBendNorm = norm.coerceIn(-1f, 1f)
        val val14 = ((pitchBendNorm * 8191f) + 8192f).toInt().coerceIn(0, 16383)
        layers.forEach { NativeAudioEngine.pitchBend(it.channel, val14) }
    }

    fun setVirtualModWheel(norm: Float) {
        modWheelNorm = norm.coerceIn(0f, 1f)
        val cc = (modWheelNorm * 127f).toInt().coerceIn(0, 127)
        layers.forEach { NativeAudioEngine.cc(it.channel, 1, cc) }
    }

    fun panicAllNotesOff() {
        NativeAudioEngine.allNotesOff()
        physicalPressedNotes = emptySet()
        virtualPressedNotes = emptySet()
        sustainedNotes = emptySet()
        noteVelocities = emptyMap()
        arpHeldNotes.clear()
        sustainPedalDown = false
        padPlaying = false
        showToast("PANIC: Todas as notas silenciadas")
    }

    // ============================================================
    // MidiEventListener (from USB / Bluetooth LE MIDI controllers)
    // ============================================================
    override fun onMidiNoteOn(channel: Int, note: Int, velocity: Int) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            triggerNoteOnInternal(channel, note, velocity, isPhysical = true)
            appendMidiLog("ON ${MusicTheory.noteName(note, useSolfege)} v$velocity", channel + 1)
        }
    }

    override fun onMidiNoteOff(channel: Int, note: Int) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            triggerNoteOffInternal(channel, note, isPhysical = true)
            appendMidiLog("OFF ${MusicTheory.noteName(note, useSolfege)}", channel + 1)
        }
    }

    override fun onMidiCC(channel: Int, cc: Int, value: Int) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            midiActivityPulse = System.currentTimeMillis()
            appendMidiLog("CC$cc = $value", channel + 1)

            // Handle MIDI Learn first!
            val armed = midiLearnArmed
            if (armed != null) {
                val (targetType, idx) = armed
                val label = when (targetType) {
                    MidiLearnTargetType.LAYER_VOLUME -> "Vol: ${layers.getOrNull(idx)?.name ?: "Layer"}"
                    MidiLearnTargetType.LAYER_CUTOFF -> "Cut: ${layers.getOrNull(idx)?.name ?: "Layer"}"
                    MidiLearnTargetType.LAYER_TOGGLE -> "On/Off: ${layers.getOrNull(idx)?.name ?: "Layer"}"
                    else -> targetType.label
                }
                midiMappings.removeAll { it.targetType == targetType && it.targetIndex == idx }
                midiMappings.add(MidiMapping(cc, -1, targetType, idx, label))
                midiLearnArmed = null
                showToast("MIDI Learn: CC$cc → $label")
                return@launch
            }

            // Apply custom MIDI Learn mappings
            val norm = value / 127f
            midiMappings.filter { it.cc == cc && (it.channel == -1 || it.channel == channel) }.forEach { map ->
                when (map.targetType) {
                    MidiLearnTargetType.LAYER_VOLUME -> layers.getOrNull(map.targetIndex)?.let {
                        updateLayer(it.id) { l -> l.copy(volume = norm) }
                    }
                    MidiLearnTargetType.LAYER_CUTOFF -> layers.getOrNull(map.targetIndex)?.let {
                        updateLayer(it.id) { l -> l.copy(cutoff = norm) }
                    }
                    MidiLearnTargetType.LAYER_TOGGLE -> layers.getOrNull(map.targetIndex)?.let {
                        if (value >= 64) updateLayer(it.id) { l -> l.copy(enabled = !l.enabled) }
                    }
                    MidiLearnTargetType.PAD_VOLUME -> updatePadVolume(norm)
                    MidiLearnTargetType.PAD_CUTOFF -> updatePadCutoff(200f + norm * 8000f)
                    MidiLearnTargetType.MASTER_VOLUME -> updateMasterVolume(norm)
                    MidiLearnTargetType.MASTER_GAIN -> updateMasterGainDb(norm * 9f)
                    MidiLearnTargetType.DRUM_MASTER -> updateDrumMasterVolume(norm)
                }
            }

            // Standard MIDI CCs
            when (cc) {
                64 -> toggleSustainPedal(value >= 64)
                1 -> setVirtualModWheel(norm)
                120, 123 -> panicAllNotesOff()
                else -> {
                    layers.forEach { layer ->
                        if (layer.midiChannelFilter < 0 || layer.midiChannelFilter == channel) {
                            NativeAudioEngine.cc(layer.channel, cc, value)
                        }
                    }
                }
            }
        }
    }

    override fun onMidiPitchBend(channel: Int, value14bit: Int) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            midiActivityPulse = System.currentTimeMillis()
            pitchBendNorm = ((value14bit - 8192) / 8191f).coerceIn(-1f, 1f)
            layers.forEach { NativeAudioEngine.pitchBend(it.channel, value14bit) }
            appendMidiLog("BEND $value14bit", channel + 1)
        }
    }

    override fun onMidiProgramChange(channel: Int, program: Int) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            appendMidiLog("PC $program", channel + 1)
            val target = layers.firstOrNull { it.channel == channel } ?: layers.firstOrNull() ?: return@launch
            val sf = soundFonts.firstOrNull { it.sfId == target.sfId } ?: return@launch
            val preset = sf.presets.firstOrNull { it.program == program } ?: return@launch
            selectLayerPreset(target.id, sf.sfId, preset)
        }
    }

    override fun onDevicesChanged(devices: List<MidiDeviceInfoUi>) {
        viewModelScope.launch(Dispatchers.Main) {
            midiDevices = devices
        }
    }

    private fun appendMidiLog(summary: String, channel: Int) {
        val entry = MidiLogEntry(++logCounter, timeFmt.format(Date()), summary, channel)
        midiLog.add(0, entry)
        if (midiLog.size > 40) midiLog.removeRange(40, midiLog.size)
    }

    fun armMidiLearn(type: MidiLearnTargetType, index: Int = 0) {
        midiLearnArmed = if (midiLearnArmed == (type to index)) null else (type to index)
        if (midiLearnArmed != null) {
            showToast("Mova um knob/fader/botão no seu controlador MIDI...")
        }
    }

    fun removeMidiMapping(mapping: MidiMapping) {
        midiMappings.remove(mapping)
    }

    // ============================================================
    // StageLab Layer Management
    // ============================================================
    fun addLayer() {
        if (layers.size >= 8) {
            showToast("Máximo de 8 camadas simultâneas")
            return
        }
        val usedCh = layers.map { it.channel }.toSet()
        val freeCh = (0..15).firstOrNull { it !in usedCh } ?: (layers.size % 16)
        val palette = listOf(0xFF00D4FF, 0xFF7C4DFF, 0xFF00E676, 0xFFFFB300, 0xFFFF4081, 0xFF40C4FF, 0xFFAEEA00, 0xFFE040FB)
        val firstSf = soundFonts.firstOrNull()
        val firstPreset = firstSf?.presets?.firstOrNull()
        val newLayer = StageLayer(
            id = nextLayerId++,
            name = "Layer ${layers.size + 1}",
            channel = freeCh,
            colorLong = palette[layers.size % palette.size],
            sfId = firstSf?.sfId ?: -1,
            sfName = firstSf?.displayName ?: "Nenhum",
            bank = firstPreset?.bank ?: 0,
            program = firstPreset?.program ?: 0,
            presetName = firstPreset?.name ?: "Sem Preset"
        )
        layers.add(newLayer)
        selectedLayerId = newLayer.id
        applyLayerToEngine(newLayer)
    }

    fun removeLayer(id: Int) {
        if (layers.size <= 1) return
        val target = layers.firstOrNull { it.id == id } ?: return
        NativeAudioEngine.cc(target.channel, 123, 0)
        layers.removeAll { it.id == id }
        if (selectedLayerId == id) selectedLayerId = layers.firstOrNull()?.id ?: 0
    }

    fun updateLayer(id: Int, transform: (StageLayer) -> StageLayer) {
        val idx = layers.indexOfFirst { it.id == id }
        if (idx < 0) return
        val prev = layers[idx]
        val updated = transform(prev)
        layers[idx] = updated
        // Re-apply all layers if solo state changed
        if (updated.solo != prev.solo) {
            layers.forEach { applyLayerToEngine(it) }
        } else {
            applyLayerToEngine(updated)
        }
    }

    fun toggleLayerSolo(id: Int) {
        val idx = layers.indexOfFirst { it.id == id }
        if (idx < 0) return
        layers[idx] = layers[idx].copy(solo = !layers[idx].solo)
        layers.forEach { applyLayerToEngine(it) }
    }

    fun selectLayerPreset(layerId: Int, sfId: Int, preset: Sf2Preset) {
        val sf = soundFonts.firstOrNull { it.sfId == sfId } ?: return
        updateLayer(layerId) {
            it.copy(
                sfId = sfId,
                sfName = sf.displayName.take(18),
                bank = preset.bank,
                program = preset.program,
                presetName = preset.name
            )
        }
    }

    // ============================================================
    // Infinite Worship Pads Controls
    // ============================================================
    fun togglePadPlay() {
        padPlaying = !padPlaying
        NativeAudioEngine.setPadKey(padKey, padMode)
        NativeAudioEngine.setPadPlaying(padPlaying)
    }

    fun selectPadKey(key: Int) {
        padKey = key.mod(12)
        NativeAudioEngine.setPadKey(padKey, padMode)
        if (!padPlaying) {
            padPlaying = true
            NativeAudioEngine.setPadPlaying(true)
        }
    }

    fun selectPadMode(mode: Int) {
        padMode = mode
        NativeAudioEngine.setPadKey(padKey, padMode)
    }

    fun selectPadTexture(tex: Int) {
        padTexture = tex
        NativeAudioEngine.setPadTexture(tex)
    }

    fun updatePadVolume(v: Float) {
        padVolume = v.coerceIn(0f, 1.2f)
        NativeAudioEngine.setPadVolume(padVolume)
    }

    fun updatePadCutoff(hz: Float) {
        padCutoffHz = hz.coerceIn(180f, 10000f)
        NativeAudioEngine.setPadCutoff(padCutoffHz)
    }

    fun updatePadShimmer(s: Float) {
        padShimmer = s.coerceIn(0f, 1f)
        NativeAudioEngine.setPadShimmer(padShimmer)
    }

    fun updatePadCrossfade(sec: Float) {
        padCrossfadeSec = sec.coerceIn(0.3f, 8f)
        NativeAudioEngine.setPadCrossfade(padCrossfadeSec)
    }

    // ============================================================
    // Drum Pads Controls
    // ============================================================
    fun hitDrumPad(index: Int, velocity: Float = 0.92f) {
        NativeAudioEngine.triggerDrumPad(index, velocity)
        if (index in drumHitPulse.indices) drumHitPulse[index] = System.currentTimeMillis()
    }

    fun selectDrumKit(kit: Int) {
        drumKit = kit
        NativeAudioEngine.setDrumKit(kit)
    }

    fun updateDrumMasterVolume(vol: Float) {
        drumMasterVolume = vol.coerceIn(0f, 1.3f)
        NativeAudioEngine.setDrumMasterVolume(drumMasterVolume)
    }

    fun updateDrumPad(index: Int, vol: Float, pan: Float, pitchSemi: Float) {
        if (index !in drumPads.indices) return
        drumPads[index] = drumPads[index].copy(volume = vol, pan = pan, pitchSemi = pitchSemi)
        NativeAudioEngine.setDrumPadParams(index, vol, pan, pitchSemi)
    }

    fun clearDrumPadSample(index: Int) {
        NativeAudioEngine.clearDrumWav(index)
        if (index in drumPads.indices) {
            drumPads[index] = drumPads[index].copy(customWavPath = null, customWavName = null)
        }
        showToast("Sample customizado removido")
    }

    // ============================================================
    // Metronome & ARP/SEQ Controls
    // ============================================================
    fun toggleMetronome() {
        metroPlaying = !metroPlaying
        NativeAudioEngine.setMetroBpm(bpm)
        NativeAudioEngine.setMetroTimeSig(beatsPerBar)
        NativeAudioEngine.setMetroSubdivision(metroSubdivision)
        NativeAudioEngine.setMetroVolume(metroVolume)
        NativeAudioEngine.setMetroPlaying(metroPlaying)
    }

    fun updateBpm(newBpm: Float) {
        bpm = newBpm.coerceIn(40f, 240f)
        NativeAudioEngine.setMetroBpm(bpm)
    }

    fun tapTempo() {
        val now = System.currentTimeMillis()
        if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2500) tapTimes.clear()
        tapTimes.add(now)
        if (tapTimes.size > 5) tapTimes.removeAt(0)
        if (tapTimes.size >= 2) {
            val diffs = tapTimes.zipWithNext { a, b -> b - a }
            val avg = diffs.average()
            if (avg > 200) updateBpm((60000.0 / avg).toFloat())
        }
    }

    fun updateTimeSig(beats: Int) {
        beatsPerBar = beats
        NativeAudioEngine.setMetroTimeSig(beats)
    }

    fun updateMetroSub(sub: Int) {
        metroSubdivision = sub
        NativeAudioEngine.setMetroSubdivision(sub)
    }

    fun updateMetroVol(vol: Float) {
        metroVolume = vol.coerceIn(0f, 1.2f)
        NativeAudioEngine.setMetroVolume(metroVolume)
    }

    fun applyArpPreset(preset: ArpSeqPreset) {
        arpPresetName = preset.name
        arpMode = preset.mode
        arpRateIndex = preset.rateIndex
        arpOctaves = preset.octaves
        arpGate = preset.gate
        for (i in 0 until 16) {
            arpSteps[i] = preset.steps.getOrElse(i) { false }
            arpStepAccents[i] = preset.stepAccents.getOrElse(i) { 0.75f }
            arpStepOffsets[i] = preset.stepOffsets.getOrElse(i) { 0 }
        }
    }

    fun clearArpLatch() {
        arpHeldNotes.clear()
    }

    // ============================================================
    // Master DSP & 8-Band EQ
    // ============================================================
    fun updateMasterVolume(v: Float) {
        masterVolume = v.coerceIn(0f, 1.25f)
        NativeAudioEngine.setMasterVolume(masterVolume)
    }

    fun updateMasterGainDb(db: Float) {
        masterGainDb = db.coerceIn(0f, 9f)
        NativeAudioEngine.setMasterGainDb(masterGainDb)
    }

    fun updateEqBand(idx: Int, db: Float) {
        if (idx !in 0..7) return
        eqBands[idx] = db.coerceIn(-12f, 12f)
        NativeAudioEngine.setEqBand(idx, eqBands[idx])
    }

    fun resetEq() {
        for (i in 0..7) updateEqBand(i, 0f)
    }

    fun updateMasterReverb(room: Float = masterReverbRoom, damp: Float = masterReverbDamp, wet: Float = masterReverbWet) {
        masterReverbRoom = room
        masterReverbDamp = damp
        masterReverbWet = wet
        NativeAudioEngine.setMasterReverb(room, damp, wet)
    }

    fun updateMasterDelay(sec: Float = masterDelaySec, fb: Float = masterDelayFeedback, mix: Float = masterDelayMix) {
        masterDelaySec = sec
        masterDelayFeedback = fb
        masterDelayMix = mix
        NativeAudioEngine.setMasterDelay(sec, fb, mix)
    }

    fun updateMasterChorus(depth: Float = masterChorusDepth, rate: Float = masterChorusRate, mix: Float = masterChorusMix) {
        masterChorusDepth = depth
        masterChorusRate = rate
        masterChorusMix = mix
        NativeAudioEngine.setMasterChorus(depth, rate, mix)
    }

    fun updateMasterDrive(d: Float) {
        masterDrive = d.coerceIn(0f, 1f)
        NativeAudioEngine.setMasterDrive(masterDrive)
    }

    // ============================================================
    // File Imports (SF2 / SF3 & Custom Drum WAV)
    // ============================================================
    fun importSoundFont(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                isLoadingSf2 = true
                showToast("Carregando arquivo SF2...")
            }
            try {
                val fileName = getDisplayName(uri) ?: "soundfont_${System.currentTimeMillis()}.sf2"
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val sfDir = File(ctx.filesDir, "soundfonts").apply { mkdirs() }
                val dest = File(sfDir, safeName)
                ctx.contentResolver.openInputStream(uri)?.use { inp ->
                    FileOutputStream(dest).use { out -> inp.copyTo(out) }
                } ?: throw IllegalStateException("Não foi possível abrir o arquivo")

                val sfId = NativeAudioEngine.loadSoundFont(dest.absolutePath)
                if (sfId < 0) throw IllegalStateException("Arquivo SF2 inválido ou corrompido")

                val presets = NativeAudioEngine.getPresets(sfId)
                val info = SoundFontInfo(
                    sfId = sfId,
                    displayName = dest.nameWithoutExtension,
                    filePath = dest.absolutePath,
                    isBuiltIn = false,
                    presets = presets
                )
                withContext(Dispatchers.Main) {
                    soundFonts.add(info)
                    // Auto-assign first preset to currently selected layer
                    val sel = layers.firstOrNull { it.id == selectedLayerId }
                    if (sel != null && presets.isNotEmpty()) {
                        selectLayerPreset(sel.id, sfId, presets.first())
                    }
                    showToast("SF2 carregado: ${info.displayName} (${presets.size} presets)")
                }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) {
                    showToast("Erro ao importar SF2: ${e.message}")
                }
            } finally {
                withContext(Dispatchers.Main) { isLoadingSf2 = false }
            }
        }
    }

    fun removeSoundFont(info: SoundFontInfo) {
        if (info.isBuiltIn) {
            showToast("O SoundFont inicial não pode ser removido")
            return
        }
        NativeAudioEngine.unloadSoundFont(info.sfId)
        try { File(info.filePath).delete() } catch (_: Throwable) {}
        soundFonts.remove(info)
        showToast("SF2 removido: ${info.displayName}")
    }

    fun importDrumWav(padIndex: Int, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val fileName = getDisplayName(uri) ?: "pad_$padIndex.wav"
                val dir = File(ctx.filesDir, "drums").apply { mkdirs() }
                val dest = File(dir, "pad_${padIndex}_${System.currentTimeMillis()}.wav")
                ctx.contentResolver.openInputStream(uri)?.use { inp ->
                    FileOutputStream(dest).use { out -> inp.copyTo(out) }
                } ?: throw IllegalStateException("Não foi possível ler o WAV")

                val ok = NativeAudioEngine.loadDrumWav(padIndex, dest.absolutePath)
                if (!ok) {
                    dest.delete()
                    throw IllegalStateException("Use WAV PCM 16 ou 24-bit")
                }
                withContext(Dispatchers.Main) {
                    if (padIndex in drumPads.indices) {
                        drumPads[padIndex] = drumPads[padIndex].copy(
                            customWavPath = dest.absolutePath,
                            customWavName = fileName.substringBeforeLast(".")
                        )
                    }
                    showToast("Sample carregado no Pad ${padIndex + 1}")
                }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) { showToast("Erro WAV: ${e.message}") }
            }
        }
    }

    private fun getDisplayName(uri: Uri): String? {
        return try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Throwable) { null }
    }

    // ============================================================
    // Live Sets / Presets Persistence
    // ============================================================
    fun saveCurrentSet(name: String) {
        val cleanName = name.trim().ifEmpty { "Set ${savedSets.size + 1}" }
        val set = LiveSet(
            name = cleanName,
            padKey = padKey,
            padMode = padMode,
            padTexture = padTexture,
            padVolume = padVolume,
            padCutoff = padCutoffHz,
            padShimmer = padShimmer,
            padCrossfade = padCrossfadeSec,
            bpm = bpm,
            beatsPerBar = beatsPerBar,
            drumKit = drumKit,
            masterVolume = masterVolume,
            masterGainDb = masterGainDb,
            masterReverbWet = masterReverbWet,
            masterDelayMix = masterDelayMix,
            masterChorusMix = masterChorusMix,
            masterDrive = masterDrive,
            eqBands = eqBands.toList(),
            layers = layers.toList(),
            midiMappings = midiMappings.toList()
        )
        savedSets.removeAll { it.name == cleanName }
        savedSets.add(0, set)
        persistSets()
        showToast("Set \"$cleanName\" salvo!")
    }

    fun loadSet(set: LiveSet) {
        padKey = set.padKey
        padMode = set.padMode
        padTexture = set.padTexture
        padVolume = set.padVolume
        padCutoffHz = set.padCutoff
        padShimmer = set.padShimmer
        padCrossfadeSec = set.padCrossfade
        bpm = set.bpm
        beatsPerBar = set.beatsPerBar
        drumKit = set.drumKit
        masterVolume = set.masterVolume
        masterGainDb = set.masterGainDb
        masterReverbWet = set.masterReverbWet
        masterDelayMix = set.masterDelayMix
        masterChorusMix = set.masterChorusMix
        masterDrive = set.masterDrive
        set.eqBands.forEachIndexed { i, db -> if (i in 0..7) eqBands[i] = db }

        layers.clear()
        val fallbackSf = soundFonts.firstOrNull()?.sfId ?: -1
        set.layers.forEach { saved ->
            val validSf = if (soundFonts.any { it.sfId == saved.sfId }) saved.sfId else fallbackSf
            layers.add(saved.copy(sfId = validSf))
        }
        selectedLayerId = layers.firstOrNull()?.id ?: 0
        midiMappings.clear()
        midiMappings.addAll(set.midiMappings)

        syncAllEngineParams()
        layers.forEach { applyLayerToEngine(it) }
        showToast("Set \"${set.name}\" carregado!")
    }

    fun deleteSet(set: LiveSet) {
        savedSets.remove(set)
        persistSets()
    }

    private fun persistSets() {
        prefs.edit().putString("saved_sets", gson.toJson(savedSets.toList())).apply()
    }

    private fun loadPreferences() {
        useSolfege = prefs.getBoolean("use_solfege", false)
        keepScreenOn = prefs.getBoolean("keep_screen_on", true)
        val json = prefs.getString("saved_sets", null)
        if (!json.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<LiveSet>>() {}.type
                val list: List<LiveSet> = gson.fromJson(json, type)
                savedSets.addAll(list)
            } catch (_: Throwable) {}
        }
    }

    fun toggleSolfege() {
        useSolfege = !useSolfege
        prefs.edit().putBoolean("use_solfege", useSolfege).apply()
    }

    fun toggleKeepScreenOn() {
        keepScreenOn = !keepScreenOn
        prefs.edit().putBoolean("keep_screen_on", keepScreenOn).apply()
    }

    fun showToast(msg: String) {
        statusMessage = msg
    }

    fun clearToast() {
        statusMessage = null
    }

    override fun onCleared() {
        telemetryJob?.cancel()
        arpJob?.cancel()
        midiManager.stop()
        NativeAudioEngine.stop()
        super.onCleared()
    }
}
