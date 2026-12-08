package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Studio Guide & Shortcuts") },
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuideCard(
                    title = "1. Multi-Track Timeline",
                    body = "• Tap any clip, title, sticker, or audio block to select it.\n• Drag left/right handles on the timeline to trim start and end points.\n• Pinch or use +/- zoom buttons to inspect frame-level timing.\n• Tap the diamond icon between two clips to add Fade, Slide, Zoom, or Wipe transitions."
                )
                GuideCard(
                    title = "2. Pro Video Tools",
                    body = "• Split & Freeze: Position the white playhead line and tap Split or Freeze Frame (3s).\n• Reverse & Speed: Reverse clips on-device or change speed from 0.1x slow-mo to 10x timelapse.\n• Filters & Chroma Key: Apply 16 presets, 9 manual color sliders, Vignette, Background Blur, or Green Screen Chroma Key."
                )
                GuideCard(
                    title = "3. Overlays, Text & Keyframes",
                    body = "• Drag text, stickers, shapes, or Picture-in-Picture overlays directly on the preview canvas.\n• Use Keyframes to animate Position, Scale, Rotation, and Opacity smoothly over time."
                )
                GuideCard(
                    title = "4. Audio, Voice-Over & Captions",
                    body = "• Import music from your device, extract audio from any video clip, or record a live Voice-Over.\n• Auto Captions uses your device's Speech Recognition when available, or lets you edit timed captions manually."
                )
                GuideCard(
                    title = "5. Keyboard Shortcuts (Tablets & Laptops)",
                    body = "• Space: Play / Pause\n• S: Split selected clip at playhead\n• Delete / Backspace: Remove selected item\n• Ctrl+Z / Ctrl+Y (or Ctrl+Shift+Z): Undo / Redo\n• Ctrl+D: Duplicate selected item\n• Left / Right Arrows: Step playhead ±0.1s"
                )
                GuideCard(
                    title = "6. Installing on Android Phones",
                    body = "• Export the signed APK from AI Studio's Build / Export menu.\n• Transfer or download the APK onto your Android phone and open it to install ClipForge directly onto your home screen—runs full-screen and 100% offline."
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun GuideCard(title: String, body: String) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
