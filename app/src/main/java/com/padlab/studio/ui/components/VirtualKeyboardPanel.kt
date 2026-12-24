package com.padlab.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.padlab.studio.MainViewModel
import com.padlab.studio.model.MusicTheory
import com.padlab.studio.ui.theme.PadColors
import kotlin.math.roundToInt

/**
 * Interactive Multi-Touch Virtual Keyboard + Real-time Physical MIDI Controller Visualizer.
 * Clearly shows pressed keys, sustained pedal notes, note names (EN/PT), chord detection,
 * layer split ranges, pitch bend, modulation wheel, and octave navigation.
 */
@Composable
fun VirtualKeyboardPanel(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val startNote = ((vm.keyboardStartOctave + 1) * 12).coerceIn(24, 96)
    val totalSemitones = vm.keyboardOctaves * 12 + 1 // Include top C
    val endNote = (startNote + totalSemitones - 1).coerceAtMost(108)
    val visibleNotes = (startNote..endNote).toList()
    val whiteNotes = visibleNotes.filter { !MusicTheory.isBlackKey(it) }
    val allActive = vm.allActiveNotes.sorted()

    val notesBelow = allActive.filter { it < startNote }
    val notesAbove = allActive.filter { it > endNote }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PadColors.BgSurface)
            .border(width = 1.dp, color = PadColors.Border)
    ) {
        // 1. Real-time Active Notes & Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C101A))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Chord Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (allActive.isNotEmpty()) PadColors.Cyan.copy(alpha = 0.2f) else PadColors.Card)
                    .border(
                        1.dp,
                        if (allActive.isNotEmpty()) PadColors.Cyan else PadColors.Border,
                        RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = vm.detectedChord,
                    color = if (allActive.isNotEmpty()) PadColors.Cyan else PadColors.TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Live Played Note Chips (scroll horizontally)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (allActive.isEmpty()) {
                    Text(
                        text = if (vm.midiDevices.any { it.isConnected })
                            "Toque no controlador MIDI ou no teclado virtual..."
                        else
                            "Toque nas teclas abaixo • Conecte um teclado MIDI USB/BLE",
                        color = PadColors.TextMuted,
                        fontSize = 10.sp
                    )
                } else {
                    allActive.forEach { midi ->
                        val isPhysical = midi in vm.physicalPressedNotes
                        val isSustained = midi in vm.sustainedNotes && !isPhysical && midi !in vm.virtualPressedNotes
                        val chipColor = when {
                            isPhysical -> PadColors.Cyan
                            isSustained -> PadColors.Amber
                            else -> PadColors.Emerald
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(chipColor.copy(alpha = 0.22f))
                                .border(1.dp, chipColor, RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = MusicTheory.noteName(midi, vm.useSolfege, true),
                                color = chipColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Sustain Pedal Toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (vm.sustainPedalDown) PadColors.Amber.copy(alpha = 0.28f) else PadColors.Card)
                    .border(
                        1.dp,
                        if (vm.sustainPedalDown) PadColors.Amber else PadColors.Border,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { vm.toggleSustainPedal(!vm.sustainPedalDown) }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "SUS",
                    color = if (vm.sustainPedalDown) PadColors.Amber else PadColors.TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Notation toggle (C vs Dó)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(PadColors.Card)
                    .border(1.dp, PadColors.Border, RoundedCornerShape(6.dp))
                    .clickable { vm.toggleSolfege() }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (vm.useSolfege) "Dó" else "C",
                    color = PadColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Collapse / Expand Button
            Icon(
                imageVector = if (vm.keyboardExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                contentDescription = "Expandir/Recolher",
                tint = PadColors.TextSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { vm.keyboardExpanded = !vm.keyboardExpanded }
            )
        }

        if (vm.keyboardExpanded) {
            // 2. Octave & Zoom Mini Strip + Out-of-Range Physical Note Indicators
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PadColors.BgDeep)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Out of range left indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.widthIn(min = 52.dp)
                ) {
                    if (notesBelow.isNotEmpty()) {
                        Text(
                            text = "◄ ${MusicTheory.noteName(notesBelow.last(), vm.useSolfege)}",
                            color = PadColors.Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Octave Shift Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmallStepButton(icon = Icons.Default.Remove) {
                        if (vm.keyboardStartOctave > 1) vm.keyboardStartOctave--
                    }
                    Text(
                        text = "${MusicTheory.noteName(startNote, vm.useSolfege)}–${MusicTheory.noteName(endNote, vm.useSolfege)}",
                        color = PadColors.TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    SmallStepButton(icon = Icons.Default.Add) {
                        if (vm.keyboardStartOctave + vm.keyboardOctaves < 8) vm.keyboardStartOctave++
                    }

                    Spacer(Modifier.width(8.dp))

                    // Octave Zoom pills
                    listOf(1, 2, 3, 4).forEach { oct ->
                        val active = vm.keyboardOctaves == oct
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) PadColors.Violet else PadColors.Card)
                                .clickable {
                                    vm.keyboardOctaves = oct
                                    if (vm.keyboardStartOctave + oct > 8) {
                                        vm.keyboardStartOctave = (8 - oct).coerceAtLeast(1)
                                    }
                                }
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "${oct}O",
                                color = if (active) Color.White else PadColors.TextSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Out of range right indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.widthIn(min = 52.dp)
                ) {
                    if (notesAbove.isNotEmpty()) {
                        Text(
                            text = "${MusicTheory.noteName(notesAbove.first(), vm.useSolfege)} ►",
                            color = PadColors.Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Pitch/Mod Wheels + Multi-Touch Interactive Piano Canvas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Compact Pitch Bend Wheel
                VerticalWheelStrip(
                    label = "PB",
                    value = (vm.pitchBendNorm + 1f) * 0.5f,
                    color = PadColors.Violet,
                    springCenter = true,
                    onValueChange = { norm -> vm.setVirtualPitchBend(norm * 2f - 1f) },
                    modifier = Modifier
                        .width(24.dp)
                        .fillMaxHeight()
                )

                // Compact Modulation Wheel
                VerticalWheelStrip(
                    label = "MD",
                    value = vm.modWheelNorm,
                    color = PadColors.Cyan,
                    springCenter = false,
                    onValueChange = { norm -> vm.setVirtualModWheel(norm) },
                    modifier = Modifier
                        .width(24.dp)
                        .fillMaxHeight()
                )

                // Multi-Touch Piano Keys Canvas
                PianoKeyboardCanvas(
                    vm = vm,
                    startNote = startNote,
                    endNote = endNote,
                    whiteNotes = whiteNotes,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun SmallStepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PadColors.CardElevated)
            .border(1.dp, PadColors.Border, RoundedCornerShape(4.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = PadColors.TextPrimary, modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun VerticalWheelStrip(
    label: String,
    value: Float,
    color: Color,
    springCenter: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(PadColors.BgDeep)
            .border(1.dp, PadColors.Border, RoundedCornerShape(5.dp))
            .pointerInput(springCenter) {
                detectDragGestures(
                    onDragEnd = { if (springCenter) onValueChange(0.5f) },
                    onDragCancel = { if (springCenter) onValueChange(0.5f) },
                    onDrag = { change, _ ->
                        val norm = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                        onValueChange(norm)
                    }
                )
            }
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val trackX = size.width / 2f
                drawLine(
                    color = PadColors.Border,
                    start = Offset(trackX, 4f),
                    end = Offset(trackX, size.height - 4f),
                    strokeWidth = 3f
                )
                val y = (1f - value.coerceIn(0f, 1f)) * (size.height - 14f) + 7f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(1f, y - 6f),
                    size = Size(size.width - 2f, 12f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
        Text(
            text = label,
            color = PadColors.TextMuted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PianoKeyboardCanvas(
    vm: MainViewModel,
    startNote: Int,
    endNote: Int,
    whiteNotes: List<Int>,
    modifier: Modifier = Modifier
) {
    val whiteCount = whiteNotes.size.coerceAtLeast(1)
    val activePointers = remember { mutableStateMapOf<PointerId, Int>() }

    // Map key geometry for accurate hit testing (black keys take priority!)
    fun findNoteAt(pos: Offset, width: Float, height: Float): Int? {
        if (width <= 0f || height <= 0f) return null
        val whiteW = width / whiteCount
        val blackW = whiteW * 0.62f
        val blackH = height * 0.61f

        if (pos.y <= blackH) {
            var wIdx = 0
            for (midi in startNote..endNote) {
                if (!MusicTheory.isBlackKey(midi)) {
                    wIdx++
                } else {
                    val leftX = wIdx * whiteW - blackW / 2f
                    if (pos.x in leftX..(leftX + blackW)) {
                        return midi
                    }
                }
            }
        }
        val idx = (pos.x / whiteW).toInt().coerceIn(0, whiteNotes.lastIndex)
        return whiteNotes[idx]
    }

    val physicalNotes = vm.physicalPressedNotes
    val virtualNotes = vm.virtualPressedNotes
    val sustainedNotes = vm.sustainedNotes
    val velocities = vm.noteVelocities
    val showLabels = vm.showKeyLabels
    val solfege = vm.useSolfege
    val activeLayers = vm.layers.filter { it.enabled && !it.muted }

    // Pre-allocate Android Paint objects outside draw
    val whiteTextPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }
    val blackTextPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black)
            .pointerInput(startNote, endNote, whiteCount) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val stillPressed = mutableSetOf<PointerId>()

                        for (change in event.changes) {
                            if (change.pressed) {
                                stillPressed.add(change.id)
                                val note = findNoteAt(change.position, w, h)
                                val prev = activePointers[change.id]
                                if (note != null && note != prev) {
                                    if (prev != null) {
                                        activePointers.remove(change.id)
                                        if (!activePointers.containsValue(prev)) vm.virtualKeyUp(prev)
                                    }
                                    activePointers[change.id] = note
                                    // Y position gives velocity expression!
                                    val vel = (55 + (change.position.y / h) * 70f).roundToInt().coerceIn(50, 127)
                                    vm.virtualKeyDown(note, vel)
                                }
                                change.consume()
                            } else {
                                val prev = activePointers.remove(change.id)
                                if (prev != null && !activePointers.containsValue(prev)) {
                                    vm.virtualKeyUp(prev)
                                }
                            }
                        }

                        // Cleanup any lost pointers
                        val dropped = activePointers.keys.filter { it !in stillPressed }
                        for (pid in dropped) {
                            val n = activePointers.remove(pid)
                            if (n != null && !activePointers.containsValue(n)) {
                                vm.virtualKeyUp(n)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val whiteW = size.width / whiteCount
            val blackW = whiteW * 0.62f
            val blackH = size.height * 0.61f
            val topSplitBarH = 6.dp.toPx()

            // 1. Draw Layer Split Range Bars across the top edge
            activeLayers.forEachIndexed { idx, layer ->
                if (layer.maxKey >= startNote && layer.minKey <= endNote) {
                    val normMin = ((layer.minKey - startNote).toFloat() / (endNote - startNote + 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                    val normMax = ((layer.maxKey - startNote + 1).toFloat() / (endNote - startNote + 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                    val barY = (idx * 2f).coerceAtMost(topSplitBarH - 2f)
                    drawRect(
                        color = Color(layer.colorLong).copy(alpha = 0.85f),
                        topLeft = Offset(normMin * size.width, barY),
                        size = Size((normMax - normMin) * size.width, 2.2f)
                    )
                }
            }

            val keyTop = topSplitBarH
            val keyH = size.height - keyTop

            // 2. Draw White Keys
            whiteNotes.forEachIndexed { idx, midi ->
                val x = idx * whiteW
                val isPhys = midi in physicalNotes
                val isVirt = midi in virtualNotes
                val isSust = midi in sustainedNotes && !isPhys && !isVirt
                val isPressed = isPhys || isVirt || isSust
                val vel = (velocities[midi] ?: 100) / 127f

                val fillColor = when {
                    isPhys -> Brush.verticalGradient(listOf(Color(0xFF80EAFF), PadColors.Cyan))
                    isVirt -> Brush.verticalGradient(listOf(Color(0xFF80FFBA), PadColors.Emerald))
                    isSust -> Brush.verticalGradient(listOf(Color(0xFFFFE082), PadColors.Amber))
                    else -> Brush.verticalGradient(listOf(Color(0xFFF3F6FC), Color(0xFFD9E1EF)))
                }

                drawRoundRect(
                    brush = fillColor,
                    topLeft = Offset(x + 1f, keyTop),
                    size = Size(whiteW - 2f, keyH - 1f),
                    cornerRadius = CornerRadius(5f, 5f)
                )

                // Pressed velocity glow indicator bar
                if (isPressed) {
                    val glowColor = when {
                        isPhys -> Color(0xFF007799)
                        isVirt -> Color(0xFF007A3D)
                        else -> Color(0xFF8C5B00)
                    }
                    drawRect(
                        color = glowColor,
                        topLeft = Offset(x + 3f, size.height - 6.dp.toPx()),
                        size = Size((whiteW - 6f) * vel.coerceIn(0.3f, 1f), 4.dp.toPx())
                    )
                }

                // White key note name label
                if (showLabels) {
                    val isC = midi.mod(12) == 0
                    val fontSize = when {
                        whiteW >= 46f -> 12.sp.toPx()
                        whiteW >= 30f -> 10.sp.toPx()
                        else -> 8.5.sp.toPx()
                    }
                    whiteTextPaint.textSize = fontSize
                    whiteTextPaint.color = when {
                        isPressed -> android.graphics.Color.BLACK
                        isC -> android.graphics.Color.rgb(0, 110, 160)
                        else -> android.graphics.Color.rgb(70, 82, 102)
                    }
                    val label = if (isC || whiteW >= 34f) {
                        MusicTheory.noteName(midi, solfege, showOctave = isC || whiteW >= 48f)
                    } else {
                        MusicTheory.noteName(midi, solfege, showOctave = false)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        x + whiteW / 2f,
                        size.height - (if (isPressed) 11.dp.toPx() else 8.dp.toPx()),
                        whiteTextPaint
                    )
                }
            }

            // 3. Draw Black Keys
            var wIdx = 0
            for (midi in startNote..endNote) {
                if (!MusicTheory.isBlackKey(midi)) {
                    wIdx++
                } else {
                    val leftX = wIdx * whiteW - blackW / 2f
                    val isPhys = midi in physicalNotes
                    val isVirt = midi in virtualNotes
                    val isSust = midi in sustainedNotes && !isPhys && !isVirt
                    val isPressed = isPhys || isVirt || isSust

                    val brush = when {
                        isPhys -> Brush.verticalGradient(listOf(Color(0xFF0099CC), PadColors.Cyan))
                        isVirt -> Brush.verticalGradient(listOf(Color(0xFF00A854), PadColors.Emerald))
                        isSust -> Brush.verticalGradient(listOf(Color(0xFFC47F00), PadColors.Amber))
                        else -> Brush.verticalGradient(listOf(Color(0xFF283142), Color(0xFF0E121A)))
                    }

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(leftX, keyTop),
                        size = Size(blackW, blackH - keyTop),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    drawRoundRect(
                        color = if (isPressed) Color.White.copy(alpha = 0.7f) else Color(0xFF3E4C66),
                        topLeft = Offset(leftX + 1f, keyTop),
                        size = Size(blackW - 2f, blackH - keyTop),
                        cornerRadius = CornerRadius(5f, 5f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f)
                    )

                    // Black key label
                    if (showLabels && blackW >= 18f) {
                        val bFont = if (blackW >= 32f) 9.5.sp.toPx() else 7.5.sp.toPx()
                        blackTextPaint.textSize = bFont
                        blackTextPaint.color = if (isPressed) android.graphics.Color.BLACK else android.graphics.Color.rgb(200, 212, 232)
                        val lbl = MusicTheory.noteName(midi, solfege, showOctave = false)
                        drawContext.canvas.nativeCanvas.drawText(
                            lbl,
                            leftX + blackW / 2f,
                            blackH - 7.dp.toPx(),
                            blackTextPaint
                        )
                    }
                }
            }
        }
    }
}
