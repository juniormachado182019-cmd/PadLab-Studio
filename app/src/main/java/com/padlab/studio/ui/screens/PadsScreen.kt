package com.padlab.studio.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.padlab.studio.MainViewModel
import com.padlab.studio.model.FactoryContent
import com.padlab.studio.model.MidiLearnTargetType
import com.padlab.studio.model.MusicTheory
import com.padlab.studio.ui.theme.PadColors

@Composable
fun PadsScreen(vm: MainViewModel) {
    val infiniteTransition = rememberInfiniteTransition(label = "padPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row: Play/Stop + Mode selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (vm.padPlaying)
                            Brush.horizontalGradient(listOf(PadColors.Violet, PadColors.Cyan))
                        else
                            Brush.horizontalGradient(listOf(PadColors.CardElevated, PadColors.CardElevated))
                    )
                    .border(
                        1.dp,
                        if (vm.padPlaying) PadColors.Cyan else PadColors.Border,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { vm.togglePadPlay() }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (vm.padPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (vm.padPlaying) Color.Black else PadColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (vm.padPlaying) "TOCANDO (${MusicTheory.pitchClassName(vm.padKey, vm.useSolfege)})" else "PLAY PAD",
                        color = if (vm.padPlaying) Color.Black else PadColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }

            // Chord Mode Pills (Maior / Menor / 5ª Aberta)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FactoryContent.PAD_MODES.forEachIndexed { idx, label ->
                    val selected = vm.padMode == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) PadColors.Violet.copy(alpha = 0.28f) else PadColors.Card)
                            .border(1.dp, if (selected) PadColors.Violet else PadColors.Border, RoundedCornerShape(10.dp))
                            .clickable { vm.selectPadMode(idx) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) PadColors.TextPrimary else PadColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 12 Musical Keys Grid (4 x 3)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val keyIdx = row * 4 + col
                        val isActive = vm.padKey == keyIdx
                        val isPlayingThis = isActive && vm.padPlaying
                        val noteName = MusicTheory.pitchClassName(keyIdx, vm.useSolfege)
                        val altName = MusicTheory.pitchClassName(keyIdx, !vm.useSolfege)
                        val isSharp = MusicTheory.isBlackKey(keyIdx)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isPlayingThis -> Brush.verticalGradient(
                                            listOf(
                                                PadColors.Cyan.copy(alpha = pulseAlpha),
                                                PadColors.Violet.copy(alpha = 0.55f)
                                            )
                                        )
                                        isActive -> Brush.verticalGradient(
                                            listOf(PadColors.CardElevated, PadColors.Violet.copy(alpha = 0.25f))
                                        )
                                        isSharp -> Brush.verticalGradient(
                                            listOf(Color(0xFF101522), Color(0xFF0C101A))
                                        )
                                        else -> Brush.verticalGradient(
                                            listOf(PadColors.CardElevated, PadColors.Card)
                                        )
                                    }
                                )
                                .border(
                                    width = if (isPlayingThis) 2.dp else 1.dp,
                                    color = when {
                                        isPlayingThis -> PadColors.Cyan
                                        isActive -> PadColors.Violet
                                        else -> PadColors.Border
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { vm.selectPadKey(keyIdx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = noteName,
                                    color = if (isPlayingThis) Color.White else PadColors.TextPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = altName,
                                    color = if (isPlayingThis) Color.White.copy(alpha = 0.8f) else PadColors.TextMuted,
                                    fontSize = 9.sp
                                )
                            }
                            if (isPlayingThis) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(7.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(PadColors.Emerald)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pad Texture Selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PadColors.Card)
                .border(1.dp, PadColors.Border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "TEXTURA DO PAD",
                color = PadColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FactoryContent.PAD_TEXTURES.forEachIndexed { idx, name ->
                    val sel = vm.padTexture == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) PadColors.Cyan.copy(alpha = 0.2f) else PadColors.BgSurface)
                            .border(1.dp, if (sel) PadColors.Cyan else PadColors.Border, RoundedCornerShape(8.dp))
                            .clickable { vm.selectPadTexture(idx) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = name,
                            color = if (sel) PadColors.Cyan else PadColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Sound Shaping Sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PadColors.Card)
                .border(1.dp, PadColors.Border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PadControlSlider(
                label = "Volume do Pad",
                valueText = "${(vm.padVolume * 100).toInt()}%",
                value = vm.padVolume,
                range = 0f..1.2f,
                accent = PadColors.Cyan,
                learnActive = vm.midiLearnArmed == (MidiLearnTargetType.PAD_VOLUME to 0),
                onLearnClick = { vm.armMidiLearn(MidiLearnTargetType.PAD_VOLUME, 0) },
                onValueChange = { vm.updatePadVolume(it) }
            )
            PadControlSlider(
                label = "Filtro Cutoff",
                valueText = "${vm.padCutoffHz.toInt()} Hz",
                value = vm.padCutoffHz,
                range = 200f..8500f,
                accent = PadColors.Violet,
                learnActive = vm.midiLearnArmed == (MidiLearnTargetType.PAD_CUTOFF to 0),
                onLearnClick = { vm.armMidiLearn(MidiLearnTargetType.PAD_CUTOFF, 0) },
                onValueChange = { vm.updatePadCutoff(it) }
            )
            PadControlSlider(
                label = "Shimmer / Brilho",
                valueText = "${(vm.padShimmer * 100).toInt()}%",
                value = vm.padShimmer,
                range = 0f..1f,
                accent = PadColors.Emerald,
                onValueChange = { vm.updatePadShimmer(it) }
            )
            PadControlSlider(
                label = "Crossfade (Transição)",
                valueText = "${"%.1f".format(vm.padCrossfadeSec)} s",
                value = vm.padCrossfadeSec,
                range = 0.4f..6.0f,
                accent = PadColors.Amber,
                onValueChange = { vm.updatePadCrossfade(it) }
            )
        }
    }
}

@Composable
private fun PadControlSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    learnActive: Boolean = false,
    onLearnClick: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, color = PadColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                if (onLearnClick != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (learnActive) PadColors.Amber else PadColors.BgSurface)
                            .border(1.dp, if (learnActive) PadColors.Amber else PadColors.Border, RoundedCornerShape(4.dp))
                            .clickable { onLearnClick() }
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (learnActive) "MOVA MIDI" else "MIDI",
                            color = if (learnActive) Color.Black else PadColors.TextMuted,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Text(valueText, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = PadColors.BgDeep
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
