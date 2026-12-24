package com.padlab.studio.model

object MusicTheory {
    val NOTE_NAMES_EN = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val NOTE_NAMES_PT = arrayOf("Dó", "Dó#", "Ré", "Ré#", "Mi", "Fá", "Fá#", "Sol", "Sol#", "Lá", "Lá#", "Si")

    val KEY_NAMES_EN = NOTE_NAMES_EN
    val KEY_NAMES_PT = NOTE_NAMES_PT

    fun isBlackKey(midiNote: Int): Boolean {
        return when (midiNote.mod(12)) {
            1, 3, 6, 8, 10 -> true
            else -> false
        }
    }

    fun noteName(midiNote: Int, solfege: Boolean = false, showOctave: Boolean = true): String {
        val pc = midiNote.mod(12)
        val octave = (midiNote / 12) - 1
        val base = if (solfege) NOTE_NAMES_PT[pc] else NOTE_NAMES_EN[pc]
        return if (showOctave) "$base$octave" else base
    }

    fun pitchClassName(pc: Int, solfege: Boolean = false): String {
        val idx = pc.mod(12)
        return if (solfege) NOTE_NAMES_PT[idx] else NOTE_NAMES_EN[idx]
    }

    /**
     * Recognizes chords from a set of active MIDI notes (including slash chords like G/B).
     */
    fun detectChord(activeNotes: Set<Int>, solfege: Boolean = false): String {
        if (activeNotes.isEmpty()) return "—"
        val sorted = activeNotes.sorted()
        val bassPc = sorted.first().mod(12)
        val pcs = sorted.map { it.mod(12) }.toSet()

        if (pcs.size == 1) {
            return pitchClassName(bassPc, solfege)
        }
        if (pcs.size == 2) {
            val second = pcs.first { it != bassPc }
            val interval = (second - bassPc).mod(12)
            val root = pitchClassName(bassPc, solfege)
            return when (interval) {
                7 -> "${root}5"
                4 -> root
                3 -> "${root}m"
                else -> "$root + ${pitchClassName(second, solfege)}"
            }
        }

        // Templates ordered by specificity / popularity in worship
        val patterns = listOf(
            // Triads & power/sus
            setOf(0, 4, 7) to "",
            setOf(0, 3, 7) to "m",
            setOf(0, 5, 7) to "sus4",
            setOf(0, 2, 7) to "sus2",
            setOf(0, 3, 6) to "dim",
            setOf(0, 4, 8) to "aug",
            // 7ths
            setOf(0, 4, 7, 11) to "maj7",
            setOf(0, 4, 7, 10) to "7",
            setOf(0, 3, 7, 10) to "m7",
            setOf(0, 3, 7, 11) to "mMaj7",
            setOf(0, 3, 6, 10) to "m7b5",
            setOf(0, 3, 6, 9) to "dim7",
            // 6ths & add9
            setOf(0, 4, 7, 9) to "6",
            setOf(0, 3, 7, 9) to "m6",
            setOf(0, 2, 4, 7) to "add9",
            setOf(0, 2, 3, 7) to "m(add9)",
            setOf(0, 4, 5, 7) to "add4",
            // 9ths & extended
            setOf(0, 2, 4, 7, 11) to "maj9",
            setOf(0, 2, 4, 7, 10) to "9",
            setOf(0, 2, 3, 7, 10) to "m9",
            setOf(0, 4, 7, 9, 2) to "6/9",
            setOf(0, 5, 7, 10) to "7sus4",
            setOf(0, 2, 5, 7, 10) to "9sus4",
            // Omitted 5th voicings
            setOf(0, 4, 11) to "maj7",
            setOf(0, 4, 10) to "7",
            setOf(0, 3, 10) to "m7",
            setOf(0, 2, 4, 11) to "maj9",
            setOf(0, 2, 3, 10) to "m9",
            setOf(0, 2, 4, 10) to "9",
            setOf(0, 4, 7, 2) to "add9"
        )

        // Prefer root == bass note first
        var bestMatch: Pair<Int, String>? = null
        var bestScore = -1

        for (rootCandidate in pcs) {
            val normalized = pcs.map { (it - rootCandidate).mod(12) }.toSet()
            for ((pattern, suffix) in patterns) {
                if (normalized == pattern) {
                    val score = (if (rootCandidate == bassPc) 100 else 60) + (10 - suffix.length)
                    if (score > bestScore) {
                        bestScore = score
                        bestMatch = rootCandidate to suffix
                    }
                }
            }
        }

        if (bestMatch != null) {
            val (root, suffix) = bestMatch
            val chordName = pitchClassName(root, solfege) + suffix
            return if (root != bassPc) {
                "$chordName/${pitchClassName(bassPc, solfege)}"
            } else chordName
        }

        // Fallback: partial subset match (find richest matching chord)
        var fallback: Pair<Int, String>? = null
        for (rootCandidate in listOf(bassPc) + pcs.filter { it != bassPc }) {
            val normalized = pcs.map { (it - rootCandidate).mod(12) }.toSet()
            val match = patterns.firstOrNull { (pat, _) -> pat.size >= 3 && pat.all { it in normalized } }
            if (match != null) {
                fallback = rootCandidate to match.second
                break
            }
        }
        return if (fallback != null) {
            val name = pitchClassName(fallback.first, solfege) + fallback.second
            if (fallback.first != bassPc) "$name/${pitchClassName(bassPc, solfege)}" else name
        } else {
            pcs.take(4).joinToString("·") { pitchClassName(it, solfege) }
        }
    }
}
