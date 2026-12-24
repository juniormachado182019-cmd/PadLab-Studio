package com.padlab.studio.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.padlab.studio.MainViewModel
import com.padlab.studio.model.FactoryContent
import com.padlab.studio.model.MidiLearnTargetType
import com.padlab.studio.model.MusicTheory
import com.padlab.studio.model.StageLayer
import com.padlab.studio.ui.theme.PadColors

@Composable
fun StageLabScreen(
    vm: MainViewModel,
    onImportSf2: () -> Unit
) {
    var showInspector by remember { mutableStateOf(false) }
    val selectedLayer = vm.layers.firstOrNull { it.id == vm.selectedLayerId } ?: vm.layers.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Action Bar: Import SF2, Add Layer, Voice Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PadColors.Cyan.copy(alpha = 0.18f))
                    .border(1.dp, PadColors.Cyan, RoundedCornerShape(10.dp))
                    .clickable { onImportSf2() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = PadColors.Cyan, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (vm.isLoadingSf2) "Carregando..." else "Importar .SF2",
                        color = PadColors.Cyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PadColors.Violet.copy(alpha = 0.22f))
                    .border(1.dp, PadColors.Violet, RoundedCornerShape(10.dp))
                    .clickable { vm.addLayer() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = PadColors.TextPrimary, modifier = Modifier.size(15.dp))
                    Text("Layer", color = PadColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = "${vm.activeVoices} vozes • ${vm.soundFonts.size} SF2",
                color = PadColors.TextMuted,
                fontSize = 10.sp
            )
        }

        // Layer Mixer Channel Strips
        vm.layers.forEachIndexed { idx, layer ->
            val isSelected = layer.id == vm.selectedLayerId
            LayerMixerStrip(
                vm = vm,
                layer = layer,
                layerIndex = idx,
                selected = isSelected,
                onSelect = { vm.selectedLayerId = layer.id },
                onOpenInspector = {
                    vm.selectedLayerId = layer.id
                    showInspector = !showInspector || !isSelected
                }
            )
        }

        // Inline Detailed Layer Inspector (Split, Octave, Transpose, MIDI Ch, ADSR, FX)
        if (showInspector && selectedLayer != null) {
            LayerInspectorPanel(
                vm = vm,
                layer = selectedLayer,
                onClose = { showInspector = false }
            )
        }
    }
}

@Composable
private fun LayerMixerStrip(
    vm: MainViewModel,
    layer: StageLayer,
    layerIndex: Int,
    selected: Boolean,
    onSelect: () -> Unit,
    onOpenInspector: () -> Unit
) {
    val accent = Color(layer.colorLong)
    var showPresetMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) PadColors.CardElevated else PadColors.Card)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else PadColors.Border,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onSelect() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Row 1: Power Toggle, Name, Preset Picker, M/S, Inspector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Layer ON/OFF LED Pill
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (layer.enabled) accent.copy(alpha = 0.25f) else PadColors.BgDeep)
                    .border(1.5.dp, if (layer.enabled) accent else PadColors.TextMuted, CircleShape)
                    .clickable { vm.updateLayer(layer.id) { it.copy(enabled = !it.enabled) } },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (layer.enabled) accent else PadColors.TextMuted.copy(alpha = 0.4f))
                )
            }

            // Preset selector dropdown
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(PadColors.BgDeep)
                        .border(1.dp, PadColors.Border, RoundedCornerShape(7.dp))
                        .clickable { showPresetMenu = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = layer.presetName,
                        color = if (layer.enabled) PadColors.TextPrimary else PadColors.TextMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${layer.sfName} • Split ${MusicTheory.noteName(layer.minKey, vm.useSolfege)}–${MusicTheory.noteName(layer.maxKey, vm.useSolfege)} • CH ${if (layer.midiChannelFilter < 0) "ALL" else layer.midiChannelFilter + 1}",
                        color = PadColors.TextMuted,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DropdownMenu(
                    expanded = showPresetMenu,
                    onDismissRequest = { showPresetMenu = false },
                    modifier = Modifier
                        .background(PadColors.CardElevated)
                        .heightIn(max = 320.dp)
                ) {
                    vm.soundFonts.forEach { sf ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "── ${sf.displayName} (${sf.presets.size}) ──",
                                    color = PadColors.Cyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            },
                            onClick = {}
                        )
                        sf.presets.take(128).forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        preset.label,
                                        color = PadColors.TextPrimary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                },
                                onClick = {
                                    vm.selectLayerPreset(layer.id, sf.sfId, preset)
                                    showPresetMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Mute button
            MiniToggleChip(
                text = "M",
                active = layer.muted,
                activeColor = PadColors.Red,
                onClick = { vm.updateLayer(layer.id) { it.copy(muted = !it.muted) } }
            )

            // Solo button
            MiniToggleChip(
                text = "S",
                active = layer.solo,
                activeColor = PadColors.Amber,
                onClick = { vm.toggleLayerSolo(layer.id) }
            )

            // MIDI Learn Volume button
            val learnVol = vm.midiLearnArmed == (MidiLearnTargetType.LAYER_VOLUME to layerIndex)
            MiniToggleChip(
                text = if (learnVol) "?" else "L",
                active = learnVol,
                activeColor = PadColors.Cyan,
                onClick = { vm.armMidiLearn(MidiLearnTargetType.LAYER_VOLUME, layerIndex) }
            )

            // Inspector button
            Icon(
                Icons.Default.Tune,
                contentDescription = "Ajustes",
                tint = if (selected) accent else PadColors.TextSecondary,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .clickable { onOpenInspector() }
            )
        }

        // Row 2: Live Volume Fader + Activity Meter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Activity bar indicator
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PadColors.BgDeep)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(layer.activityLevel.coerceIn(0f, 1f))
                        .background(accent)
                )
            }

            Slider(
                value = layer.volume,
                onValueChange = { v -> vm.updateLayer(layer.id) { it.copy(volume = v) } },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = PadColors.BgDeep
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp)
            )

            Text(
                text = "${(layer.volume * 100).toInt()}%",
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(30.dp)
            )
        }
    }
}

@Composable
private fun MiniToggleChip(
    text: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) activeColor.copy(alpha = 0.28f) else PadColors.BgDeep)
            .border(1.dp, if (active) activeColor else PadColors.Border, RoundedCornerShape(6.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) activeColor else PadColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun LayerInspectorPanel(
    vm: MainViewModel,
    layer: StageLayer,
    onClose: () -> Unit
) {
    val accent = Color(layer.colorLong)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PadColors.BgSurface)
            .border(1.5.dp, accent, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "EDITOR: ${layer.presetName}",
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (vm.layers.size > 1) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Remover Layer",
                        tint = PadColors.Red,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                vm.removeLayer(layer.id)
                                onClose()
                            }
                    )
                }
                Text(
                    text = "Fechar",
                    color = PadColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onClose() }
                )
            }
        }

        // Octave & Transpose & MIDI Channel
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepperBox(
                label = "Oitava",
                value = "${if (layer.octave > 0) "+" else ""}${layer.octave}",
                onMinus = { vm.updateLayer(layer.id) { it.copy(octave = (it.octave - 1).coerceAtLeast(-2)) } },
                onPlus = { vm.updateLayer(layer.id) { it.copy(octave = (it.octave + 1).coerceAtMost(2)) } },
                modifier = Modifier.weight(1f)
            )
            StepperBox(
                label = "Transpose",
                value = "${if (layer.transpose > 0) "+" else ""}${layer.transpose}",
                onMinus = { vm.updateLayer(layer.id) { it.copy(transpose = (it.transpose - 1).coerceAtLeast(-12)) } },
                onPlus = { vm.updateLayer(layer.id) { it.copy(transpose = (it.transpose + 1).coerceAtMost(12)) } },
                modifier = Modifier.weight(1f)
            )
            StepperBox(
                label = "Canal MIDI",
                value = if (layer.midiChannelFilter < 0) "ALL" else "${layer.midiChannelFilter + 1}",
                onMinus = { vm.updateLayer(layer.id) { it.copy(midiChannelFilter = (it.midiChannelFilter - 1).coerceAtLeast(-1)) } },
                onPlus = { vm.updateLayer(layer.id) { it.copy(midiChannelFilter = (it.midiChannelFilter + 1).coerceAtMost(15)) } },
                modifier = Modifier.weight(1f)
            )
        }

        // Keyboard Split Zone (Min / Max note)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepperBox(
                label = "Tecla Mín",
                value = MusicTheory.noteName(layer.minKey, vm.useSolfege),
                onMinus = { vm.updateLayer(layer.id) { it.copy(minKey = (it.minKey - 1).coerceAtLeast(21)) } },
                onPlus = { vm.updateLayer(layer.id) { it.copy(minKey = (it.minKey + 1).coerceAtMost(it.maxKey)) } },
                modifier = Modifier.weight(1f)
            )
            StepperBox(
                label = "Tecla Máx",
                value = MusicTheory.noteName(layer.maxKey, vm.useSolfege),
                onMinus = { vm.updateLayer(layer.id) { it.copy(maxKey = (it.maxKey - 1).coerceAtLeast(it.minKey)) } },
                onPlus = { vm.updateLayer(layer.id) { it.copy(maxKey = (it.maxKey + 1).coerceAtMost(108)) } },
                modifier = Modifier.weight(1f)
            )
        }

        // Tone & Sends Sliders
        InspectorSlider("Cutoff (Filtro)", "${(layer.cutoff * 100).toInt()}%", layer.cutoff, accent) { v ->
            vm.updateLayer(layer.id) { it.copy(cutoff = v) }
        }
        InspectorSlider("Pan (E / D)", "${((layer.pan - 0.5f) * 200).toInt()}", layer.pan, accent) { v ->
            vm.updateLayer(layer.id) { it.copy(pan = v) }
        }
        InspectorSlider("Reverb Send", "${(layer.reverbSend * 100).toInt()}%", layer.reverbSend, PadColors.Violet) { v ->
            vm.updateLayer(layer.id) { it.copy(reverbSend = v) }
        }
        InspectorSlider("Chorus Send", "${(layer.chorusSend * 100).toInt()}%", layer.chorusSend, PadColors.Cyan) { v ->
            vm.updateLayer(layer.id) { it.copy(chorusSend = v) }
        }
        InspectorSlider("Attack", "${(layer.attackCc * 100).toInt()}%", layer.attackCc, PadColors.Emerald) { v ->
            vm.updateLayer(layer.id) { it.copy(attackCc = v) }
        }
        InspectorSlider("Release", "${(layer.releaseCc * 100).toInt()}%", layer.releaseCc, PadColors.Amber) { v ->
            vm.updateLayer(layer.id) { it.copy(releaseCc = v) }
        }

        // Per-sound FX selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FactoryContent.FX_TYPES.forEach { fx ->
                val sel = layer.fxType == fx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (sel) accent.copy(alpha = 0.25f) else PadColors.Card)
                        .border(1.dp, if (sel) accent else PadColors.Border, RoundedCornerShape(6.dp))
                        .clickable {
                            vm.updateLayer(layer.id) {
                                when (fx) {
                                    "Chorus" -> it.copy(fxType = fx, chorusSend = 0.78f)
                                    "Tremolo" -> it.copy(fxType = fx, chorusSend = 0.35f)
                                    else -> it.copy(fxType = fx)
                                }
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        fx,
                        color = if (sel) accent else PadColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperBox(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(PadColors.Card)
            .border(1.dp, PadColors.Border, RoundedCornerShape(8.dp))
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = PadColors.TextMuted, fontSize = 9.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "−",
                color = PadColors.Cyan,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onMinus() }
                    .padding(horizontal = 6.dp)
            )
            Text(value, color = PadColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text(
                "+",
                color = PadColors.Cyan,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onPlus() }
                    .padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun InspectorSlider(label: String, text: String, value: Float, color: Color, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = PadColors.TextSecondary, fontSize = 10.sp)
            Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = PadColors.Card
            ),
            modifier = Modifier.height(24.dp)
        )
    }
}
