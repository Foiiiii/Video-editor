package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioSettings
import com.example.domain.model.ExportQuality
import com.example.domain.model.ExportResolution
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: StudioSettings,
    onBack: () -> Unit,
    onSetResolution: (ExportResolution) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetQuality: (ExportQuality) -> Unit,
    onSetMagneticSnap: (Boolean) -> Unit,
    onSetShowWaveforms: (Boolean) -> Unit,
    onSetAutoSave: (Boolean) -> Unit
) {
    Scaffold(
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Studio Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = StudioObsidian,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Default Export Settings", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)

                        Text("Resolution", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportResolution.entries.forEach { res ->
                                FilterChip(
                                    selected = settings.defaultResolution == res,
                                    onClick = { onSetResolution(res) },
                                    label = { Text(res.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanPrimary,
                                        selectedLabelColor = StudioObsidian
                                    )
                                )
                            }
                        }

                        Text("Frame Rate (FPS)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(24, 30, 60).forEach { fps ->
                                FilterChip(
                                    selected = settings.defaultFps == fps,
                                    onClick = { onSetFps(fps) },
                                    label = { Text("$fps FPS") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanPrimary,
                                        selectedLabelColor = StudioObsidian
                                    )
                                )
                            }
                        }

                        Text("Bitrate Quality", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = settings.defaultQuality == q,
                                    onClick = { onSetQuality(q) },
                                    label = { Text("${q.label} (${q.bitrateMbps}M)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanPrimary,
                                        selectedLabelColor = StudioObsidian
                                    )
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Timeline & Workspace", style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
                        SettingSwitchRow(
                            title = "Magnetic Snap",
                            subtitle = "Snap clips and overlays to playhead & edges",
                            checked = settings.magneticSnap,
                            onCheckedChange = onSetMagneticSnap
                        )
                        SettingSwitchRow(
                            title = "Audio Waveforms",
                            subtitle = "Render visual amplitude bars on audio tracks",
                            checked = settings.showWaveforms,
                            onCheckedChange = onSetShowWaveforms
                        )
                        SettingSwitchRow(
                            title = "Local Auto-Save",
                            subtitle = "Save every timeline change automatically to device storage",
                            checked = settings.autoSaveEnabled,
                            onCheckedChange = onSetAutoSave
                        )
                    }
                }

                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = CyanPrimary)
                        Column {
                            Text("100% Private & On-Device", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "ClipForge processes all video, audio, captions, and MP4 exports locally using Android Media3 & MediaCodec. No accounts, no cloud uploads, no ads, and zero watermarks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioObsidian,
                checkedTrackColor = CyanPrimary
            )
        )
    }
}
