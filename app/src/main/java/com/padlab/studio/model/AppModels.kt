package com.padlab.studio.model

enum class MainTab(val title: String) {
    PADS("Pads"),
    STAGELAB("StageLab"),
    DRUMS("Drums"),
    ARP_CLICK("ARP/Click"),
    SETTINGS("Sets/Config")
}

data class Sf2Preset(
    val bank: Int,
    val program: Int,
    val name: String
) {
    val label: String get() = "%03d:%03d %s".format(bank, program, name)
}

data class SoundFontInfo(
    val sfId: Int,
    val displayName: String,
    val filePath: String,
    val isBuiltIn: Boolean = false,
    val presets: List<Sf2Preset> = emptyList()
)

data class StageLayer(
    val id: Int,
    val name: String,
    val channel: Int, // 0..15 FluidSynth MIDI channel
    val colorLong: Long,
    val enabled: Boolean = true,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val sfId: Int = -1,
    val sfName: String = "PadLab Starter",
    val bank: Int = 0,
    val program: Int = 0,
    val presetName: String = "Grand Piano",
    val volume: Float = 0.85f,
    val pan: Float = 0.5f,          // 0..1 (0.5 center)
    val expression: Float = 1.0f,
    val octave: Int = 0,            // -2..+2
    val transpose: Int = 0,         // -12..+12
    val minKey: Int = 21,           // A0
    val maxKey: Int = 108,          // C8
    val midiChannelFilter: Int = -1,// -1 = Omni/ALL, 0..15 specific
    val cutoff: Float = 1.0f,       // 0..1 -> CC74
    val reverbSend: Float = 0.45f,  // 0..1 -> CC91
    val chorusSend: Float = 0.25f,  // 0..1 -> CC93
    val attackCc: Float = 0.0f,     // CC73
    val releaseCc: Float = 0.3f,    // CC72
    val fxType: String = "Nenhum",  // Chorus, Tremolo, AutoPan, Drive, Leslie
    val activityLevel: Float = 0f
)

data class DrumPadModel(
    val index: Int,
    val name: String,
    val shortLabel: String,
    val colorLong: Long,
    val volume: Float = 1.0f,
    val pan: Float = 0.0f,
    val pitchSemi: Float = 0.0f,
    val customWavPath: String? = null,
    val customWavName: String? = null
)

data class MidiDeviceInfoUi(
    val id: Int,
    val name: String,
    val manufacturer: String,
    val typeLabel: String, // USB / Bluetooth / Virtual
    val isConnected: Boolean
)

data class MidiLogEntry(
    val id: Long,
    val time: String,
    val summary: String,
    val channel: Int
)

enum class MidiLearnTargetType(val label: String) {
    LAYER_VOLUME("Volume Layer"),
    LAYER_CUTOFF("Cutoff Layer"),
    LAYER_TOGGLE("Ligar/Desligar Layer"),
    PAD_VOLUME("Volume Pad Infinito"),
    PAD_CUTOFF("Cutoff Pad"),
    MASTER_VOLUME("Volume Master"),
    MASTER_GAIN("Ganho Master (+9dB)"),
    DRUM_MASTER("Volume Drums")
}

data class MidiMapping(
    val cc: Int,
    val channel: Int = -1, // -1 = any
    val targetType: MidiLearnTargetType,
    val targetIndex: Int = 0,
    val label: String
)

enum class ArpMode(val label: String) {
    OFF("Off"),
    UP("Subida"),
    DOWN("Descida"),
    UP_DOWN("Vai e Volta"),
    RANDOM("Aleatório"),
    CHORD("Pulso Acorde")
}

data class ArpSeqPreset(
    val name: String,
    val category: String,
    val mode: ArpMode,
    val rateIndex: Int, // 0=1/4, 1=1/8, 2=1/8T, 3=1/16
    val octaves: Int,
    val gate: Float,
    val steps: List<Boolean>,
    val stepAccents: List<Float>,
    val stepOffsets: List<Int>
)

data class LiveSet(
    val name: String,
    val padKey: Int,
    val padMode: Int,
    val padTexture: Int,
    val padVolume: Float,
    val padCutoff: Float,
    val padShimmer: Float,
    val padCrossfade: Float,
    val bpm: Float,
    val beatsPerBar: Int,
    val drumKit: Int,
    val masterVolume: Float,
    val masterGainDb: Float,
    val masterReverbWet: Float,
    val masterDelayMix: Float,
    val masterChorusMix: Float,
    val masterDrive: Float,
    val eqBands: List<Float>,
    val layers: List<StageLayer>,
    val midiMappings: List<MidiMapping>
)

object FactoryContent {
    val PAD_TEXTURES = listOf(
        "Warm Worship",
        "Shimmer",
        "Airy Sky",
        "Analog Brass",
        "Deep Sub",
        "Glass Horizon"
    )

    val PAD_MODES = listOf("Maior", "Menor", "5ª Aberta")

    val DRUM_KITS = listOf(
        "Worship Acoustic",
        "Worship 808",
        "Cinematic Epic",
        "Electronic Pulse"
    )

    val FX_TYPES = listOf("Nenhum", "Chorus", "Tremolo", "Auto-Pan", "Drive", "Leslie")

    val EQ_LABELS = listOf("63", "125", "250", "500", "1k", "2k", "4k", "8k")

    val ARP_RATES = listOf("1/4", "1/8", "1/8T", "1/16")

    fun defaultDrumPads(): List<DrumPadModel> = listOf(
        DrumPadModel(0, "Kick", "KICK", 0xFF00D4FF),
        DrumPadModel(1, "Snare", "SNR", 0xFFFF5252),
        DrumPadModel(2, "Clap", "CLAP", 0xFFFF9100),
        DrumPadModel(3, "Hi-Hat Cl", "HHC", 0xFFFFEA00),
        DrumPadModel(4, "Hi-Hat Op", "HHO", 0xFFFFD600),
        DrumPadModel(5, "Tom Alto", "TOM1", 0xFF7C4DFF),
        DrumPadModel(6, "Tom Médio", "TOM2", 0xFF651FFF),
        DrumPadModel(7, "Surdo", "TOM3", 0xFF536DFE),
        DrumPadModel(8, "Crash", "CRSH", 0xFF00E676),
        DrumPadModel(9, "Ride", "RIDE", 0xFF1DE9B6),
        DrumPadModel(10, "Sub Boom", "BOOM", 0xFFD500F9),
        DrumPadModel(11, "Swell Cym", "SWLL", 0xFF40C4FF),
        DrumPadModel(12, "Rimshot", "RIM", 0xFFFF6E40),
        DrumPadModel(13, "Shaker", "SHK", 0xFFAEEA00),
        DrumPadModel(14, "Tambourine", "TAMB", 0xFF69F0AE),
        DrumPadModel(15, "Impact 808", "808", 0xFFFF4081),
    )

    /** 24 Worship ARP/SEQ presets inspired by PadLab WAVE 3 */
    fun arpSeqPresets(): List<ArpSeqPreset> {
        val all16 = List(16) { true }
        val eighths = List(16) { it % 2 == 0 }
        val quarters = List(16) { it % 4 == 0 }
        val syncop = listOf(true,false,false,true,false,false,true,false,true,false,true,false,false,true,false,false)
        val worshipPulse = listOf(true,false,true,true,false,true,false,true,true,false,true,false,true,true,false,true)
        val flatAcc = List(16) { if (it % 4 == 0) 1.0f else 0.72f }
        val zeroOff = List(16) { 0 }

        return listOf(
            ArpSeqPreset("Worship Pulse 1/8", "Pulse", ArpMode.CHORD, 1, 1, 0.55f, eighths, flatAcc, zeroOff),
            ArpSeqPreset("Skyline Arp Up", "Arp", ArpMode.UP, 3, 2, 0.65f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Cathedral Rise", "Arp", ArpMode.UP, 1, 3, 0.80f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Ocean Waves", "Arp", ArpMode.UP_DOWN, 1, 2, 0.75f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Hillsong 16th", "Pulse", ArpMode.CHORD, 3, 1, 0.42f, worshipPulse, flatAcc, zeroOff),
            ArpSeqPreset("Anthem Stabs", "Seq", ArpMode.CHORD, 1, 1, 0.35f, syncop, flatAcc, zeroOff),
            ArpSeqPreset("Shimmer Cascade", "Arp", ArpMode.DOWN, 3, 2, 0.60f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Heartbeat 1/4", "Pulse", ArpMode.CHORD, 0, 1, 0.50f, quarters, flatAcc, zeroOff),
            ArpSeqPreset("Bethel Arp", "Arp", ArpMode.UP_DOWN, 3, 2, 0.55f, worshipPulse, flatAcc, zeroOff),
            ArpSeqPreset("Ambient Spark", "Arp", ArpMode.RANDOM, 1, 2, 0.72f, eighths, flatAcc, zeroOff),
            ArpSeqPreset("Glow Sequence", "Seq", ArpMode.CHORD, 3, 1, 0.50f, syncop, flatAcc, listOf(0,0,0,12,0,0,7,0,0,0,12,0,0,7,0,0)),
            ArpSeqPreset("Revival Drive", "Pulse", ArpMode.CHORD, 3, 1, 0.38f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Grace Steps", "Seq", ArpMode.UP, 1, 1, 0.68f, eighths, flatAcc, listOf(0,0,7,0,12,0,7,0,0,0,4,0,12,0,7,0)),
            ArpSeqPreset("Triplet Motion", "Arp", ArpMode.UP_DOWN, 2, 2, 0.62f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Dawn Arp", "Arp", ArpMode.UP, 1, 2, 0.85f, syncop, flatAcc, zeroOff),
            ArpSeqPreset("Echo Fifths", "Seq", ArpMode.CHORD, 1, 1, 0.58f, eighths, flatAcc, listOf(0,0,7,0,0,0,12,0,0,0,7,0,0,0,12,0)),
            ArpSeqPreset("Night Sky", "Arp", ArpMode.RANDOM, 3, 3, 0.45f, worshipPulse, flatAcc, zeroOff),
            ArpSeqPreset("Sub Bass Pulse", "Pulse", ArpMode.CHORD, 1, 1, 0.60f, eighths, List(16) { if (it % 2 == 0) 0.95f else 0.5f }, zeroOff),
            ArpSeqPreset("Glory Pluck", "Seq", ArpMode.UP, 3, 2, 0.35f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Horizon Drift", "Arp", ArpMode.DOWN, 1, 2, 0.90f, quarters, flatAcc, zeroOff),
            ArpSeqPreset("Praise Arp Fast", "Arp", ArpMode.UP_DOWN, 3, 3, 0.48f, all16, flatAcc, zeroOff),
            ArpSeqPreset("Silent Prayer", "Pulse", ArpMode.CHORD, 0, 1, 0.95f, quarters, List(16) { 0.5f }, zeroOff),
            ArpSeqPreset("Electro Worship", "Seq", ArpMode.CHORD, 3, 1, 0.28f, listOf(true,true,false,true,true,false,true,true,true,true,false,true,false,true,true,false), flatAcc, zeroOff),
            ArpSeqPreset("Crown Arp", "Arp", ArpMode.UP, 2, 2, 0.55f, all16, flatAcc, zeroOff)
        )
    }
}
