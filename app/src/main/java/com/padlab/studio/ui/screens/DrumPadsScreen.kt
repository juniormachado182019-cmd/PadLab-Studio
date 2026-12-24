package com.padlab.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.padlab.studio.MainViewModel
import com.padlab.studio.model.FactoryContent
import com.padlab.studio.ui.theme.PadColors
import kotlinx.coroutines.delay

@Composable
fun DrumPadsScreen(
    vm: MainViewModel,
    onImportDrumWav: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Kit selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FactoryContent.DRUM_KITS.forEachIndexed { idx, kit ->
                val sel = vm.drumKit == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) PadColors.Cyan.copy(alpha = 0.22f) else PadColors.Card)
                        .border(1.dp, if (sel) PadColors.Cyan else PadColors.Border, RoundedCornerShape(10.dp))
                        .clickable { vm.selectDrumKit(idx) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        kit,
                        color = if (sel) PadColors.Cyan else PadColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Master Drum Volume
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PadColors.Card)
                .border(1.dp, PadColors.Border, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Volume Drums", color = PadColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Slider(
                value = vm.drumMasterVolume,
                onValueChange = { vm.updateDrumMasterVolume(it) },
                valueRange = 0f..1.3f,
                colors = SliderDefaults.colors(thumbColor = PadColors.Cyan, activeTrackColor = PadColors.Cyan),
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
            )
            Text(
                "${(vm.drumMasterVolume * 100).toInt()}%",
                color = PadColors.Cyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // 4 x 4 Multi-touch Drum Pads Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val idx = row * 4 + col
                        val pad = vm.drumPads[idx]
                        val accent = Color(pad.colorLong)
                        var lit by remember { mutableStateOf(false) }
                        val pulse = vm.drumHitPulse[idx]
                        LaunchedEffect(pulse) {
                            if (pulse > 0L) {
                                lit = true
                                delay(140)
                                lit = false
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(78.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (lit) Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f)))
                                    else Brush.verticalGradient(listOf(PadColors.CardElevated, PadColors.Card))
                                )
                                .border(
                                    width = if (lit) 2.dp else 1.5.dp,
                                    color = if (lit) Color.White else accent.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .pointerInput(idx) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            for (ch in event.changes) {
                                                if (ch.pressed && !ch.previousPressed) {
                                                    val vel = (0.55f + (ch.position.y / size.height).coerceIn(0f, 1f) * 0.45f)
                                                    vm.hitDrumPad(idx, vel)
                                                    ch.consume()
                                                }
                                            }
                                        }
                                    }
                                }
                                .padding(8.dp)
                        ) {
                            // Edit icon top-right
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Editar",
                                tint = if (lit) Color.Black else PadColors.TextMuted,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(14.dp)
                                    .clickable {
                                        vm.editingDrumPadIndex = if (vm.editingDrumPadIndex == idx) null else idx
                                    }
                            )

                            Column(
                                modifier = Modifier.align(Alignment.CenterStart)
                            ) {
                                Text(
                                    text = pad.shortLabel,
                                    color = if (lit) Color.Black else accent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = pad.customWavName ?: pad.name,
                                    color = if (lit) Color.Black.copy(alpha = 0.8f) else PadColors.TextSecondary,
                                    fontSize = 9.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Drum Pad Inspector (Volume, Pitch, Pan, Custom WAV Import)
        val editIdx = vm.editingDrumPadIndex
        if (editIdx != null && editIdx in vm.drumPads.indices) {
            val pad = vm.drumPads[editIdx]
            val accent = Color(pad.colorLong)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PadColors.BgSurface)
                    .border(1.5.dp, accent, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "PAD ${editIdx + 1}: ${pad.name}",
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PadColors.Cyan.copy(alpha = 0.2f))
                                .border(1.dp, PadColors.Cyan, RoundedCornerShape(6.dp))
                                .clickable { onImportDrumWav(editIdx) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.AudioFile, null, tint = PadColors.Cyan, modifier = Modifier.size(13.dp))
                                Text("Importar .WAV", color = PadColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (pad.customWavPath != null) {
                            Text(
                                "Limpar",
                                color = PadColors.Red,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .clickable { vm.clearDrumPadSample(editIdx) }
                            )
                        }
                    }
                }

                Text("Volume: ${(pad.volume * 100).toInt()}%", color = PadColors.TextSecondary, fontSize = 10.sp)
                Slider(
                    value = pad.volume,
                    onValueChange = { vm.updateDrumPad(editIdx, it, pad.pan, pad.pitchSemi) },
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.height(24.dp)
                )

                Text("Afinação (Pitch): ${if (pad.pitchSemi > 0) "+" else ""}${pad.pitchSemi.toInt()} st", color = PadColors.TextSecondary, fontSize = 10.sp)
                Slider(
                    value = pad.pitchSemi,
                    onValueChange = { vm.updateDrumPad(editIdx, pad.volume, pad.pan, it) },
                    valueRange = -12f..12f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.height(24.dp)
                )

                Text("Pan: ${(pad.pan * 100).toInt()}", color = PadColors.TextSecondary, fontSize = 10.sp)
                Slider(
                    value = pad.pan,
                    onValueChange = { vm.updateDrumPad(editIdx, pad.volume, it, pad.pitchSemi) },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.height(24.dp)
                )
            }
        }
    }
}
