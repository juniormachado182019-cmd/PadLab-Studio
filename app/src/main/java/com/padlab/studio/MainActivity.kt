package com.padlab.studio

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.padlab.studio.model.MainTab
import com.padlab.studio.ui.components.TopStageBar
import com.padlab.studio.ui.components.VirtualKeyboardPanel
import com.padlab.studio.ui.screens.*
import com.padlab.studio.ui.theme.PadColors
import com.padlab.studio.ui.theme.PadLabTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PadLabTheme {
                val vm: MainViewModel = viewModel()

                // Keep screen awake during live performance
                LaunchedEffect(vm.keepScreenOn) {
                    if (vm.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                // SAF file pickers for SF2/SF3 and Drum WAV samples
                val sf2Picker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) vm.importSoundFont(uri)
                }

                var pendingDrumPadIdx by remember { mutableStateOf<Int?>(null) }
                val wavPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    val padIdx = pendingDrumPadIdx
                    if (uri != null && padIdx != null) {
                        vm.importDrumWav(padIdx, uri)
                    }
                    pendingDrumPadIdx = null
                }

                // Toast banner auto-clear
                LaunchedEffect(vm.statusMessage) {
                    if (vm.statusMessage != null) {
                        delay(3000)
                        vm.clearToast()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PadColors.BgDeep)
                        .windowInsetsPadding(WindowInsets.systemBars)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // 1. Persistent Live Stage Top Bar
                        TopStageBar(vm)

                        // 2. Main Tab Content Area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (vm.selectedTab) {
                                MainTab.PADS -> PadsScreen(vm)
                                MainTab.STAGELAB -> StageLabScreen(
                                    vm = vm,
                                    onImportSf2 = { sf2Picker.launch(arrayOf("*/*")) }
                                )
                                MainTab.DRUMS -> DrumPadsScreen(
                                    vm = vm,
                                    onImportDrumWav = { idx ->
                                        pendingDrumPadIdx = idx
                                        wavPicker.launch(arrayOf("audio/*", "*/*"))
                                    }
                                )
                                MainTab.ARP_CLICK -> ArpClickScreen(vm)
                                MainTab.SETTINGS -> SettingsScreen(
                                    vm = vm,
                                    onImportSf2 = { sf2Picker.launch(arrayOf("*/*")) }
                                )
                            }

                            // Floating Status Banner
                            vm.statusMessage?.let { msg ->
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PadColors.CardElevated)
                                        .border(1.dp, PadColors.Cyan, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = msg,
                                        color = PadColors.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // 3. Docked Interactive Virtual Keyboard (always visible on StageLab, or everywhere if enabled)
                        if (vm.dockKeyboardAlways || vm.selectedTab == MainTab.STAGELAB) {
                            VirtualKeyboardPanel(vm)
                        }

                        // 4. Bottom Navigation Bar
                        BottomNavBar(
                            selectedTab = vm.selectedTab,
                            onSelect = { vm.selectedTab = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavBar(
    selectedTab: MainTab,
    onSelect: (MainTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PadColors.BgSurface)
            .border(width = 1.dp, color = PadColors.Border)
            .padding(vertical = 5.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val items: List<Triple<MainTab, String, ImageVector>> = listOf(
            Triple(MainTab.PADS, "Pads", Icons.Default.GridView),
            Triple(MainTab.STAGELAB, "StageLab", Icons.Default.Tune),
            Triple(MainTab.DRUMS, "Drums", Icons.Default.Album),
            Triple(MainTab.ARP_CLICK, "ARP/Click", Icons.Default.GraphicEq),
            Triple(MainTab.SETTINGS, "Config", Icons.Default.Settings),
        )
        items.forEach { (tab, label, icon) ->
            val sel = tab == selectedTab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sel) PadColors.Cyan.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (sel) PadColors.Cyan else PadColors.TextMuted,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = label,
                    color = if (sel) PadColors.Cyan else PadColors.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
