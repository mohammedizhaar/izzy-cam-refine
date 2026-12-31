package com.izzy.cam

import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Composable
fun IzzySettingsPage(
    accentColorIndex: Int,
    onAccentColor: (Int) -> Unit,
    onClose: () -> Unit,
    cameraSettingsContent: @Composable (onBack: () -> Unit) -> Unit
) {
    var selectedPage by remember { mutableStateOf<String?>(null) }
    when (selectedPage) {
        "app" -> AppSettingsPage(accentColorIndex, onAccentColor) { selectedPage = null }
        "camera" -> cameraSettingsContent { selectedPage = null }
        "moments" -> SettingsCategoryPage(
            title = "moments",
            eyebrow = "VIDEO CREATION",
            description = "Settings for your daily Moments, clip selection and finished video.",
            onBack = { selectedPage = null }
        )
        "gallery" -> SettingsCategoryPage(
            title = "gallery",
            eyebrow = "YOUR MEDIA",
            description = "Gallery-specific preferences are kept separate from camera and Moments settings.",
            onBack = { selectedPage = null }
        )
        else -> SettingsHomePage(onClose) { selectedPage = it }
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
            SettingsHubRow("app", "01", "Appearance and app-wide preferences") { onSelect("app") }
            SettingsHubRow("camera", "02", "Capture, lenses and camera hardware") { onSelect("camera") }
            SettingsHubRow("moments", "03", "Clips, editing and video export") { onSelect("moments") }
            SettingsHubRow("gallery", "04", "Browse and manage your media") { onSelect("gallery") }
        }
    }
}

@Composable
private fun SettingsHubRow(title: String, number: String, subtitle: String, onSelect: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable { onSelect() }.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("izzy_camera_preferences", android.content.Context.MODE_PRIVATE) }
    var selectedFilter by remember {
        mutableStateOf(runCatching { FilmFilter.valueOf(preferences.getString("active_film_filter", FilmFilter.NATURAL.name) ?: FilmFilter.NATURAL.name) }.getOrDefault(FilmFilter.NATURAL))
    }
    var adjustmentsByFilter by remember {
        mutableStateOf(runCatching {
            val saved = JSONObject(preferences.getString("film_look_adjustments", "{}") ?: "{}")
            listOf(FilmFilter.CINE, FilmFilter.MONOCHROME, FilmFilter.LEICA_BW, FilmFilter.NIHON)
                .associateWith { FilmLookAdjustments.fromJson(saved.optJSONObject(it.name)) }
        }.getOrElse {
            listOf(FilmFilter.CINE, FilmFilter.MONOCHROME, FilmFilter.LEICA_BW, FilmFilter.NIHON)
                .associateWith { FilmLookAdjustments() }
        })
    }
    var saveOriginalToo by remember { mutableStateOf(preferences.getBoolean("save_original_too", false)) }
    val currentAdjustments = adjustmentsByFilter[selectedFilter] ?: FilmLookAdjustments()
    LaunchedEffect(selectedFilter) { preferences.edit().putString("active_film_filter", selectedFilter.name).apply() }
    LaunchedEffect(adjustmentsByFilter) {
        val json = JSONObject()
        adjustmentsByFilter.forEach { (filter, value) -> json.put(filter.name, value.toJson()) }
        preferences.edit().putString("film_look_adjustments", json.toString()).apply()
    }
    LaunchedEffect(saveOriginalToo) { preferences.edit().putBoolean("save_original_too", saveOriginalToo).apply() }
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SettingsPageHeader("app", onBack)
            Text("APPEARANCE", color = TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("accent colour", color = TextBright, fontSize = 30.sp, fontWeight = FontWeight.Light)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPalette.forEachIndexed { index, colour ->
                    Column(Modifier.weight(1f).clickable { onAccentColor(index) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.fillMaxWidth().height(42.dp).background(colour))
                        Text(if (accentColorIndex == index) "✓" else AccentNames[index].take(1), color = if (accentColorIndex == index) colour else TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text("The accent colour is used by the app's interface and editing controls.", color = TextDim, fontSize = 12.sp)
            Box(Modifier.fillMaxWidth().height(1.dp).background(GridLine))
            Text("FILM LOOK EDITOR", color = TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            FilmLookEditor(
                selected = selectedFilter,
                onSelect = { selectedFilter = it },
                adjustments = currentAdjustments,
                onAdjustments = { value -> adjustmentsByFilter = adjustmentsByFilter + (selectedFilter to value) }
            )
            SettingsChoiceRow("save original too", if (saveOriginalToo) "ON" else "OFF", "OFF BY DEFAULT • KEEP AN UNGRADED COPY") {
                saveOriginalToo = !saveOriginalToo
            }
        }
    }
}

@Composable
private fun SettingsCategoryPage(title: String, eyebrow: String, description: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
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


@Composable
fun CameraSettingsPage(
    is1080p: Boolean,
    onResolution: (Boolean) -> Unit,
    currentFps: Int,
    fpsOptions: List<Int>,
    onFps: (Int) -> Unit,
    currentClipSec: Int,
    clipDurations: List<Int>,
    onClipDuration: (Int) -> Unit,
    customTimelapseIntervalSec: Float,
    onCustomTimelapseInterval: (Float) -> Unit,
    onResetExposure: () -> Unit,
    allLenses: List<DetectedLens>,
    hardwareInventory: List<CameraHardwareEntry>,
    legacyInventory: List<LegacyCameraDiagnostic>,
    cameraXInventory: List<String>,
    cameraXPhysicalInventory: List<CameraXPhysicalDiagnostic>,
    camera2DiscoveryReport: Camera2DiscoveryReport,
    camera2LensControlEntries: List<Camera2DiscoveryEntry>,
    advancedCamera2LensEntries: List<Camera2DiscoveryEntry>,
    enabledAdvancedCamera2Ids: Set<String>,
    onToggleAdvancedCamera2Lens: (String) -> Unit,
    camera2DiscoveryEnabled: Boolean,
    onToggleCamera2Discovery: (Boolean) -> Unit,
    enabledCamera2Ids: Set<String>,
    onToggleCamera2Lens: (String) -> Unit,
    onRescanCamera2: () -> Unit,
    sensorNames: Map<String, String>,
    onSensorNameChange: (String, String) -> Unit,
    disabledLensKeys: Set<String>,
    onToggleLens: (DetectedLens) -> Unit,
    onOpenEditor: () -> Unit,
    onClose: () -> Unit
) {
    var showCamera2DiscoverPage by remember { mutableStateOf(false) }
    if (showCamera2DiscoverPage) {
        Camera2DiscoverPage(camera2DiscoveryReport) { showCamera2DiscoverPage = false }
        return
    }
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("camera", color = TextBright, fontSize = 34.sp, fontWeight = FontWeight.Light)
                Text("‹ BACK", color = NeonLime, fontSize = 12.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Text("VIDEO QUALITY", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            SettingsChoiceRow("resolution", if (is1080p) "1080P" else "720P", "TAP TO CHANGE") { onResolution(!is1080p) }
            SettingsChoiceRow("frame rate", "$currentFps FPS", "NEXT AVAILABLE • LOW FPS APPLIED ON EXPORT") { onFps(fpsOptions[(fpsOptions.indexOf(currentFps) + 1) % fpsOptions.size]) }
            Text("The selected FPS is a capture target; CameraX and the selected lens may use the nearest supported range. Below 24 FPS is finalized during export. 48/60/120 FPS require matching camera hardware support.", color = TextDim, fontSize = 10.sp)
            SettingsChoiceRow("default clip length", if (currentClipSec == 0) "FREE" else "${currentClipSec} SEC", "NEXT AVAILABLE") { onClipDuration(clipDurations[(clipDurations.indexOf(currentClipSec) + 1) % clipDurations.size]) }
            Text("TIMELAPSE", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("custom frame interval (seconds)", color = TextBright, fontSize = 13.sp)
            BasicTextField(value = String.format(java.util.Locale.US, "%.1f", customTimelapseIntervalSec), onValueChange = { text -> text.toFloatOrNull()?.takeIf { it > 0f && it.isFinite() }?.let { onCustomTimelapseInterval(it.coerceIn(0.1f, 3600f)) } }, singleLine = true, textStyle = TextStyle(color = TextBright, fontSize = 18.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.fillMaxWidth().background(CellSurface).padding(14.dp))
            Text("One still frame is captured at each interval and stitched into a 24 FPS video.", color = TextDim, fontSize = 10.sp)
            Text("CAMERA CONTROLS", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            SettingsChoiceRow("EXPOSURE / ISO / FOCUS", "RESET TO AUTO", "CLEAR MANUAL OVERRIDES", onResetExposure)
            SettingsChoiceRow("Camera2 Discover", "OPEN", "READ-ONLY CAMERA ID AND SENSOR INVENTORY") { showCamera2DiscoverPage = true }
            SettingsChoiceRow(
                "Camera2 lens discovery",
                if (camera2DiscoveryEnabled) "ON" else "OFF",
                "SCAN FOR ADDITIONAL LENSES • OFF BY DEFAULT"
            ) { onToggleCamera2Discovery(!camera2DiscoveryEnabled) }
            if (camera2DiscoveryEnabled) {
                SettingsChoiceRow(
                    "Rescan Camera2 lenses",
                    "${camera2DiscoveryReport.entries.size} FOUND",
                    "REFRESH READ-ONLY INVENTORY",
                    onRescanCamera2
                )
            }
            Text("CAMERA API DIAGNOSTICS", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("Independent read-only inventories. Camera1 entries are legacy indices; CameraX entries are the IDs CameraX can bind. Neither diagnostic changes the active camera session.", color = TextDim, fontSize = 10.sp)
            Text("CAMERA1 LEGACY • ${legacyInventory.size} ENTRIES", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (legacyInventory.isEmpty()) {
                Text("Camera1 returned no legacy camera indices (or the legacy API is unavailable).", color = TextDim, fontSize = 10.sp)
            } else {
                legacyInventory.forEach { legacy ->
                    Text("Index ${legacy.index}  •  ${legacy.facing}  •  orientation ${legacy.orientationDegrees}°", color = TextBright, fontSize = 11.sp)
                }
            }
            Text("CAMERAX AVAILABLE CAMERAS • ${cameraXInventory.size} ENTRIES", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (cameraXInventory.isEmpty()) {
                Text("CameraX inventory not available yet, or CameraX reported no bindable cameras.", color = TextDim, fontSize = 10.sp)
            } else {
                cameraXInventory.forEach { cameraId ->
                    Text("CameraX ID: $cameraId", color = TextBright, fontSize = 11.sp)
                }
            }
            Text("CAMERAX PHYSICAL CAMERA DIAGNOSTICS • ${cameraXPhysicalInventory.size} ENTRIES", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("Read-only physical CameraInfo returned by CameraX 1.4+. No camera is opened and the active preview is not rebound.", color = TextDim, fontSize = 10.sp)
            if (cameraXPhysicalInventory.isEmpty()) {
                Text("CameraX physical-camera query has not returned results.", color = TextDim, fontSize = 10.sp)
            } else {
                cameraXPhysicalInventory.forEach { physical ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(CellSurface).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (physical.physicalCameraId == null) "PARENT ${physical.parentCameraId} • NO PHYSICAL CHILDREN RETURNED"
                            else "PHYSICAL ${physical.physicalCameraId} • PARENT ${physical.parentCameraId}",
                            color = TextBright, fontSize = 11.sp, fontWeight = FontWeight.Bold
                        )
                        Text("Logical multi-camera supported: ${physical.logicalMultiCameraSupported} • Facing: ${physical.facing}", color = TextDim, fontSize = 9.sp)
                        Text("Focal lengths: ${physical.focalLengthsMm.takeIf { it.isNotEmpty() }?.joinToString { "${it}mm" } ?: "Not reported"} • Min focus: ${physical.minimumFocusDistance?.toString() ?: "Not reported"}", color = TextDim, fontSize = 9.sp)
                        Text("Pixels: ${physical.pixelWidth?.let { "${it}×${physical.pixelHeight}" } ?: "Not reported"} • Sensor: ${physical.sensorWidthMm?.let { "${it}×${physical.sensorHeightMm} mm" } ?: "Not reported"}", color = TextDim, fontSize = 9.sp)
                    }
                }
            }
            Text("CAMERA HARDWARE INVENTORY", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(
                "${hardwareInventory.size} entries reported by Android. Logical camera IDs and physical sensor IDs are shown separately; nothing is filtered by lens type.",
                color = TextDim, fontSize = 10.sp
            )
            hardwareInventory.forEach { sensor ->
                val customName = sensorNames[sensor.key].orEmpty()
                val fallbackName = if (sensor.physicalCameraId == null) "Camera ${sensor.parentCameraId}" else "Physical sensor ${sensor.physicalCameraId}"
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(CellSurface).padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BasicTextField(
                        value = customName,
                        onValueChange = { onSensorNameChange(sensor.key, it) },
                        singleLine = true,
                        textStyle = TextStyle(color = TextBright, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        decorationBox = { inner ->
                            if (customName.isBlank()) Text(fallbackName + " • tap to name", color = TextDim, fontSize = 14.sp)
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        if (sensor.physicalCameraId == null) "LOGICAL / OPENABLE CAMERA  •  ID ${sensor.parentCameraId}"
                        else "PHYSICAL SENSOR  •  PARENT ${sensor.parentCameraId}  •  ID ${sensor.physicalCameraId}",
                        color = NeonLime, fontSize = 9.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Facing: ${cameraFacingLabel(sensor.facing)}  •  Hardware: ${cameraHardwareLevelLabel(sensor.hardwareLevel)}",
                        color = TextDim, fontSize = 9.sp
                    )
                    Text(
                        "Focal: ${sensor.focalLengths.takeIf { it.isNotEmpty() }?.joinToString { "${it}mm" } ?: "Not reported"}  •  Min focus: ${sensor.minimumFocusDistance?.let { "${it} diopters" } ?: "Not reported"}",
                        color = TextDim, fontSize = 9.sp
                    )
                    Text(
                        "Sensor: ${sensor.sensorWidthMm?.let { "${it}mm" } ?: "?"} × ${sensor.sensorHeightMm?.let { "${it}mm" } ?: "?"}  •  Pixels: ${sensor.pixelWidth?.let { "${it}×${sensor.pixelHeight}" } ?: "Not reported"}",
                        color = TextDim, fontSize = 9.sp
                    )
                    Text("Flash: ${sensor.flashAvailable?.toString() ?: "Not reported"}  •  ${sensor.metadataSource}", color = TextDim, fontSize = 9.sp)
                    Text("Capabilities: ${cameraCapabilityLabels(sensor.capabilities)}", color = TextDim, fontSize = 9.sp)
                }
            }
            Text("CAMERA LENS CONTROLS", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("These are the current viewfinder choices. Tap to hide or restore a choice; the raw hardware inventory above is never filtered.", color = TextDim, fontSize = 10.sp)
            allLenses.forEach { lens ->
                val key = lensPreferenceKey(lens)
                val disabled = key in disabledLensKeys
                val lensName = if (lens.isFront) "FRONT • ${lens.mmLabel}" else "${lens.subLabel} • ${lens.mmLabel}"
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(CellSurface).clickable {
                            if (!disabled && allLenses.count { lensPreferenceKey(it) !in disabledLensKeys } <= 1) return@clickable
                            onToggleLens(lens)
                        }.padding(13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(lensName, color = if (disabled) TextDim else TextBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("ID ${lens.physicalCameraId ?: lens.cameraId}", color = TextDim, fontSize = 9.sp)
                    }
                    Text(if (disabled) "HIDDEN" else "VISIBLE", color = if (disabled) TextDim else NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (camera2DiscoveryEnabled) {
                Text("ADDITIONAL CAMERA2 LENSES", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Enable a newly discovered standard lens to add it to the camera's LENS tile. Macro and depth sensors remain advanced-only and are not added here.", color = TextDim, fontSize = 10.sp)
                if (camera2LensControlEntries.isEmpty()) {
                    Text("No additional standard lenses found. Run a rescan after enabling discovery.", color = TextDim, fontSize = 10.sp)
                } else {
                    camera2LensControlEntries.forEach { entry ->
                        val enabled = entry.cameraId in enabledCamera2Ids
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(CellSurface)
                                .clickable { onToggleCamera2Lens(entry.cameraId) }.padding(13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${camera2LensDisplayLabel(entry)} • ID ${entry.cameraId}", color = if (enabled) TextBright else TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("Camera2 additional lens", color = TextDim, fontSize = 9.sp)
                            }
                            Text(if (enabled) "ON • IN LENS TILE" else "ADD TO LENS TILE", color = if (enabled) NeonLime else TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (camera2DiscoveryEnabled) {
                Text("ADVANCED / ADDITIONAL CAMERA2 SENSORS", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Macro and depth sensors are excluded from the normal lens list. Enable one here only if you intentionally want to test it; unsupported sensors may not provide photo or video output.", color = TextDim, fontSize = 10.sp)
                if (advancedCamera2LensEntries.isEmpty()) {
                    Text("No advanced macro or depth entries with readable metadata were found.", color = TextDim, fontSize = 10.sp)
                } else {
                    advancedCamera2LensEntries.forEach { entry ->
                        val enabled = entry.cameraId in enabledAdvancedCamera2Ids
                        val depth = entry.capabilities.contains(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT)
                        val label = if (depth) "DEPTH" else "MACRO"
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(CellSurface)
                                .clickable { onToggleAdvancedCamera2Lens(entry.cameraId) }.padding(13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("ADVANCED • $label • ID ${entry.cameraId}", color = if (enabled) TextBright else TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("Optional Camera2-only test lens", color = TextDim, fontSize = 9.sp)
                            }
                            Text(if (enabled) "ON • IN LENS TILE" else "ENABLE", color = if (enabled) NeonLime else TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Text("Long photo exposures are limited by the selected camera sensor's hardware range, up to 30 seconds.", color = TextDim, fontSize = 11.sp)
        }
    }
}

@Composable
fun SettingsChoiceRow(title: String, value: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(CellSurface).clickable { onClick() }.padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = TextBright, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(hint, color = TextDim, fontSize = 9.sp)
        }
        Text(value, color = NeonLime, fontSize = 19.sp, fontWeight = FontWeight.Light)
    }
}


 
@Composable
private fun Camera2DiscoverPage(report: Camera2DiscoveryReport, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("camera2 discover", color = TextBright, fontSize = 32.sp, fontWeight = FontWeight.Light)
                Text("‹ BACK", color = NeonLime, fontSize = 12.sp, modifier = Modifier.clickable { onBack() }.padding(8.dp))
            }
            Text("READ-ONLY HARDWARE DISCOVERY • CAMERAS ARE NOT OPENED OR REBOUND", color = TextDim, fontSize = 10.sp)
            Text("ADVERTISED IDS • ${report.advertisedCameraIds.joinToString()}", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("PHYSICAL CHILD IDS • ${report.physicalChildIds.joinToString()}", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            report.entries.forEach { entry ->
                val advanced = isAdvancedCamera2Entry(entry)
                Column(Modifier.fillMaxWidth().background(CellSurface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("CAMERA ID ${entry.cameraId} • ${entry.discoverySource}", color = TextBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (advanced) "ADVANCED SENSOR • MACRO / DEPTH • NOT IN NORMAL LENS SELECTOR" else "STANDARD CAMERA2 ENTRY", color = NeonLime, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("Parent: ${entry.parentLogicalId ?: "None"} • Facing: ${cameraFacingLabel(entry.facing)} • Hardware: ${cameraHardwareLevelLabel(entry.hardwareLevel)}", color = TextDim, fontSize = 10.sp)
                    Text("Focal: ${entry.focalLengthsMm.joinToString { "${it}mm" }.ifBlank { "Not reported" }} • Min focus: ${entry.minimumFocusDistance ?: "Not reported"}", color = TextDim, fontSize = 10.sp)
                    Text("Sensor: ${entry.sensorWidthMm ?: "?"} × ${entry.sensorHeightMm ?: "?"} mm • Pixels: ${entry.pixelWidth ?: "?"} × ${entry.pixelHeight ?: "?"}", color = TextDim, fontSize = 10.sp)
                    Text("AF modes: ${entry.autofocusModes.joinToString()} • Capabilities: ${cameraCapabilityLabels(entry.capabilities)}", color = TextDim, fontSize = 10.sp)
                    Text("Metadata: ${if (entry.metadataAvailable) "available" else "unavailable"} • Zoom: ${entry.zoomRatioRange ?: entry.maxDigitalZoom?.toString() ?: "Not reported"}", color = TextDim, fontSize = 10.sp)
                }
            }
            Text("CANDIDATE ID PROBES", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            report.probeAttempts.forEach { attempt ->
                Text("ID ${attempt.cameraId} • ${if (attempt.accepted) "METADATA RETURNED" else "UNAVAILABLE"} • ${attempt.detail}", color = TextDim, fontSize = 10.sp)
            }
        }
    }
}

private fun isAdvancedCamera2Entry(entry: Camera2DiscoveryEntry): Boolean {
    val depth = entry.capabilities.contains(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT)
    val focal = entry.focalLengthsMm.firstOrNull() ?: 0f
    val diagonal = if ((entry.sensorWidthMm ?: 0f) > 0f && (entry.sensorHeightMm ?: 0f) > 0f) kotlin.math.hypot(entry.sensorWidthMm!!.toDouble(), entry.sensorHeightMm!!.toDouble()).toFloat() else 0f
    val equivalent = if (focal > 0f && diagonal > 0f) focal * (43.27f / diagonal) else 0f
    return depth || ((entry.minimumFocusDistance ?: 0f) >= 5f && equivalent in 24.1f..49.9f)
}
