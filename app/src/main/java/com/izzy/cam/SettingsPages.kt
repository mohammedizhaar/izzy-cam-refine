package com.izzy.cam

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun IzzySettingsPage(
    accentColorIndex: Int,
    onAccentColor: (Int) -> Unit,
    onClose: () -> Unit,
    cameraSettingsContent: @Composable () -> Unit
) {
    var selectedPage by remember { mutableStateOf<String?>(null) }
    when (selectedPage) {
        "app" -> AppSettingsPage(accentColorIndex, onAccentColor, onBack = { selectedPage = null })
        "camera" -> cameraSettingsContent()
        "moments" -> SettingsCategoryPage(
            title = "moments",
            eyebrow = "VIDEO CREATION",
            description = "Settings for your daily Moments, clip selection and finished video.",
            onBack = { selectedPage = null }
        )
        "gallery" -> SettingsCategoryPage(
            title = "gallery",
            eyebrow = "YOUR MEDIA",
            description = "Gallery-specific preferences will live here, separate from camera and Moments settings.",
            onBack = { selectedPage = null }
        )
        else -> SettingsHomePage(
            onClose = onClose,
            onSelect = { selectedPage = it }
        )
    }
}

@Composable
private fun SettingsHomePage(onClose: () -> Unit, onSelect: (String) -> Unit) {
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("settings", color = TextBright, fontSize = 42.sp, fontWeight = FontWeight.Light)
                Text("DONE  ✕", color = NeonLime, fontSize = 12.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Text("MAKE IT YOURS", color = TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp, bottom = 28.dp))
            SettingsHubRow("app", "01", "Appearance and app-wide preferences", onSelect = { onSelect("app") })
            SettingsHubRow("camera", "02", "Capture, lenses and camera hardware", onSelect = { onSelect("camera") })
            SettingsHubRow("moments", "03", "Clips, editing and video export", onSelect = { onSelect("moments") })
            SettingsHubRow("gallery", "04", "Browse and manage your media", onSelect = { onSelect("gallery") })
        }
    }
}

@Composable
private fun SettingsHubRow(title: String, number: String, subtitle: String, onSelect: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable { onSelect() }.padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(number, color = NeonLime, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
            Text(title, color = TextBright, fontSize = 30.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.weight(1f))
            Text("›", color = NeonLime, fontSize = 30.sp, fontWeight = FontWeight.Light)
        }
        Text(subtitle, color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(start = 34.dp))
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(1.dp).background(GridLine))
    }
}

@Composable
private fun AppSettingsPage(accentColorIndex: Int, onAccentColor: (Int) -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsPageHeader("app", onBack)
            Text("APPEARANCE", color = TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("accent colour", color = TextBright, fontSize = 30.sp, fontWeight = FontWeight.Light)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPalette.forEachIndexed { index, colour ->
                    Column(
                        Modifier.weight(1f).clickable { onAccentColor(index) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().height(42.dp).background(colour))
                        Text(if (accentColorIndex == index) "✓" else AccentNames[index].take(1), color = if (accentColorIndex == index) colour else TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text("The accent colour is used by the app's interface and editing controls.", color = TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsCategoryPage(title: String, eyebrow: String, description: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsPageHeader(title, onBack)
            Text(eyebrow, color = TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(description, color = TextBright, fontSize = 21.sp, fontWeight = FontWeight.Light)
            Box(Modifier.fillMaxWidth().height(1.dp).background(GridLine))
            Text("No additional preferences are currently available in this section.", color = TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsPageHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = TextBright, fontSize = 40.sp, fontWeight = FontWeight.Light)
        Text("‹ BACK", color = NeonLime, fontSize = 12.sp, modifier = Modifier.clickable { onBack() }.padding(8.dp))
    }
}
