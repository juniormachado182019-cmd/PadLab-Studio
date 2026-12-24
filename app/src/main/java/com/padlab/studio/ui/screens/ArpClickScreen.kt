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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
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
import com.padlab.studio.model.ArpMode
import com.padlab.studio.model.FactoryContent
import com.padlab.studio.ui.theme.PadColors

@Composable
fun ArpClickScreen(vm: MainViewModel) {
    var showPresetMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ============================================
        // METRONOME / CLICK SECTION
        // ============================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PadColors.Card)
                .border(1.dp, if (vm.metroPlaying) PadColors.Emerald else PadColors.Border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("METRÔNOMO / CLICK", color = PadColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                // Visual Beat LEDs
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (b in 0 until vm.beatsPerBar.coerceAtMost(8)) {
                        val isNow = vm.metroPlaying && vm.currentBeat == b
                        Box(
                            modifier = Modifier
                                .size(if (b == 0) 13.dp else 10.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isNow && b == 0 -> PadColors.Amber
                                        isNow -> PadColors.Emerald
                                        else -> PadColors.BgDeep
                                    }
                                )
                                .border(1.dp, if (isNow) Color.White else PadColors.Border, CircleShape)
                        )
                    }
                }
            }

            // Big BPM Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PadColors.CardElevated)
                            .clickable { vm.updateBpm(vm.bpm - 1f) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Remove, null, tint = PadColors.TextPrimary) }

                    Text(
                        text = "${vm.bpm.toInt()}",
                        color = PadColors.TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("BPM", color = PadColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PadColors.CardElevated)
                            .clickable { vm.updateBpm(vm.bpm + 1f) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Add, null, tint = PadColors.TextPrimary) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Tap Tempo
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(PadColors.Violet.copy(alpha = 0.25f))
                            .border(1.dp, PadColors.Violet, RoundedCornerShape(10.dp))
                            .clickable { vm.tapTempo() }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text("TAP", color = PadColors.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                    // Start/Stop Click
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (vm.metroPlaying) PadColors.Emerald else PadColors.CardElevated)
                            .border(1.dp, if (vm.metroPlaying) PadColors.Emerald else PadColors.Border, RoundedCornerShape(10.dp))
                            .clickable { vm.toggleMetronome() }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            if (vm.metroPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (vm.metroPlaying) Color.Black else PadColors.Emerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Slider(
                value = vm.bpm,
                onValueChange = { vm.updateBpm(it) },
                valueRange = 40f..240f,
                colors = SliderDefaults.colors(thumbColor = PadColors.Emerald, activeTrackColor = PadColors.Emerald),
                modifier = Modifier.height(24.dp)
            )

            // Time Signatures & Subdivision
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(2 to "2/4", 3 to "3/4", 4 to "4/4", 5 to "5/4", 6 to "6/8", 7 to "7/8").forEach { (b, lbl) ->
                    val sel = vm.beatsPerBar == b
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) PadColors.Emerald.copy(alpha = 0.25f) else PadColors.BgDeep)
                            .border(1.dp, if (sel) PadColors.Emerald else PadColors.Border, RoundedCornerShape(7.dp))
                            .clickable { vm.updateTimeSig(b) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(lbl, color = if (sel) PadColors.Emerald else PadColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(6.dp))
                listOf(1 to "1x", 2 to "2x", 4 to "4x").forEach { (sub, lbl) ->
                    val sel = vm.metroSubdivision == sub
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) PadColors.Cyan.copy(alpha = 0.25f) else PadColors.BgDeep)
                            .border(1.dp, if (sel) PadColors.Cyan else PadColors.Border, RoundedCornerShape(7.dp))
                            .clickable { vm.updateMetroSub(sub) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(lbl, color = if (sel) PadColors.Cyan else PadColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Volume Click", color = PadColors.TextSecondary, fontSize = 10.sp)
                Slider(
                    value = vm.metroVolume,
                    onValueChange = { vm.updateMetroVol(it) },
                    valueRange = 0f..1.2f,
                    colors = SliderDefaults.colors(thumbColor = PadColors.Emerald, activeTrackColor = PadColors.Emerald),
                    modifier = Modifier.weight(1f).height(22.dp)
                )
                Text("${(vm.metroVolume * 100).toInt()}%", color = PadColors.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ============================================
        // ARPEGGIATOR & 16-STEP SEQUENCER
        // ============================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PadColors.Card)
                .border(1.dp, if (vm.arpEnabled) PadColors.Cyan else PadColors.Border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("ARPEJADOR & SEQUENCIADOR", color = PadColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (vm.arpLatch) PadColors.Amber.copy(alpha = 0.25f) else PadColors.BgDeep)
                            .border(1.dp, if (vm.arpLatch) PadColors.Amber else PadColors.Border, RoundedCornerShape(8.dp))
                            .clickable {
                                vm.arpLatch = !vm.arpLatch
                                if (!vm.arpLatch) vm.clearArpLatch()
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text("LATCH", color = if (vm.arpLatch) PadColors.Amber else PadColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (vm.arpEnabled) PadColors.Cyan else PadColors.BgDeep)
                            .border(1.dp, if (vm.arpEnabled) PadColors.Cyan else PadColors.Border, RoundedCornerShape(8.dp))
                            .clickable { vm.arpEnabled = !vm.arpEnabled }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            if (vm.arpEnabled) "ON" else "OFF",
                            color = if (vm.arpEnabled) Color.Black else PadColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // 24 Built-in Worship ARP/SEQ Preset Dropdown
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PadColors.BgDeep)
                        .border(1.dp, PadColors.Border, RoundedCornerShape(8.dp))
                        .clickable { showPresetMenu = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        "Preset (24 disponíveis): ${vm.arpPresetName}",
                        color = PadColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                DropdownMenu(
                    expanded = showPresetMenu,
                    onDismissRequest = { showPresetMenu = false },
                    modifier = Modifier
                        .background(PadColors.CardElevated)
                        .heightIn(max = 300.dp)
                ) {
                    vm.arpPresets.forEach { p ->
                        DropdownMenuItem(
                            text = { Text("${p.category} • ${p.name}", color = PadColors.TextPrimary, fontSize = 11.sp) },
                            onClick = {
                                vm.applyArpPreset(p)
                                showPresetMenu = false
                            }
                        )
                    }
                }
            }

            // Arp Modes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ArpMode.entries.forEach { mode ->
                    val sel = vm.arpMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) PadColors.Violet.copy(alpha = 0.28f) else PadColors.BgDeep)
                            .border(1.dp, if (sel) PadColors.Violet else PadColors.Border, RoundedCornerShape(7.dp))
                            .clickable { vm.arpMode = mode }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(mode.label, color = if (sel) PadColors.TextPrimary else PadColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Rate + Octaves + Gate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FactoryContent.ARP_RATES.forEachIndexed { idx, rate ->
                    val sel = vm.arpRateIndex == idx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) PadColors.Cyan.copy(alpha = 0.22f) else PadColors.BgDeep)
                            .border(1.dp, if (sel) PadColors.Cyan else PadColors.Border, RoundedCornerShape(6.dp))
                            .clickable { vm.arpRateIndex = idx }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(rate, color = if (sel) PadColors.Cyan else PadColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Oct: ${vm.arpOctaves}", color = PadColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.clickable {
                    vm.arpOctaves = (vm.arpOctaves % 4) + 1
                })
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gate", color = PadColors.TextSecondary, fontSize = 10.sp)
                Slider(
                    value = vm.arpGate,
                    onValueChange = { vm.arpGate = it },
                    valueRange = 0.15f..0.95f,
                    colors = SliderDefaults.colors(thumbColor = PadColors.Cyan, activeTrackColor = PadColors.Cyan),
                    modifier = Modifier.weight(1f).height(22.dp)
                )
                Text("${(vm.arpGate * 100).toInt()}%", color = PadColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            // 16-Step Pattern Grid (2 rows of 8)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (col in 0 until 8) {
                            val stepIdx = row * 8 + col
                            val on = vm.arpSteps[stepIdx]
                            val isHead = vm.arpCurrentStep == stepIdx && vm.arpEnabled
                            val isBeat = stepIdx % 4 == 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        when {
                                            isHead && on -> PadColors.Cyan
                                            isHead -> PadColors.Cyan.copy(alpha = 0.3f)
                                            on -> PadColors.Violet.copy(alpha = if (isBeat) 0.85f else 0.55f)
                                            else -> PadColors.BgDeep
                                        }
                                    )
                                    .border(
                                        width = if (isHead) 1.5.dp else 1.dp,
                                        color = if (isHead) Color.White else if (isBeat) PadColors.Border.copy(alpha = 0.9f) else PadColors.Border,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { vm.arpSteps[stepIdx] = !on },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${stepIdx + 1}",
                                    color = if (isHead && on) Color.Black else if (on) Color.White else PadColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
