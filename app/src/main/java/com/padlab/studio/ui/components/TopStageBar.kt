package com.padlab.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.padlab.studio.MainViewModel
import com.padlab.studio.model.MusicTheory
import com.padlab.studio.ui.theme.PadColors
import kotlinx.coroutines.delay

@Composable
fun TopStageBar(vm: MainViewModel) {
    var midiLit by remember { mutableStateOf(false) }
    LaunchedEffect(vm.midiActivityPulse) {
        if (vm.midiActivityPulse > 0L) {
            midiLit = true
            delay(130)
            midiLit = false
        }
    }

    val keyLabel = MusicTheory.pitchClassName(vm.padKey, vm.useSolfege)
    val connectedCount = vm.midiDevices.count { it.isConnected }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PadColors.BgSurface)
            .border(width = 1.dp, color = PadColors.Border)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Brand Badge
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.horizontalGradient(listOf(PadColors.Violet, PadColors.Cyan))
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "PADLAB",
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            )
        }

        // Pad Key indicator pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (vm.padPlaying) PadColors.Violet.copy(alpha = 0.28f) else PadColors.Card)
                .border(
                    1.dp,
                    if (vm.padPlaying) PadColors.Violet else PadColors.Border,
                    RoundedCornerShape(8.dp)
                )
                .clickable { vm.togglePadPlay() }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (vm.padPlaying) PadColors.Emerald else PadColors.TextMuted)
                )
                Text(
                    text = keyLabel,
                    color = if (vm.padPlaying) PadColors.TextPrimary else PadColors.TextSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        // Real-time Chord Readout
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(PadColors.Card)
                .border(
                    1.dp,
                    if (vm.allActiveNotes.isNotEmpty()) PadColors.Cyan.copy(alpha = 0.7f) else PadColors.Border,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = vm.detectedChord,
                color = if (vm.allActiveNotes.isNotEmpty()) PadColors.Cyan else PadColors.TextMuted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // BPM / Click LED Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (vm.metroPlaying) PadColors.Emerald.copy(alpha = 0.18f) else PadColors.Card)
                .border(
                    1.dp,
                    if (vm.metroPlaying) PadColors.Emerald else PadColors.Border,
                    RoundedCornerShape(8.dp)
                )
                .clickable { vm.toggleMetronome() }
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !vm.metroPlaying -> PadColors.TextMuted
                            vm.currentBeat == 0 -> PadColors.Amber
                            else -> PadColors.Emerald
                        }
                    )
            )
            Text(
                text = "${vm.bpm.toInt()}",
                color = PadColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }

        // MIDI Controller Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (connectedCount > 0) PadColors.Cyan.copy(alpha = 0.14f) else PadColors.Card)
                .border(
                    1.dp,
                    if (midiLit) PadColors.Cyan else if (connectedCount > 0) PadColors.Cyan.copy(alpha = 0.5f) else PadColors.Border,
                    RoundedCornerShape(8.dp)
                )
                .clickable { vm.selectedTab = com.padlab.studio.model.MainTab.SETTINGS }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            midiLit -> PadColors.Cyan
                            connectedCount > 0 -> PadColors.Emerald
                            else -> PadColors.TextMuted
                        }
                    )
            )
            Icon(
                Icons.Default.Piano,
                contentDescription = "MIDI",
                tint = if (connectedCount > 0) PadColors.Cyan else PadColors.TextSecondary,
                modifier = Modifier.size(13.dp)
            )
            if (connectedCount > 0) {
                Text(
                    text = "$connectedCount",
                    color = PadColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Stereo VU Meter L/R
        StereoVuMeter(
            left = vm.peakL,
            right = vm.peakR,
            modifier = Modifier
                .width(34.dp)
                .height(18.dp)
        )

        // Panic Button (All Notes Off)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(PadColors.Red.copy(alpha = 0.22f))
                .border(1.dp, PadColors.Red, RoundedCornerShape(8.dp))
                .clickable { vm.panicAllNotesOff() }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = "Panic",
                tint = PadColors.Red,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun StereoVuMeter(left: Float, right: Float, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(PadColors.BgDeep)
            .border(1.dp, PadColors.Border, RoundedCornerShape(4.dp))
            .padding(2.dp)
    ) {
        val barH = (size.height - 2.dp.toPx()) / 2f
        val drawBar = { y: Float, level: Float ->
            val clamped = level.coerceIn(0f, 1f)
            val w = size.width * clamped
            if (w > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(PadColors.Emerald, PadColors.Amber, PadColors.Red)
                    ),
                    topLeft = Offset(0f, y),
                    size = Size(w, barH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
        drawBar(0f, left)
        drawBar(barH + 2.dp.toPx(), right)
    }
}
