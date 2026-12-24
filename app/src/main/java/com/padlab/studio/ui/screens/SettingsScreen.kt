package com.padlab.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.padlab.studio.MainViewModel
import com.padlab.studio.model.FactoryContent
import com.padlab.studio.model.MidiLearnTargetType
import com.padlab.studio.ui.theme.PadColors

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onImportSf2: () -> Unit
) {
    var setNameInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ============================================
        // 1. MASTER AUDIO, GAIN +9 dB & 8-BAND EQ
        // ============================================
        SectionCard("ÁUDIO MASTER & GANHO (+9 dB)", PadColors.Cyan) {
            Text(
                text = "Motor: AAudio Baixa Latência • ${vm.sampleRate} Hz • FluidSynth 2.6.4",
                color = PadColors.Emerald,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            SettingSlider("Volume Master", "${(vm.masterVolume * 100).toInt()}%", vm.masterVolume, 0f..1.25f, PadColors.Cyan) {
                vm.updateMasterVolume(it)
            }
            SettingSlider("Ganho Independente", "+${"%.1f".format(vm.masterGainDb)} dB", vm.masterGainDb, 0f..9f, PadColors.Amber) {
                vm.updateMasterGainDb(it)
            }
            SettingSlider("Reverb Master", "${(vm.masterReverbWet * 100).toInt()}%", vm.masterReverbWet, 0f..0.9f, PadColors.Violet) {
                vm.updateMasterReverb(wet = it)
            }
            SettingSlider("Delay Ping-Pong", "${(vm.masterDelayMix * 100).toInt()}%", vm.masterDelayMix, 0f..0.85f, PadColors.Cyan) {
                vm.updateMasterDelay(mix = it)
            }
            SettingSlider("Chorus Stereo", "${(vm.masterChorusMix * 100).toInt()}%", vm.masterChorusMix, 0f..0.9f, PadColors.Emerald) {
                vm.updateMasterChorus(mix = it)
            }
            SettingSlider("Drive / Saturação", "${(vm.masterDrive * 100).toInt()}%", vm.masterDrive, 0f..1f, PadColors.Pink) {
                vm.updateMasterDrive(it)
            }

            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("EQUALIZADOR 8 BANDAS (dB)", color = PadColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Flat",
                    color = PadColors.Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { vm.resetEq() }
                )
            }
            // Compact horizontal sliders for 8 EQ bands
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (b in 0 until 8) {
                    val db = vm.eqBands[b]
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(PadColors.BgDeep)
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${if (db > 0) "+" else ""}${db.toInt()}",
                            color = if (db == 0f) PadColors.TextMuted else PadColors.Cyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PadColors.CardElevated)
                                    .clickable { vm.updateEqBand(b, (db + 2f).coerceAtMost(12f)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) { Text("+", color = PadColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PadColors.CardElevated)
                                    .clickable { vm.updateEqBand(b, (db - 2f).coerceAtLeast(-12f)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) { Text("−", color = PadColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                        Text(FactoryContent.EQ_LABELS[b], color = PadColors.TextSecondary, fontSize = 9.sp)
                    }
                }
            }
        }

        // ============================================
        // 2. MIDI CONTROLLERS (USB / BLUETOOTH LE) + MONITOR
        // ============================================
        SectionCard("CONTROLADORES MIDI (USB & BLUETOOTH)", PadColors.Emerald) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (vm.midiManager.isMidiSupported()) "API Android MIDI ativa" else "MIDI não suportado neste dispositivo",
                    color = if (vm.midiManager.isMidiSupported()) PadColors.Emerald else PadColors.Red,
                    fontSize = 10.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(PadColors.Cyan.copy(alpha = 0.2f))
                        .border(1.dp, PadColors.Cyan, RoundedCornerShape(7.dp))
                        .clickable {
                            vm.midiManager.refreshDevices()
                            vm.showToast("Dispositivos MIDI atualizados")
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Atualizar", color = PadColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (vm.midiDevices.isEmpty()) {
                Text(
                    "Nenhum teclado controlador MIDI conectado. Conecte via cabo USB OTG ou Bluetooth MIDI e toque em Atualizar.",
                    color = PadColors.TextMuted,
                    fontSize = 11.sp
                )
            } else {
                vm.midiDevices.forEach { dev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(PadColors.BgDeep)
                            .border(1.dp, if (dev.isConnected) PadColors.Emerald else PadColors.Border, RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (dev.isConnected) PadColors.Emerald else PadColors.TextMuted)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(dev.name, color = PadColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${dev.typeLabel} ${dev.manufacturer}", color = PadColors.TextSecondary, fontSize = 10.sp)
                        }
                        Text(if (dev.isConnected) "CONECTADO" else "OFF", color = if (dev.isConnected) PadColors.Emerald else PadColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // MIDI Learn Quick Buttons
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickLearnChip("Master Vol", MidiLearnTargetType.MASTER_VOLUME, vm, Modifier.weight(1f))
                QuickLearnChip("Ganho +9dB", MidiLearnTargetType.MASTER_GAIN, vm, Modifier.weight(1f))
                QuickLearnChip("Drums Vol", MidiLearnTargetType.DRUM_MASTER, vm, Modifier.weight(1f))
            }

            // MIDI Learn Mappings List
            if (vm.midiMappings.isNotEmpty()) {
                Text("MAPEAMENTOS MIDI LEARN", color = PadColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                vm.midiMappings.toList().forEach { map ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(PadColors.BgDeep)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CC${map.cc} → ${map.label}", color = PadColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Remover",
                            tint = PadColors.Red,
                            modifier = Modifier.size(15.dp).clickable { vm.removeMidiMapping(map) }
                        )
                    }
                }
            }

            // Live MIDI Monitor
            Text("MONITOR MIDI AO VIVO", color = PadColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp, max = 120.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PadColors.BgDeep)
                    .border(1.dp, PadColors.Border, RoundedCornerShape(8.dp))
                    .padding(6.dp)
            ) {
                if (vm.midiLog.isEmpty()) {
                    Text("Aguardando mensagens MIDI...", color = PadColors.TextMuted, fontSize = 10.sp)
                } else {
                    vm.midiLog.take(6).forEach { entry ->
                        Text(
                            "${entry.time} [CH${entry.channel}] ${entry.summary}",
                            color = PadColors.Cyan,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // ============================================
        // 3. SOUNDFONT (.SF2 / .SF3) LIBRARY
        // ============================================
        SectionCard("BIBLIOTECA DE SOUNDFONTS (.SF2 / .SF3)", PadColors.Violet) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(PadColors.Violet.copy(alpha = 0.25f))
                    .border(1.dp, PadColors.Violet, RoundedCornerShape(9.dp))
                    .clickable { onImportSf2() }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.FolderOpen, null, tint = PadColors.TextPrimary, modifier = Modifier.size(16.dp))
                    Text("Importar Arquivo .SF2 ou .SF3", color = PadColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            vm.soundFonts.toList().forEach { sf ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PadColors.BgDeep)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(sf.displayName, color = PadColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("${sf.presets.size} presets ${if (sf.isBuiltIn) "• Embutido" else "• Importado"}", color = PadColors.TextMuted, fontSize = 9.sp)
                    }
                    if (!sf.isBuiltIn) {
                        Icon(
                            Icons.Default.Delete,
                            null,
                            tint = PadColors.Red,
                            modifier = Modifier.size(18.dp).clickable { vm.removeSoundFont(sf) }
                        )
                    }
                }
            }
        }

        // ============================================
        // 4. SETS / PRESETS AO VIVO
        // ============================================
        SectionCard("SETS & PRESETS SALVOS", PadColors.Amber) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = setNameInput,
                    onValueChange = { setNameInput = it },
                    placeholder = { Text("Nome da música / set", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PadColors.Amber)
                        .clickable {
                            vm.saveCurrentSet(setNameInput)
                            setNameInput = ""
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Text("SALVAR", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                }
            }
            if (vm.savedSets.isEmpty()) {
                Text("Nenhum set salvo ainda. Salve sua configuração atual acima!", color = PadColors.TextMuted, fontSize = 10.sp)
            } else {
                vm.savedSets.toList().forEach { set ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(PadColors.BgDeep)
                            .border(1.dp, PadColors.Border, RoundedCornerShape(8.dp))
                            .clickable { vm.loadSet(set) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(set.name, color = PadColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("${set.layers.size} layers • ${set.bpm.toInt()} BPM", color = PadColors.TextMuted, fontSize = 9.sp)
                        }
                        Icon(
                            Icons.Default.Delete,
                            null,
                            tint = PadColors.Red,
                            modifier = Modifier.size(18.dp).clickable { vm.deleteSet(set) }
                        )
                    }
                }
            }
        }

        // ============================================
        // 5. PREFERÊNCIAS DO TECLADO & PALCO
        // ============================================
        SectionCard("TECLADO VIRTUAL & PALCO", PadColors.Cyan) {
            ToggleRow("Usar nomes em Português (Dó, Ré, Mi)", vm.useSolfege) { vm.toggleSolfege() }
            ToggleRow("Mostrar nome das notas nas teclas", vm.showKeyLabels) { vm.showKeyLabels = !vm.showKeyLabels }
            ToggleRow("Mostrar teclado virtual em todas as abas", vm.dockKeyboardAlways) { vm.dockKeyboardAlways = !vm.dockKeyboardAlways }
            ToggleRow("Manter tela ligada ao vivo", vm.keepScreenOn) { vm.toggleKeepScreenOn() }
        }
    }
}

@Composable
private fun SectionCard(title: String, accent: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PadColors.Card)
            .border(1.dp, PadColors.Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
        content()
    }
}

@Composable
private fun SettingSlider(label: String, text: String, value: Float, range: ClosedFloatingPointRange<Float>, color: Color, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = PadColors.TextPrimary, fontSize = 11.sp)
            Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = PadColors.BgDeep),
            modifier = Modifier.height(24.dp)
        )
    }
}

@Composable
private fun QuickLearnChip(label: String, type: MidiLearnTargetType, vm: MainViewModel, modifier: Modifier = Modifier) {
    val active = vm.midiLearnArmed == (type to 0)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) PadColors.Amber else PadColors.BgDeep)
            .border(1.dp, if (active) PadColors.Amber else PadColors.Border, RoundedCornerShape(7.dp))
            .clickable { vm.armMidiLearn(type, 0) }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (active) "Mova MIDI" else "Learn $label",
            color = if (active) Color.Black else PadColors.TextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = PadColors.TextPrimary, fontSize = 12.sp)
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = PadColors.Cyan)
        )
    }
}
