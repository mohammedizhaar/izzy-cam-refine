package com.izzy.cam

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.media.MediaScannerConnection
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.OrientationEventListener
import android.view.Surface
import android.view.TextureView
import android.os.Environment
import android.provider.MediaStore
import android.util.Range
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraFilter
import androidx.camera.core.CameraInfo
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.CameraSelector
import androidx.camera.core.AspectRatio
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

fun formatShutterTime(nanos: Long): String {
    val seconds = nanos.coerceAtLeast(1L) / 1_000_000_000.0
    return if (seconds >= 1.0) "${seconds.roundToInt()}S" else "1/${(1.0 / seconds).roundToInt().coerceAtLeast(1)}"
}

@OptIn(ExperimentalCamera2Interop::class)
fun activeLensCharacteristics(
    context: Context,
    camera: Camera?,
    lens: DetectedLens
): CameraCharacteristics? {
    val logicalCameraId = lens.cameraId.ifBlank {
        camera?.let { Camera2CameraInfo.from(it.cameraInfo).cameraId } ?: return null
    }
    return try {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val logical = manager.getCameraCharacteristics(logicalCameraId)
        if (lens.physicalCameraId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            manager.getCameraCharacteristics(lens.physicalCameraId)
        } else logical
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalCamera2Interop::class)
fun supportedShutterRange(
    context: Context,
    camera: Camera?,
    lens: DetectedLens,
    photoMode: Boolean,
    fps: Int
): Range<Long>? {
    val characteristics = activeLensCharacteristics(context, camera, lens)
    val exposure = characteristics?.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        ?: camera?.let { Camera2CameraInfo.from(it.cameraInfo).getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE) }
        ?: return null
    val maxFrame = characteristics?.get(CameraCharacteristics.SENSOR_INFO_MAX_FRAME_DURATION)
        ?: camera?.let { Camera2CameraInfo.from(it.cameraInfo).getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_MAX_FRAME_DURATION) }
        ?: 30_000_000_000L
    val capabilities = characteristics?.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        ?: camera?.let {
            Camera2CameraInfo.from(it.cameraInfo).getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        }
    val manualSensor = capabilities?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) ?: false
    val lower = exposure.lower.coerceAtLeast(1L)
    val frameLimit = if (photoMode) 30_000_000_000L else 1_000_000_000L / fps.coerceAtLeast(1)
    val hardwareLimit = minOf(exposure.upper, maxFrame, frameLimit)
    val upper = if (!photoMode && !manualSensor) minOf(hardwareLimit, 66_666_666L) else hardwareLimit
    return Range(lower, upper.coerceAtLeast(lower))
}

@OptIn(ExperimentalCamera2Interop::class)
private fun supportsVideoStabilization(context: Context, lens: DetectedLens): Boolean {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val characteristics = mutableListOf<CameraCharacteristics>()
    runCatching {
        if (lens.cameraId.isNotBlank()) characteristics += manager.getCameraCharacteristics(lens.cameraId)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        lens.physicalCameraId?.let { physicalId ->
            runCatching { characteristics += manager.getCameraCharacteristics(physicalId) }
        }
    }
    return characteristics.any { chars ->
        chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            ?.contains(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON) == true
    }
}

fun getDraftsDir(context: Context): File {
    val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
    return File(base, "drafts").apply { if (!exists()) mkdirs() }
}

fun saveDraftsManifest(context: Context, clips: List<RecordedClip>) {
    try {
        val dir = getDraftsDir(context)
        val arr = JSONArray()
        for (c in clips) {
            if (!c.file.exists()) continue
            val obj = JSONObject().apply {
                put("id", c.id)
                put("fileName", c.file.name)
                put("filter", c.filter.name)
                put("targetFps", c.targetFps)
                put("is1080p", c.is1080p)
                put("lensLabel", c.lensLabel)
                put("durationSec", c.durationSec.toDouble())
                put("trimStartMs", c.trimStartMs)
                put("trimEndMs", c.trimEndMs)
            }
            arr.put(obj)
        }
        File(dir, "drafts_manifest.json").writeText(arr.toString())
    } catch (_: Exception) {
    }
}

fun loadDraftsFromDisk(context: Context): List<RecordedClip> {
    val dir = getDraftsDir(context)
    val manifest = File(dir, "drafts_manifest.json")
    val result = mutableListOf<RecordedClip>()
    val seenNames = mutableSetOf<String>()

    if (manifest.exists()) {
        try {
            val arr = JSONArray(manifest.readText())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val name = obj.optString("fileName")
                val file = File(dir, name)
                if (file.exists() && file.length() > 0L) {
                    val meta = extractClipMetadata(file)
                    val filterName = obj.optString("filter", FilmFilter.NATURAL.name)
                    val filter = when (filterName) {
                        "BW" -> FilmFilter.MONOCHROME
                        "VIVID", "LEICA", "FUJI" -> FilmFilter.NATURAL
                        else -> FilmFilter.entries.firstOrNull { it.name == filterName } ?: FilmFilter.NATURAL
                    }
                    result.add(
                        RecordedClip(
                            id = obj.optLong("id", System.nanoTime() + i),
                            file = file,
                            filter = filter,
                            targetFps = obj.optInt("targetFps", 24),
                            is1080p = obj.optBoolean("is1080p", true),
                            lensLabel = obj.optString("lensLabel", "25MM"),
                            durationSec = obj.optDouble("durationSec", meta.first.toDouble()).toFloat(),
                            thumbnail = meta.second,
                            trimStartMs = obj.optLong("trimStartMs", 0L),
                            trimEndMs = obj.optLong("trimEndMs", -1L)
                        )
                    )
                    seenNames.add(name)
                }
            }
        } catch (_: Exception) {
        }
    }

    val extraFiles = dir.listFiles { f -> f.isFile && f.extension.equals("mp4", ignoreCase = true) && f.name !in seenNames }
        ?.sortedBy { it.lastModified() }
        ?: emptyList()

    for (f in extraFiles) {
        if (f.length() > 0L) {
            val meta = extractClipMetadata(f)
            result.add(
                RecordedClip(
                    id = System.nanoTime(),
                    file = f,
                    filter = FilmFilter.NATURAL,
                    targetFps = 24,
                    is1080p = true,
                    lensLabel = "25MM",
                    durationSec = meta.first,
                    thumbnail = meta.second
                )
            )
        }
    }

    return result
}

data class CameraHardwareEntry(
    val parentCameraId: String,
    val physicalCameraId: String?,
    val facing: Int?,
    val hardwareLevel: Int?,
    val focalLengths: List<Float>,
    val minimumFocusDistance: Float?,
    val sensorWidthMm: Float?,
    val sensorHeightMm: Float?,
    val pixelWidth: Int?,
    val pixelHeight: Int?,
    val capabilities: List<Int>,
    val flashAvailable: Boolean?,
    val metadataSource: String
) {
    val key: String get() = "$parentCameraId|${physicalCameraId.orEmpty()}"
}

data class CameraXPhysicalDiagnostic(
    val parentCameraId: String,
    val logicalMultiCameraSupported: Boolean,
    val physicalCameraId: String?,
    val facing: String,
    val focalLengthsMm: List<Float>,
    val minimumFocusDistance: Float?,
    val pixelWidth: Int?,
    val pixelHeight: Int?,
    val sensorWidthMm: Float?,
    val sensorHeightMm: Float?
)

private fun probeCameraXPhysicalInventory(provider: ProcessCameraProvider): List<CameraXPhysicalDiagnostic> {
    val results = mutableListOf<CameraXPhysicalDiagnostic>()
    provider.availableCameraInfos.forEach { parentInfo ->
        val parentId = runCatching { Camera2CameraInfo.from(parentInfo).cameraId }
            .getOrElse { "Unknown parent (${parentInfo.hashCode()})" }
        val logicalSupported = runCatching { parentInfo.isLogicalMultiCameraSupported }.getOrDefault(false)
        val physicalInfos = runCatching { parentInfo.physicalCameraInfos }.getOrDefault(emptySet())
        if (physicalInfos.isEmpty()) {
            results += CameraXPhysicalDiagnostic(
                parentCameraId = parentId,
                logicalMultiCameraSupported = logicalSupported,
                physicalCameraId = null,
                facing = "No physical CameraInfo returned",
                focalLengthsMm = emptyList(),
                minimumFocusDistance = null,
                pixelWidth = null,
                pixelHeight = null,
                sensorWidthMm = null,
                sensorHeightMm = null
            )
        } else {
            physicalInfos.forEach { physicalInfo ->
                val camera2Info = runCatching { Camera2CameraInfo.from(physicalInfo) }.getOrNull()
                val physicalId = runCatching { camera2Info?.cameraId }.getOrNull()
                val focalLengths = runCatching {
                    camera2Info?.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                }.getOrNull()
                val pixelArray = runCatching {
                    camera2Info?.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                }.getOrNull()
                val physicalSize = runCatching {
                    camera2Info?.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                }.getOrNull()
                val facing = runCatching {
                    camera2Info?.getCameraCharacteristic(CameraCharacteristics.LENS_FACING)
                }.getOrNull()
                val minFocus = runCatching {
                    camera2Info?.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
                }.getOrNull()
                results += CameraXPhysicalDiagnostic(
                    parentCameraId = parentId,
                    logicalMultiCameraSupported = logicalSupported,
                    physicalCameraId = physicalId,
                    facing = cameraFacingLabel(facing),
                    focalLengthsMm = focalLengths?.toList().orEmpty(),
                    minimumFocusDistance = minFocus,
                    pixelWidth = pixelArray?.width,
                    pixelHeight = pixelArray?.height,
                    sensorWidthMm = physicalSize?.width,
                    sensorHeightMm = physicalSize?.height
                )
            }
        }
    }
    return results.sortedWith(compareBy<CameraXPhysicalDiagnostic> { it.parentCameraId }.thenBy { it.physicalCameraId.orEmpty() })
}

data class LegacyCameraDiagnostic(val index: Int, val facing: String, val orientationDegrees: Int)

private fun probeLegacyCameraInventory(): List<LegacyCameraDiagnostic> {
    return try {
        (0 until android.hardware.Camera.getNumberOfCameras()).map { index ->
            val info = android.hardware.Camera.CameraInfo()
            android.hardware.Camera.getCameraInfo(index, info)
            LegacyCameraDiagnostic(
                index = index,
                facing = when (info.facing) {
                    android.hardware.Camera.CameraInfo.CAMERA_FACING_BACK -> "BACK"
                    android.hardware.Camera.CameraInfo.CAMERA_FACING_FRONT -> "FRONT"
                    else -> "UNKNOWN (${info.facing})"
                },
                orientationDegrees = info.orientation
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun probeCameraHardware(context: Context): List<CameraHardwareEntry> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val result = mutableListOf<CameraHardwareEntry>()
    val ids = try { manager.cameraIdList.toList() } catch (_: Exception) { emptyList() }

    fun entry(parentId: String, physicalId: String?, chars: CameraCharacteristics?, source: String) {
        result.add(
            CameraHardwareEntry(
                parentCameraId = parentId,
                physicalCameraId = physicalId,
                facing = chars?.get(CameraCharacteristics.LENS_FACING),
                hardwareLevel = chars?.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL),
                focalLengths = chars?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.toList().orEmpty(),
                minimumFocusDistance = chars?.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE),
                sensorWidthMm = chars?.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)?.width,
                sensorHeightMm = chars?.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)?.height,
                pixelWidth = chars?.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)?.width,
                pixelHeight = chars?.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)?.height,
                capabilities = chars?.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toList().orEmpty(),
                flashAvailable = chars?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE),
                metadataSource = source
            )
        )
    }

    ids.forEach { id ->
        val chars = try { manager.getCameraCharacteristics(id) } catch (_: Exception) { null }
        entry(id, null, chars, if (chars == null) "Metadata unavailable" else "Camera ID")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && chars != null) {
            val physicalIds = try { chars.physicalCameraIds.toList().sorted() } catch (_: Exception) { emptyList() }
            physicalIds.forEach { physicalId ->
                val physicalChars = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try { manager.getCameraCharacteristics(physicalId) } catch (_: Exception) { null }
                } else null
                entry(
                    id,
                    physicalId,
                    physicalChars,
                    when {
                        physicalChars != null -> "Physical camera metadata"
                        Build.VERSION.SDK_INT == Build.VERSION_CODES.P -> "Physical ID listed; Android 9 exposes parent metadata only"
                        else -> "Physical ID listed; metadata unavailable"
                    }
                )
            }
        }
    }
    return result.distinctBy { it.key }
}

internal fun cameraFacingLabel(value: Int?): String = when (value) {
    CameraCharacteristics.LENS_FACING_BACK -> "BACK"
    CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
    CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNAL"
    null -> "UNKNOWN"
    else -> "UNKNOWN ($value)"
}

internal fun cameraHardwareLevelLabel(value: Int?): String = when (value) {
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL 3"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
    null -> "UNKNOWN"
    else -> "UNKNOWN ($value)"
}

internal fun cameraCapabilityLabels(values: List<Int>): String = values.map { value ->
    when (value) {
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE -> "BACKWARD COMPATIBLE"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR -> "MANUAL SENSOR"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING -> "MANUAL POST-PROCESSING"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW -> "RAW"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_PRIVATE_REPROCESSING -> "PRIVATE REPROCESSING"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_READ_SENSOR_SETTINGS -> "READ SENSOR SETTINGS"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE -> "BURST"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_YUV_REPROCESSING -> "YUV REPROCESSING"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT -> "DEPTH OUTPUT"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_CONSTRAINED_HIGH_SPEED_VIDEO -> "HIGH-SPEED VIDEO"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MOTION_TRACKING -> "MOTION TRACKING"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA -> "LOGICAL MULTI-CAMERA"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MONOCHROME -> "MONOCHROME"
        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_SECURE_IMAGE_DATA -> "SECURE IMAGE DATA"
        else -> "CAPABILITY $value"
    }
}.joinToString(" • ").ifBlank { "Not reported" }

private data class LensMetadata(
    val cameraId: String,
    val physicalCameraId: String?,
    val facing: Int,
    val opticalFocalLengthMm: Float,
    val equivalentFocalLengthMm: Float,
    val minFocusDiopters: Float,
    val megapixels: Float,
    val maxDigitalZoom: Float
)

private fun readLensMetadata(
    manager: CameraManager,
    cameraId: String,
    physicalCameraId: String? = null,
    characteristicsOverride: CameraCharacteristics? = null
): LensMetadata? {
    return try {
        val chars = characteristicsOverride ?: manager.getCameraCharacteristics(cameraId)
        // Depth-only sensors remain available in the separate Camera2 Discover page,
        // but never enter the normal photographic lens selector.
        val capabilities = (chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf())
        if (capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT)) return null
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
            ?: CameraCharacteristics.LENS_FACING_BACK
        // Some OEM auxiliary cameras omit focal-length metadata. Keep otherwise
        // usable color cameras discoverable; a zero value means "unknown".
        val opticalFocal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.filter { it > 0f }
            ?.minOrNull() ?: 0f
        val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val equivalentFocal = if (opticalFocal > 0f && sensorSize != null && sensorSize.width > 0f && sensorSize.height > 0f) {
            // 35mm full-frame diagonal is approximately 43.27mm.
            // Using the reported physical sensor dimensions avoids the old fixed 5.8x guess.
            val sensorDiagonal = kotlin.math.hypot(sensorSize.width.toDouble(), sensorSize.height.toDouble()).toFloat()
            opticalFocal * (43.27f / sensorDiagonal)
        } else {
            // If focal length or sensor dimensions are missing, retain the
            // actual optical value when known; never fabricate an equivalent.
            opticalFocal
        }
        val minFocus = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
        val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val megapixels = if (pixelArray != null) {
            pixelArray.width.toFloat() * pixelArray.height.toFloat() / 1_000_000f
        } else 0f
        val maxZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f
        LensMetadata(
            cameraId = cameraId,
            physicalCameraId = physicalCameraId,
            facing = facing,
            opticalFocalLengthMm = opticalFocal,
            equivalentFocalLengthMm = equivalentFocal,
            minFocusDiopters = minFocus,
            megapixels = megapixels,
            maxDigitalZoom = maxZoom
        )
    } catch (_: Exception) {
        null
    }
}

private fun focalLabel(mm: Float): String =
    if (mm > 0f) "${mm.roundToInt()}MM" else "LENS"

internal fun lensPreferenceKey(lens: DetectedLens): String {
    // Digital crop entries share a physical camera ID with their optical parent,
    // but must have independent visibility and selector entries.
    val digitalIdentity = if (lens.subLabel.contains("DIGITAL", ignoreCase = true) || lens.zoomRatio > 1.01f) {
        "|DIGITAL|${lens.subLabel}|${lens.zoomRatio}"
    } else ""
    return "${lens.cameraId}|${lens.physicalCameraId.orEmpty()}|${lens.isFront}$digitalIdentity"
}

internal fun camera2FallbackPreferenceKey(lens: DetectedLens): String =
    "${lens.cameraId}|${lens.physicalCameraId.orEmpty()}|${lens.subLabel}"

internal fun camera2FallbackStablePreferenceKey(lens: DetectedLens): String =
    "${lens.cameraId}|${lens.physicalCameraId.orEmpty()}"

internal fun camera2LensDisplayLabel(entry: Camera2DiscoveryEntry): String {
    val focal = entry.focalLengthsMm.firstOrNull() ?: 0f
    val diagonal = if ((entry.sensorWidthMm ?: 0f) > 0f && (entry.sensorHeightMm ?: 0f) > 0f)
        kotlin.math.hypot(entry.sensorWidthMm!!.toDouble(), entry.sensorHeightMm!!.toDouble()).toFloat() else 0f
    val equivalent = if (focal > 0f && diagonal > 0f) focal * (43.27f / diagonal) else 0f
    return when {
        entry.capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT) -> "DEPTH"
        equivalent in 1f..24f -> "UW"
        equivalent in 24.1f..49.9f && (entry.minimumFocusDistance ?: 0f) >= 5f -> "MACRO"
        equivalent >= 50f -> "TELE"
        focal > 0f -> "${focal}MM"
        else -> "CAM"
    }
}

private fun isAdvancedCamera2Lens(entry: Camera2DiscoveryEntry): Boolean {
    val depth = entry.capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT)
    val focal = entry.focalLengthsMm.firstOrNull() ?: 0f
    val diagonal = if ((entry.sensorWidthMm ?: 0f) > 0f && (entry.sensorHeightMm ?: 0f) > 0f)
        kotlin.math.hypot(entry.sensorWidthMm!!.toDouble(), entry.sensorHeightMm!!.toDouble()).toFloat() else 0f
    val equivalent = if (focal > 0f && diagonal > 0f) focal * (43.27f / diagonal) else 0f
    return depth || ((entry.minimumFocusDistance ?: 0f) >= 5f && equivalent in 24.1f..49.9f)
}

fun probeAllPhysicalLenses(context: Context): List<DetectedLens> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val cameraIds = try {
        manager.cameraIdList.toList()
    } catch (_: Exception) {
        emptyList()
    }
    if (cameraIds.isEmpty()) {
        return listOf(
            DetectedLens("", "AUTO", "BACK", false, false, useDirectIdFilter = false)
        )
    }

    val detected = mutableListOf<DetectedLens>()
    val backMetadata = mutableListOf<LensMetadata>()
    val frontMetadata = mutableListOf<LensMetadata>()
    val standaloneIds = cameraIds.toSet()

    // First collect cameras that Android exposes as independently openable IDs.
    for (id in cameraIds) {
        val metadata = readLensMetadata(manager, id) ?: continue
        if (metadata.facing == CameraCharacteristics.LENS_FACING_FRONT) frontMetadata.add(metadata)
        else backMetadata.add(metadata)
    }

    // Also inspect physical sensors hidden behind logical multi-camera IDs.
    // On Android 10+ these physical IDs can be queried but cannot be opened directly;
    // CameraX must bind their logical parent and request the corresponding zoom ratio.
    val logicalParentsWithReadablePhysicalLenses = mutableSetOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        for (logicalId in cameraIds) {
            val logicalChars = try { manager.getCameraCharacteristics(logicalId) } catch (_: Exception) { continue }
            if (logicalChars.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) continue
            val physicalIds = try { logicalChars.physicalCameraIds } catch (_: Exception) { emptySet<String>() }
            for (physicalId in physicalIds) {
                // IDs also listed as standalone cameras are already represented above.
                if (physicalId in standaloneIds) continue
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) continue
                val physicalChars = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try { manager.getCameraCharacteristics(physicalId) } catch (_: Exception) { null }
                } else null
                // A logical parent's metadata is not the physical sensor's metadata.
                // Never borrow it: preserve this child as unknown until the OEM exposes its own data.
                val physical = physicalChars?.let { readLensMetadata(manager, logicalId, physicalId, it) }
                    ?: LensMetadata(
                        cameraId = logicalId,
                        physicalCameraId = physicalId,
                        facing = CameraCharacteristics.LENS_FACING_BACK,
                        opticalFocalLengthMm = 0f,
                        equivalentFocalLengthMm = 0f,
                        minFocusDiopters = 0f,
                        megapixels = 0f,
                        maxDigitalZoom = 1f
                    )
                if (physical.facing != CameraCharacteristics.LENS_FACING_BACK) continue
                // Include physical children even when the parent omits focal metadata.
                // Unknown zoom/FOV is represented as 1x rather than silently dropping the lens.
                backMetadata.add(physical.copy(cameraId = logicalId, physicalCameraId = physicalId))
                logicalParentsWithReadablePhysicalLenses.add(logicalId)
            }
        }
    }

    // When a logical camera's physical children were readable, show those sensors
    // instead of also showing the aggregate logical camera as a duplicate lens tile.
    backMetadata.removeAll {
        it.physicalCameraId == null && it.cameraId in logicalParentsWithReadablePhysicalLenses
    }

    val primaryBack = backMetadata
        .filter { it.physicalCameraId == null || it.cameraId != it.physicalCameraId }
        .maxByOrNull { it.megapixels }
        ?: backMetadata.maxByOrNull { it.megapixels }
    val primaryEq = primaryBack?.equivalentFocalLengthMm ?: 0f
    // Create one tile per real rear camera. Physical children of logical cameras use
    // their parent ID and an optical zoom ratio; standalone IDs bind directly.
    for (metadata in backMetadata.distinctBy { it.cameraId to it.physicalCameraId }) {
        val relativeZoom = if (
            metadata.physicalCameraId != null &&
            primaryEq > 0f &&
            metadata.equivalentFocalLengthMm > 0f
        ) {
            metadata.equivalentFocalLengthMm / primaryEq
        } else 1f
        // Macro modules are often reported with a much shorter focal length
        // than the main camera. Do not reject them using a main-camera FOV ratio.
        // The close-focus capability plus low-resolution sensor distinguishes
        // the dedicated 2MP macro module on devices such as the Camon 20 Pro 5G.
        // Some dedicated macro modules (including fixed-focus 2MP modules)
        // report a zero minimum-focus distance. Identify those by low sensor
        // resolution and a normal/longer FOV; the ultra-wide remains separate.
        val isUltraWideCandidate = primaryEq > 0f &&
            metadata.equivalentFocalLengthMm > 0f &&
            metadata.equivalentFocalLengthMm < primaryEq * 0.78f
        // Keep a short-FOV ultra-wide from being mislabeled as macro. For
        // fixed-focus macro modules, use the low-resolution + near-main-FOV
        // signature even when the OEM reports zero minimum-focus distance.
        val isMacro = metadata.megapixels in 0.5f..4.5f &&
            !isUltraWideCandidate &&
            (metadata.minFocusDiopters >= 10f ||
                metadata.equivalentFocalLengthMm <= 0f ||
                primaryEq <= 0f ||
                metadata.equivalentFocalLengthMm >= primaryEq * 0.78f)
        val isUltraWide = !isMacro && isUltraWideCandidate
        val isTele = !isMacro && primaryEq > 0f && metadata.equivalentFocalLengthMm > primaryEq * 1.25f
        val tag = when {
            isMacro -> "MACRO"
            isUltraWide -> "ULTRA WIDE"
            isTele -> "TELE"
            metadata.physicalCameraId != null && metadata.megapixels <= 0f &&
                metadata.equivalentFocalLengthMm <= 0f -> "AUXILIARY"
            metadata == primaryBack -> "MAIN"
            else -> "WIDE"
        }
        val mm = focalLabel(metadata.equivalentFocalLengthMm)
        val label = if (isMacro) "MACRO $mm" else mm
        detected.add(
            DetectedLens(
                cameraId = metadata.cameraId,
                mmLabel = label,
                subLabel = tag,
                isFront = false,
                isMacro = isMacro,
                zoomRatio = relativeZoom.coerceAtLeast(0.5f),
                useDirectIdFilter = true,
                opticalFocalLengthMm = metadata.opticalFocalLengthMm,
                equivalentFocalLengthMm = metadata.equivalentFocalLengthMm,
                physicalCameraId = metadata.physicalCameraId
            )
        )
    }

    for (metadata in frontMetadata) {
        detected.add(
            DetectedLens(
                cameraId = metadata.cameraId,
                mmLabel = focalLabel(metadata.equivalentFocalLengthMm),
                subLabel = "FRONT",
                isFront = true,
                isMacro = false,
                useDirectIdFilter = true,
                opticalFocalLengthMm = metadata.opticalFocalLengthMm,
                equivalentFocalLengthMm = metadata.equivalentFocalLengthMm
            )
        )
    }

    // Keep an explicit 2x digital crop option on the primary rear camera.
    // Its displayed focal length is calculated from the primary lens metadata.
    if (primaryBack != null) {
        val twoXEquivalent = primaryBack.equivalentFocalLengthMm * 2f
        detected.add(
            DetectedLens(
                cameraId = primaryBack.cameraId,
                mmLabel = focalLabel(twoXEquivalent),
                subLabel = "2X DIGITAL",
                isFront = false,
                isMacro = false,
                zoomRatio = 2f,
                useDirectIdFilter = true,
                opticalFocalLengthMm = primaryBack.opticalFocalLengthMm,
                equivalentFocalLengthMm = twoXEquivalent
            )
        )
    }

    return detected.distinctBy { Triple(it.cameraId, it.physicalCameraId, it.subLabel) }
        .sortedWith(compareBy<DetectedLens>({ it.isFront }, { it.equivalentFocalLengthMm }, { it.subLabel }))
        .ifEmpty {
            listOf(DetectedLens("", "AUTO", "BACK", false, false, useDirectIdFilter = false))
        }
}

@OptIn(ExperimentalCamera2Interop::class, UnstableApi::class)
@SuppressLint("MissingPermission")
@Composable
fun VwfndrVueCameraApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val allLensOptions = remember {
        runCatching { probeAllPhysicalLenses(context) }.getOrElse {
            listOf(DetectedLens("", "AUTO", "BACK", false, false, useDirectIdFilter = false))
        }
    }
    val allCameraHardware = remember { runCatching { probeCameraHardware(context) }.getOrElse { emptyList() } }
    val legacyCameraInventory = remember { probeLegacyCameraInventory() }
    var cameraXInventory by remember { mutableStateOf<List<String>>(emptyList()) }
    var cameraXPhysicalInventory by remember { mutableStateOf<List<CameraXPhysicalDiagnostic>>(emptyList()) }
    var camera2DiscoveryReport by remember { mutableStateOf(Camera2DiscoveryReport(emptyList(), emptyList(), emptyList(), emptyList())) }
    val lensPreferences = remember {
        context.getSharedPreferences("izzy_camera_preferences", Context.MODE_PRIVATE)
    }
    var accentColorIndex by remember { mutableIntStateOf(lensPreferences.getInt("ui_accent_color", 0).coerceIn(0, AccentPalette.lastIndex)) }
    NeonLime = AccentPalette[accentColorIndex]
    LaunchedEffect(accentColorIndex) {
        NeonLime = AccentPalette[accentColorIndex]
        lensPreferences.edit().putInt("ui_accent_color", accentColorIndex).apply()
    }
    var disabledLensKeys by remember {
        mutableStateOf(lensPreferences.getStringSet("disabled_lenses", emptySet())?.toSet() ?: emptySet())
    }
    var cameraSensorNames by remember {
        mutableStateOf(runCatching {
            val json = JSONObject(lensPreferences.getString("camera_sensor_names", "{}") ?: "{}")
            buildMap { json.keys().forEach { key -> put(key, json.optString(key)) } }
        }.getOrDefault(emptyMap()))
    }
    var camera2DiscoveryEnabled by remember {
        mutableStateOf(lensPreferences.getBoolean("camera2_lens_discovery_enabled", false))
    }
    var enabledCamera2Ids by remember {
        mutableStateOf(lensPreferences.getStringSet("enabled_camera2_lens_ids", emptySet())?.toSet() ?: emptySet())
    }
    var enabledAdvancedCamera2Ids by remember {
        mutableStateOf(lensPreferences.getStringSet("enabled_advanced_camera2_lens_ids", emptySet())?.toSet() ?: emptySet())
    }
    var disabledCamera2Ids by remember {
        mutableStateOf(lensPreferences.getStringSet("disabled_camera2_ids", emptySet())?.toSet() ?: emptySet())
    }
    var camera2PreferredLensKeys by remember {
        mutableStateOf(lensPreferences.getStringSet("camera2_preferred_lens_keys", emptySet())?.toSet() ?: emptySet())
    }
    var cameraXConfirmedLensIds by remember {
        mutableStateOf(lensPreferences.getStringSet("camera_x_confirmed_lens_ids", emptySet())?.toSet() ?: emptySet())
    }
    var selectedCamera2LensId by remember { mutableStateOf<String?>(null) }
    var useCamera2DiscoveredLens by remember { mutableStateOf(false) }
    var cameraXDiscoveryFailure by remember { mutableStateOf(false) }
    var cameraRestartToken by remember { mutableIntStateOf(0) }

    val camera2LensControlEntries = camera2DiscoveryReport.entries.filter {
        camera2DiscoveryEnabled && it.metadataAvailable && it.parentLogicalId == null &&
            it.facing == CameraCharacteristics.LENS_FACING_BACK && it.cameraId !in disabledCamera2Ids &&
            !isAdvancedCamera2Lens(it) && allLensOptions.none { lens -> lens.cameraId == it.cameraId }
    }.distinctBy { it.cameraId }.sortedBy { it.cameraId.toIntOrNull() ?: Int.MAX_VALUE }
    val advancedCamera2LensEntries = camera2DiscoveryReport.entries.filter { entry ->
        camera2DiscoveryEnabled && entry.metadataAvailable && entry.parentLogicalId == null &&
            entry.facing == CameraCharacteristics.LENS_FACING_BACK &&
            (isAdvancedCamera2Lens(entry) || allLensOptions.any { it.cameraId == entry.cameraId && it.isMacro })
    }.distinctBy { it.cameraId }.sortedBy { it.cameraId.toIntOrNull() ?: Int.MAX_VALUE }
    val cameraXLensOptions = allLensOptions.filter {
        !it.isMacro && lensPreferenceKey(it) !in disabledLensKeys
    }
    val camera2EnabledLensOptions = camera2LensControlEntries.filter { it.cameraId in enabledCamera2Ids }.map { entry ->
        DetectedLens(
            cameraId = entry.cameraId,
            mmLabel = camera2LensDisplayLabel(entry),
            subLabel = "CAMERA2 • ID ${entry.cameraId}",
            isFront = false,
            isMacro = false,
            useDirectIdFilter = true,
            opticalFocalLengthMm = entry.focalLengthsMm.firstOrNull() ?: 0f
        )
    }
    val advancedCamera2EnabledLensOptions = advancedCamera2LensEntries.filter { it.cameraId in enabledAdvancedCamera2Ids }.map { entry ->
        val depth = entry.capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT)
        val detectedMacro = allLensOptions.any { it.cameraId == entry.cameraId && it.isMacro }
        DetectedLens(
            cameraId = entry.cameraId,
            mmLabel = if (depth) "DEPTH" else if (detectedMacro) "MACRO" else camera2LensDisplayLabel(entry),
            subLabel = "CAMERA2 ADVANCED • ID ${entry.cameraId}",
            isFront = false,
            isMacro = detectedMacro,
            useDirectIdFilter = true,
            opticalFocalLengthMm = entry.focalLengthsMm.firstOrNull() ?: 0f
        )
    }
    val lensOptions = (cameraXLensOptions + camera2EnabledLensOptions + advancedCamera2EnabledLensOptions)
        .distinctBy { lensPreferenceKey(it) }
        .ifEmpty { listOf(DetectedLens("", "AUTO", "BACK", false, false, useDirectIdFilter = false)) }
    val normalLensOptions = lensOptions
    var lensIdx by remember { mutableIntStateOf(0) }
    var pendingCamera2LensSelection by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingCamera2LensSelection, lensOptions) {
        val cameraId = pendingCamera2LensSelection ?: return@LaunchedEffect
        val index = lensOptions.indexOfFirst { it.cameraId == cameraId && it.subLabel.startsWith("CAMERA2") }
        if (index >= 0) {
            lensIdx = index
            pendingCamera2LensSelection = null
        }
    }

    val filmPreferences = remember { context.getSharedPreferences("izzy_camera_preferences", Context.MODE_PRIVATE) }
    var activeFilter by remember {
        mutableStateOf(runCatching {
            FilmFilter.valueOf(filmPreferences.getString("active_film_filter", FilmFilter.NATURAL.name) ?: FilmFilter.NATURAL.name)
        }.getOrDefault(FilmFilter.NATURAL))
    }
    LaunchedEffect(activeFilter) { filmPreferences.edit().putString("active_film_filter", activeFilter.name).apply() }
    val activeFilmAdjustments = remember(activeFilter) {
        runCatching {
            val saved = JSONObject(filmPreferences.getString("film_look_adjustments", "{}") ?: "{}")
            FilmLookAdjustments.fromJson(saved.optJSONObject(activeFilter.name))
        }.getOrDefault(FilmLookAdjustments())
    }
    var saveOriginalToo by remember {
        mutableStateOf(filmPreferences.getBoolean("save_original_too", false))
    }
    LaunchedEffect(saveOriginalToo) {
        filmPreferences.edit().putBoolean("save_original_too", saveOriginalToo).apply()
    }
    var activeDialTarget by remember { mutableStateOf(DialTarget.EV) }
    var speedNorm by remember { mutableStateOf<Float?>(null) }
    var evNorm by remember { mutableFloatStateOf(0.5f) }
    var isoNorm by remember { mutableStateOf<Float?>(null) }
    var focusNorm by remember { mutableStateOf<Float?>(null) }

    var isSettingsExpanded by remember { mutableStateOf(false) }
    var showVueEditor by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    var showSettingsPage by remember { mutableStateOf(false) }
    LaunchedEffect(showSettingsPage) {
        if (!showSettingsPage) {
            saveOriginalToo = filmPreferences.getBoolean("save_original_too", false)
            val savedFilter = runCatching {
                FilmFilter.valueOf(filmPreferences.getString("active_film_filter", FilmFilter.NATURAL.name) ?: FilmFilter.NATURAL.name)
            }.getOrDefault(FilmFilter.NATURAL)
            activeFilter = savedFilter
        }
    }
    LaunchedEffect(showSettingsPage, camera2DiscoveryEnabled) {
        if (showSettingsPage) {
            cameraXInventory = runCatching {
                val provider = ProcessCameraProvider.getInstance(context).get()
                provider.availableCameraInfos.map { info ->
                    runCatching { Camera2CameraInfo.from(info).cameraId }.getOrElse { info.toString() }
                }.distinct().sorted().also {
                    cameraXPhysicalInventory = probeCameraXPhysicalInventory(provider)
                }
            }.getOrElse { emptyList() }
            if (camera2DiscoveryEnabled) {
                camera2DiscoveryReport = runCatching { withContext(Dispatchers.IO) { Camera2LensDiscoverer.discover(context) } }
                    .getOrElse { Camera2DiscoveryReport(emptyList(), emptyList(), emptyList(), emptyList()) }
            }
        }
    }
    var isPhotoMode by remember { mutableStateOf(false) }
    var recordingMode by remember { mutableStateOf(lensPreferences.getString("recording_mode", "VLOG") ?: "VLOG") }
    LaunchedEffect(recordingMode) { lensPreferences.edit().putString("recording_mode", recordingMode).apply() }
    var stabilizationMode by remember { mutableStateOf("OFF") }
    var timelapseMode by remember { mutableStateOf(lensPreferences.getString("timelapse_mode", "OFF") ?: "OFF") }
    var customTimelapseIntervalSec by remember { mutableFloatStateOf(lensPreferences.getFloat("timelapse_custom_interval_sec", 5f).coerceIn(0.1f, 3600f)) }
    LaunchedEffect(timelapseMode) { lensPreferences.edit().putString("timelapse_mode", timelapseMode).apply() }
    LaunchedEffect(customTimelapseIntervalSec) { lensPreferences.edit().putFloat("timelapse_custom_interval_sec", customTimelapseIntervalSec).apply() }
    val timelapseIntervalSec = when (timelapseMode) { "1S" -> 1f; "2S" -> 2f; "CUSTOM" -> customTimelapseIntervalSec; else -> 0f }
    var orientationLock by remember { mutableStateOf(lensPreferences.getString("orientation_lock", "AUTO") ?: "AUTO") }
    LaunchedEffect(orientationLock) { lensPreferences.edit().putString("orientation_lock", orientationLock).apply() }
    var physicalOrientationDegrees by remember { mutableIntStateOf(0) }
    var cameraTargetRotation by remember { mutableIntStateOf(Surface.ROTATION_0) }
    val landscapePreviewRotation = when {
        physicalOrientationDegrees in 45..134 -> 90f
        physicalOrientationDegrees in 225..314 -> -90f
        else -> 90f
    }
    val isLandscapeShooting = when (orientationLock) {
        "LANDSCAPE" -> true
        "PORTRAIT" -> false
        else -> physicalOrientationDegrees in 45..134 || physicalOrientationDegrees in 225..314
    }
    DisposableEffect(context) {
        val activity = context as? ComponentActivity
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                physicalOrientationDegrees = orientation
                cameraTargetRotation = when {
                    orientation in 45..134 -> Surface.ROTATION_270
                    orientation in 225..314 -> Surface.ROTATION_90
                    orientation in 135..224 -> Surface.ROTATION_180
                    else -> Surface.ROTATION_0
                }
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable() }
    }

    val fpsOptions = listOf(5, 8, 12, 18, 24, 30, 48, 60, 120)
    val clipDurations = listOf(1, 2, 3, 5, 8, 10, 15, 30, 0)
    var is1080p by remember { mutableStateOf(lensPreferences.getBoolean("default_1080p", true)) }
    var fpsIdx by remember { mutableIntStateOf(fpsOptions.indexOf(lensPreferences.getInt("default_fps", 24)).takeIf { it >= 0 } ?: 4) }
    var clipDurIdx by remember { mutableIntStateOf(clipDurations.indexOf(lensPreferences.getInt("default_clip_seconds", 3)).takeIf { it >= 0 } ?: 2) }
    LaunchedEffect(is1080p) { lensPreferences.edit().putBoolean("default_1080p", is1080p).apply() }
    LaunchedEffect(fpsIdx) { lensPreferences.edit().putInt("default_fps", fpsOptions[fpsIdx.coerceIn(fpsOptions.indices)]).apply() }
    LaunchedEffect(clipDurIdx) { lensPreferences.edit().putInt("default_clip_seconds", clipDurations[clipDurIdx.coerceIn(clipDurations.indices)]).apply() }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var previewUseCase by remember { mutableStateOf<Preview?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    LaunchedEffect(cameraTargetRotation, orientationLock) {
        val rotation = when (orientationLock) {
            "LANDSCAPE" -> Surface.ROTATION_90
            "PORTRAIT" -> Surface.ROTATION_0
            else -> cameraTargetRotation
        }
        // The activity remains portrait-locked. Rotate the PreviewView itself
        // to match the rotated controls; keep its CameraX target in display
        // coordinates to avoid applying the landscape rotation twice.
        previewUseCase?.targetRotation = Surface.ROTATION_0
        imageCapture?.targetRotation = rotation
        videoCapture?.targetRotation = rotation
    }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingGradeStartedAtMs by remember { mutableLongStateOf(0L) }
    val recordingGradeTimeline = remember { mutableListOf<VideoGradeSegment>() }
    fun beginRecordingGradeTimeline() {
        recordingGradeStartedAtMs = SystemClock.elapsedRealtime()
        recordingGradeTimeline.clear()
        recordingGradeTimeline.add(VideoGradeSegment(0L, Long.MAX_VALUE, activeFilter, activeFilmAdjustments))
    }
    fun updateRecordingGradeTimeline(filter: FilmFilter, settings: FilmLookAdjustments) {
        if (!isRecording || recordingGradeStartedAtMs == 0L) return
        val elapsed = (SystemClock.elapsedRealtime() - recordingGradeStartedAtMs).coerceAtLeast(0L)
        val last = recordingGradeTimeline.lastOrNull() ?: return
        if (last.filter == filter && last.settings == settings) return
        recordingGradeTimeline[recordingGradeTimeline.lastIndex] = last.copy(endMs = elapsed.coerceAtLeast(last.startMs + 1L))
        recordingGradeTimeline.add(VideoGradeSegment(elapsed, Long.MAX_VALUE, filter, settings))
    }
    fun finishRecordingGradeTimeline(): List<VideoGradeSegment> {
        if (recordingGradeStartedAtMs == 0L) return emptyList()
        val elapsed = (SystemClock.elapsedRealtime() - recordingGradeStartedAtMs).coerceAtLeast(1L)
        val result = recordingGradeTimeline.toList().mapIndexed { index, segment ->
            if (index == recordingGradeTimeline.lastIndex) segment.copy(endMs = elapsed.coerceAtLeast(segment.startMs + 1L))
            else segment.copy(endMs = segment.endMs.coerceAtMost(elapsed).coerceAtLeast(segment.startMs + 1L))
        }.filter { it.endMs > it.startMs }
        recordingGradeStartedAtMs = 0L
        recordingGradeTimeline.clear()
        return result
    }
    var isTimelapseRecording by remember { mutableStateOf(false) }
    var timelapseElapsedMs by remember { mutableLongStateOf(0L) }
    var timelapseFrameCount by remember { mutableIntStateOf(0) }
    val timelapseFrames = remember { mutableStateListOf<File>() }
    var resumeAfterLensSwitch by remember { mutableStateOf(false) }
    var clipProgress by remember { mutableFloatStateOf(0f) }

    val recordedClips = remember { mutableStateListOf<RecordedClip>() }
    var isExporting by remember { mutableStateOf(false) }
    var isCapturingPhoto by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }

    val currentLens = lensOptions[lensIdx.coerceIn(0, lensOptions.lastIndex)]
    LaunchedEffect(currentLens) {
        val directCamera2 = currentLens.useDirectIdFilter && currentLens.physicalCameraId == null &&
            currentLens.zoomRatio <= 1.01f && currentLens.cameraId.isNotBlank()
        selectedCamera2LensId = currentLens.cameraId.takeIf { directCamera2 }
        val isAddedCamera2Lens = currentLens.subLabel.startsWith("CAMERA2")
        val stableCamera2Key = camera2FallbackStablePreferenceKey(currentLens)
        val legacyCamera2Key = camera2FallbackPreferenceKey(currentLens)
        useCamera2DiscoveredLens = isAddedCamera2Lens ||
            (directCamera2 && (stableCamera2Key in camera2PreferredLensKeys || legacyCamera2Key in camera2PreferredLensKeys))
        cameraXDiscoveryFailure = false
    }
    val usingCamera2DiscoveredLens = selectedCamera2LensId != null && useCamera2DiscoveredLens
    val stabilizationCharacteristics = remember(currentLens, usingCamera2DiscoveredLens) {
        if (usingCamera2DiscoveredLens) activeLensCharacteristics(context, null, currentLens)
        else activeLensCharacteristics(context, null, currentLens)
    }
    val supportsEis = remember(currentLens) { supportsVideoStabilization(context, currentLens) }
    val supportedStabilizationModes = remember(stabilizationCharacteristics, supportsEis) { buildList {
        if (stabilizationCharacteristics?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.contains(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON) == true) add("OIS")
        if (supportsEis) add("EIS")
    } }
    val availableStabilizationModes = listOf("OFF") + supportedStabilizationModes
    LaunchedEffect(currentLens, supportedStabilizationModes) { if (stabilizationMode !in availableStabilizationModes) stabilizationMode = "OFF" }
    val currentFps = fpsOptions[fpsIdx]
    val currentClipSec = clipDurations[clipDurIdx]
    val coroutineScope = rememberCoroutineScope()
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val camera2TextureView = remember { TextureView(context) }
    val camera2Controller = remember(usingCamera2DiscoveredLens) {
        if (!usingCamera2DiscoveredLens) null else Camera2LensCaptureController(
            context,
            { message ->
                if (message.contains("failed", true) || message.contains("unavailable", true) || message.contains("error", true)) {
                    ContextCompat.getMainExecutor(context).execute {
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            { success, message ->
                ContextCompat.getMainExecutor(context).execute {
                    isCapturingPhoto = false
                    Toast.makeText(context, message, if (success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                }
            },
            { recording ->
                ContextCompat.getMainExecutor(context).execute {
                    isRecording = recording
                    if (!recording) clipProgress = 0f
                }
            },
            { success, message ->
                ContextCompat.getMainExecutor(context).execute {
                    Toast.makeText(context, message, if (success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                }
            }
        )
    }
    LaunchedEffect(stabilizationMode, selectedCamera2LensId, useCamera2DiscoveredLens) {
        if (usingCamera2DiscoveredLens) camera2Controller?.setStabilizationMode(stabilizationMode)
    }
    LaunchedEffect(activeFilter, activeFilmAdjustments, saveOriginalToo, isRecording) {
        if (isRecording && usingCamera2DiscoveredLens) {
            camera2Controller?.setVideoGrade(activeFilter, activeFilmAdjustments, saveOriginalToo)
        }
    }
    LaunchedEffect(selectedCamera2LensId, useCamera2DiscoveredLens, speedNorm, isoNorm, evNorm, focusNorm, currentFps, isPhotoMode) {
        if (usingCamera2DiscoveredLens) {
            camera2Controller?.setManualControls(
                shutterNorm = speedNorm,
                isoNorm = isoNorm,
                evNorm = evNorm,
                focusNorm = focusNorm,
                fps = currentFps,
                photoMode = isPhotoMode
            )
        }
    }
    DisposableEffect(camera2Controller) {
        onDispose { camera2Controller?.release() }
    }
    LaunchedEffect(selectedCamera2LensId, useCamera2DiscoveredLens) {
        val id = selectedCamera2LensId
        if (id == null || !useCamera2DiscoveredLens) {
            camera2Controller?.close()
        } else if (camera2TextureView.isAvailable) {
            camera2Controller?.open(id, camera2TextureView)
        }
    }

    LaunchedEffect(previewView, camera2TextureView, activeFilter, activeFilmAdjustments, isRecording) {
        applyFilmLookToPreview(previewView, activeFilter, activeFilmAdjustments)
        applyFilmLookToPreview(camera2TextureView, activeFilter, activeFilmAdjustments)
        if (isRecording && !usingCamera2DiscoveredLens && !isTimelapseRecording) {
            updateRecordingGradeTimeline(activeFilter, activeFilmAdjustments)
        }
    }
    DisposableEffect(previewView, camera2TextureView) {
        onDispose {
            clearFilmLookFromPreview(previewView)
            clearFilmLookFromPreview(camera2TextureView)
        }
    }

    fun startClipRecording(vc: VideoCapture<Recorder>?) {
        if (usingCamera2DiscoveredLens) {
            val deviceOrientation = when (orientationLock) {
                "LANDSCAPE" -> 90
                "PORTRAIT" -> 0
                else -> physicalOrientationDegrees
            }
            clipProgress = 0f
            camera2Controller?.setVideoGrade(activeFilter, activeFilmAdjustments, saveOriginalToo)
            camera2Controller?.startVideo(currentFps, is1080p, deviceOrientation, recordingMode == "VLOG")
            return
        }
        val capture = vc ?: return
        val fileName = "IZZY_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())}.mp4"
        val legacyDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Izzy Cam").apply { if (!exists()) mkdirs() }
        val pendingRecording = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/Izzy Cam")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val mediaStoreOptions = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(values).build()
            capture.output.prepareRecording(context, mediaStoreOptions)
        } else {
            val fileOptions = FileOutputOptions.Builder(File(legacyDir, fileName)).build()
            capture.output.prepareRecording(context, fileOptions)
        }

        beginRecordingGradeTimeline()
        isRecording = true
        clipProgress = 0f
        activeRecording = pendingRecording
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    val completedGradeTimeline = finishRecordingGradeTimeline()
                    isRecording = false
                    clipProgress = 0f
                    if (!event.hasError()) {
                        val savedUri = event.outputResults.outputUri
                        if (savedUri != Uri.EMPTY) {
                            processRecordedVideoUri(context, savedUri, completedGradeTimeline, saveOriginalToo) { graded, message ->
                                if (!graded) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                if (savedUri.scheme == "file") {
                                    savedUri.path?.takeIf { it.isNotBlank() }?.let { path ->
                                        MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("video/mp4"), null)
                                    }
                                }
                                if (resumeAfterLensSwitch) {
                                    resumeAfterLensSwitch = false
                                    startClipRecording(videoCapture)
                                }
                            }
                        } else if (resumeAfterLensSwitch) {
                            resumeAfterLensSwitch = false
                            startClipRecording(videoCapture)
                        }
                    } else {
                        Toast.makeText(context, "Video recording failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
    }

    fun captureStillPhoto() {
        if (isCapturingPhoto || isRecording) return
        if (usingCamera2DiscoveredLens) {
            isCapturingPhoto = true
            camera2Controller?.setPhotoGrade(activeFilter, activeFilmAdjustments, saveOriginalToo)
            camera2Controller?.capture()
            return
        }
        val capture = imageCapture ?: return
        isCapturingPhoto = true
        val name = "IZZY_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Izzy Cam")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val legacyDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    "Izzy Cam"
                ).apply { if (!exists()) mkdirs() }
                put(MediaStore.Images.Media.DATA, File(legacyDir, name).absolutePath)
            }
        }
        val temporaryPhoto = File(context.cacheDir, "still_" + System.currentTimeMillis() + ".jpg")
        val output = ImageCapture.OutputFileOptions.Builder(temporaryPhoto).build()
        capture.takePicture(output, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                var saved = false
                try {
                    val originalBytes = temporaryPhoto.readBytes()
                    if (originalBytes.size < 4 || originalBytes[0] != 0xFF.toByte() || originalBytes[1] != 0xD8.toByte()) {
                        throw IllegalStateException("Camera returned an invalid JPEG")
                    }
                    val gradedBytes = gradeJpegBytes(originalBytes, activeFilter, activeFilmAdjustments)
                    fun publishPhoto(displayName: String, bytes: ByteArray) {
                        val photoValues = ContentValues(values).apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Izzy Cam")
                                    .apply { if (!exists()) mkdirs() }
                                put(MediaStore.Images.Media.DATA, File(dir, displayName).absolutePath)
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, photoValues)
                                ?: throw IllegalStateException("Could not create photo entry")
                            try {
                                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                                    ?: throw IllegalStateException("Could not write photo")
                                context.contentResolver.update(uri, ContentValues().apply {
                                    put(MediaStore.Images.Media.IS_PENDING, 0)
                                }, null, null)
                            } catch (error: Exception) {
                                context.contentResolver.delete(uri, null, null)
                                throw error
                            }
                        } else {
                            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Izzy Cam")
                                .apply { if (!exists()) mkdirs() }
                            val destination = File(dir, displayName)
                            destination.writeBytes(bytes)
                            MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf("image/jpeg"), null)
                        }
                    }
                    publishPhoto(name, gradedBytes)
                    if (saveOriginalToo) publishPhoto(name.removeSuffix(".jpg") + "_ORIGINAL.jpg", originalBytes)
                    saved = true
                } catch (error: Exception) {
                    Toast.makeText(context, "Photo save failed: " + error.message, Toast.LENGTH_LONG).show()
                } finally {
                    temporaryPhoto.delete()
                    isCapturingPhoto = false
                }
                if (saved) Toast.makeText(context, if (saveOriginalToo) "Graded photo and original saved" else "Graded photo saved to DCIM/Izzy Cam", Toast.LENGTH_SHORT).show()
            }
            override fun onError(exception: ImageCaptureException) {
                temporaryPhoto.delete()
                isCapturingPhoto = false
                Toast.makeText(context, "Photo failed: ${exception.message}", Toast.LENGTH_LONG).show()
            }
        })
    }

    fun stopClipRecording() {
        if (usingCamera2DiscoveredLens) {
            camera2Controller?.stopVideo()
        } else {
            activeRecording?.stop()
            activeRecording = null
        }
    }

    suspend fun captureTimelapseFrame(file: File): Boolean {
        val result = CompletableDeferred<Boolean>()
        if (usingCamera2DiscoveredLens) {
            camera2Controller?.captureTimelapseFrame(file) { result.complete(it) }
            return result.await()
        }
        val capture = imageCapture ?: return false
        capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) { result.complete(file.exists() && file.length() > 0L) }
            override fun onError(exception: ImageCaptureException) { result.complete(false) }
        })
        return result.await()
    }

    fun startTimelapse() {
        if (isRecording || isExporting || timelapseIntervalSec <= 0f) return
        timelapseFrames.clear()
        timelapseFrameCount = 0
        timelapseElapsedMs = 0L
        isRecording = true
        isTimelapseRecording = true
        coroutineScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val intervalMs = (timelapseIntervalSec * 1000f).toLong().coerceAtLeast(100L)
            var index = 0
            val directory = File(context.cacheDir, "izzy_timelapse_frames").apply { if (exists()) listFiles()?.forEach { it.delete() } else mkdirs() }
            while (isTimelapseRecording) {
                val frame = File(directory, "frame_" + index.toString().padStart(6, '0') + ".jpg")
                val captured = runCatching { captureTimelapseFrame(frame) }.getOrDefault(false)
                if (!captured) { frame.delete(); isTimelapseRecording = false; Toast.makeText(context, "Timelapse frame capture failed", Toast.LENGTH_LONG).show(); break }
                timelapseFrames.add(frame)
                index++
                timelapseFrameCount = index
                val scheduled = startedAt + index * intervalMs
                val nextAt = if (SystemClock.elapsedRealtime() > scheduled) SystemClock.elapsedRealtime() + intervalMs else scheduled
                while (isTimelapseRecording && SystemClock.elapsedRealtime() < nextAt) {
                    timelapseElapsedMs = SystemClock.elapsedRealtime() - startedAt
                    delay(minOf(200L, (nextAt - SystemClock.elapsedRealtime()).coerceAtLeast(1L)))
                }
            }
            timelapseElapsedMs = SystemClock.elapsedRealtime() - startedAt
            isRecording = false
            isTimelapseRecording = false
            if (timelapseFrames.isNotEmpty()) {
                isExporting = true
                val output = File(context.cacheDir, "izzy_timelapse_" + System.currentTimeMillis() + ".mp4")
                val done = CompletableDeferred<Pair<Boolean, String?>>()
                renderTimelapseFrames(context, timelapseFrames.toList(), output) { ok, error -> done.complete(ok to error) }
                val (rendered, error) = done.await()
                val saved = rendered && withContext(Dispatchers.IO) { saveTimelapseVideoToGallery(context, output) }
                output.delete()
                timelapseFrames.toList().forEach { it.delete() }
                timelapseFrames.clear()
                directory.delete()
                isExporting = false
                Toast.makeText(context, if (saved) "Timelapse saved • " + index + " frames • 24 FPS" else error ?: "Timelapse save failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(isRecording, currentClipSec, recordingMode, isTimelapseRecording, timelapseMode) {
        if (isRecording && !isTimelapseRecording && recordingMode == "VLOG" && timelapseMode == "OFF" && currentClipSec > 0) {
            val totalMs = currentClipSec * 1000L
            val stepMs = 40L
            var elapsed = 0L
            while (isRecording && elapsed < totalMs) {
                delay(stepMs)
                elapsed += stepMs
                clipProgress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
            }
            if (isRecording) stopClipRecording()
        }
    }

    LaunchedEffect(lensIdx, is1080p, fpsIdx, isPhotoMode, stabilizationMode, useCamera2DiscoveredLens, cameraRestartToken) {
        try {
            val provider = ProcessCameraProvider.getInstance(context).get()
            provider.unbindAll()
            if (usingCamera2DiscoveredLens) {
                camera = null
                previewUseCase = null
                videoCapture = null
                imageCapture = null
                return@LaunchedEffect
            }

        val previewRatio = AspectRatio.RATIO_16_9
        val previewBuilder = Preview.Builder()
            .setTargetAspectRatio(previewRatio)
        Camera2Interop.Extender(previewBuilder).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && currentLens.physicalCameraId != null) setPhysicalCameraId(currentLens.physicalCameraId)
            setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, if (stabilizationMode == "OIS") CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON else CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF)
        }
        val preview = previewBuilder.build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
            previewUseCase = it
            it.targetRotation = Surface.ROTATION_0
        }

        val preferredQuality = if (is1080p && !currentLens.isMacro) Quality.FHD else Quality.HD
        val qualitySelector = QualitySelector.fromOrderedList(
            listOf(preferredQuality, Quality.HD, Quality.SD)
        )
        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .build()
        // Give CameraX the requested capture rate as a use-case target.
        // Camera2Interop below still selects the nearest range actually exposed
        // by this lens; low-FPS modes are finalized by frame dropping on export.
        val videoBuilder = VideoCapture.Builder(recorder)
            .setTargetFrameRate(Range(currentFps, currentFps))
            .setVideoStabilizationEnabled(stabilizationMode == "EIS")
        Camera2Interop.Extender(videoBuilder).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && currentLens.physicalCameraId != null) setPhysicalCameraId(currentLens.physicalCameraId)
            setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, if (stabilizationMode == "OIS") CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON else CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF)
        }
        val vc = videoBuilder.build().also { it.targetRotation = cameraTargetRotation }
        videoCapture = vc
        val stillBuilder = ImageCapture.Builder()
            // Keep still capture aligned with the 9:16 portrait viewfinder.
            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        Camera2Interop.Extender(stillBuilder).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && currentLens.physicalCameraId != null) setPhysicalCameraId(currentLens.physicalCameraId)
            setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, if (stabilizationMode == "OIS") CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON else CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF)
        }
        val stillCapture = stillBuilder.build().also { it.targetRotation = cameraTargetRotation }
        imageCapture = stillCapture

        val selector = if (currentLens.useDirectIdFilter && currentLens.cameraId.isNotBlank()) {
            CameraSelector.Builder()
                .addCameraFilter(CameraFilter { cameraInfos: List<CameraInfo> ->
                    cameraInfos.filter { info ->
                        Camera2CameraInfo.from(info).cameraId == currentLens.cameraId
                    }
                })
                .build()
        } else if (currentLens.isFront) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, vc, stillCapture)
        camera = cam
        val minZoom = cam.cameraInfo.zoomState.value?.minZoomRatio ?: 1f
        val maxZoom = cam.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
        val requestedZoom = if (currentLens.physicalCameraId != null) 1f else currentLens.zoomRatio
        cam.cameraControl.setZoomRatio(requestedZoom.coerceIn(minZoom, maxZoom))
        if (resumeAfterLensSwitch) startClipRecording(vc)
        } catch (e: Exception) {
            camera = null
            videoCapture = null
            imageCapture = null
            if (currentLens.useDirectIdFilter && currentLens.physicalCameraId == null &&
                currentLens.zoomRatio <= 1.01f && currentLens.cameraId.isNotBlank()) {
                selectedCamera2LensId = currentLens.cameraId
                cameraXDiscoveryFailure = true
                useCamera2DiscoveredLens = false
            }
            if (resumeAfterLensSwitch) resumeAfterLensSwitch = false
            Toast.makeText(
                context,
                "Camera startup failed: ${e.cause?.message ?: e.message ?: "unsupported camera"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(camera, flashEnabled, isPhotoMode, usingCamera2DiscoveredLens) {
        if (usingCamera2DiscoveredLens) return@LaunchedEffect
        val cam = camera ?: return@LaunchedEffect
        if (!cam.cameraInfo.hasFlashUnit()) {
            if (flashEnabled) flashEnabled = false
            return@LaunchedEffect
        }
        if (isPhotoMode) {
            cam.cameraControl.enableTorch(false)
            imageCapture?.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        } else {
            imageCapture?.flashMode = ImageCapture.FLASH_MODE_OFF
            cam.cameraControl.enableTorch(flashEnabled)
        }
    }

    LaunchedEffect(camera, speedNorm, isoNorm, evNorm, focusNorm, fpsIdx, isPhotoMode, isRecording, stabilizationMode, usingCamera2DiscoveredLens) {
        if (usingCamera2DiscoveredLens) return@LaunchedEffect
        val cam = camera ?: return@LaunchedEffect
        val info = Camera2CameraInfo.from(cam.cameraInfo)
        val control = Camera2CameraControl.from(cam.cameraControl)
        val lensCharacteristics = activeLensCharacteristics(context, cam, currentLens)

        val isoRange = lensCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            ?: info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            ?: Range(100, 3200)
        val expRange = lensCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            ?: info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            ?: Range(1_000_000L, 100_000_000L)
        val maxFrameDuration = lensCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_MAX_FRAME_DURATION)
            ?: info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_MAX_FRAME_DURATION)
            ?: 30_000_000_000L
        val capabilities = lensCharacteristics?.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            ?: info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        val manualSensor = capabilities?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) ?: false
        val minFocus = lensCharacteristics?.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
            ?: info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
            ?: 0f
        val availableFpsRanges = lensCharacteristics?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?: info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)

        val builder = CaptureRequestOptions.Builder()
        builder.setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, if (stabilizationMode == "OIS") CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON else CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF)

        // Request the selected FPS instead of clamping every choice to 24 FPS.
        // Camera2 only accepts ranges advertised by this specific camera. For
        // rates outside those ranges, use the closest native range; sub-24 FPS
        // is additionally applied during final export via FrameDropEffect.
        val desiredFps = currentFps
        val bestRange = availableFpsRanges?.minByOrNull { range ->
            val distance = when {
                desiredFps in range.lower..range.upper -> 0
                desiredFps < range.lower -> range.lower - desiredFps
                else -> desiredFps - range.upper
            }
            distance * 1000 + (range.upper - range.lower)
        } ?: Range(24, 30)
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, bestRange)

        val hasManualExposure = (speedNorm != null || isoNorm != null) && manualSensor
        if (hasManualExposure) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            val isoVal = isoNorm?.let {
                (isoRange.lower + it * (isoRange.upper - isoRange.lower)).roundToInt()
            } ?: 400
            val minNs = expRange.lower.coerceAtLeast(1L)
            val frameIntervalNs = 1_000_000_000L / currentFps.coerceAtLeast(1)
            val photoMaxNs = minOf(expRange.upper, maxFrameDuration, 30_000_000_000L)
            // At 5 fps this allows up to 200 ms (1/5s), if this physical
            // sensor supports manual exposure and can sustain that frame interval.
            val videoMaxNs = minOf(
                expRange.upper,
                maxFrameDuration,
                if (manualSensor) frameIntervalNs else 66_666_666L
            )
            val maxNs = if (isPhotoMode) photoMaxNs else videoMaxNs
            val expVal = speedNorm?.let { norm ->
                val minLog = kotlin.math.ln(minNs.toDouble())
                val maxLog = kotlin.math.ln(maxNs.coerceAtLeast(minNs).toDouble())
                kotlin.math.exp(minLog + norm * (maxLog - minLog)).toLong()
            } ?: 16_666_666L
            val appliedExposureNs = expVal.coerceAtMost(maxNs)
            val requestedFrameDurationNs = (if (isPhotoMode) {
                maxOf(appliedExposureNs + 1_000_000L, frameIntervalNs)
            } else {
                maxOf(appliedExposureNs, frameIntervalNs)
            }).coerceAtMost(maxFrameDuration)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, isoVal)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, appliedExposureNs)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, requestedFrameDurationNs)
        } else {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            val aeLockAvailable = lensCharacteristics?.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)
                ?: info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)
                ?: false
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_LOCK,
                isRecording && !isPhotoMode && aeLockAvailable
            )
            val evRange = cam.cameraInfo.exposureState.exposureCompensationRange
            if (evRange.upper > evRange.lower) {
                val evIdx = (evRange.lower + evNorm * (evRange.upper - evRange.lower)).roundToInt()
                cam.cameraControl.setExposureCompensationIndex(evIdx)
            }
        }

        if (focusNorm != null && minFocus > 0f) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusNorm!! * minFocus)
        } else {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                if (isPhotoMode) CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                else CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
            )
        }

        control.setCaptureRequestOptions(builder.build())
    }

    val shutterFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { shutterFocusRequester.requestFocus() }
    val onVolumeShutter: () -> Unit = {
        if (!isExporting && !isCapturingPhoto) {
            if (isPhotoMode) {
                captureStillPhoto()
            } else if (isTimelapseRecording) {
                isTimelapseRecording = false
            } else if (isRecording) {
                resumeAfterLensSwitch = false
                stopClipRecording()
            } else if (timelapseMode != "OFF") {
                startTimelapse()
            } else {
                startClipRecording(videoCapture)
            }
        }
    }

    val activeDialValue = when (activeDialTarget) {
        DialTarget.SHUTTER -> speedNorm ?: 0.35f
        DialTarget.EV -> evNorm
        DialTarget.ISO -> isoNorm ?: 0.25f
        DialTarget.FOCUS -> focusNorm ?: 0.5f
        DialTarget.CLIP -> clipDurIdx.toFloat() / (clipDurations.size - 1).coerceAtLeast(1)
        DialTarget.LENS -> if (normalLensOptions.size <= 1) 0f else lensIdx.toFloat() / normalLensOptions.lastIndex
    }

    val speedButtonValue = speedNorm?.let { norm ->
        val activeRange = supportedShutterRange(context, camera, currentLens, isPhotoMode, currentFps)
        val minNs = activeRange?.lower?.coerceAtLeast(1L) ?: 1_000_000L
        val maxNs = activeRange?.upper ?: 66_666_666L
        val exposureNs = kotlin.math.exp(kotlin.math.ln(minNs.toDouble()) + norm * (kotlin.math.ln(maxNs.coerceAtLeast(minNs).toDouble()) - kotlin.math.ln(minNs.toDouble()))).toLong()
        formatShutterTime(exposureNs)
    } ?: "AUTO"
    val evButtonValue = formatEvFraction(evNorm)
    val isoButtonValue = isoNorm?.let { "${(100 + it * 3100).roundToInt()}" } ?: "AUTO"
    val focusButtonValue = focusNorm?.let { "${(it * 100).roundToInt()}%" } ?: "AF"
    val clipButtonValue = if (currentClipSec == 0) "FREE" else "${currentClipSec}S"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBlack)
            .navigationBarsPadding()
            .focusRequester(shutterFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.VolumeUp && event.type == KeyEventType.KeyUp) {
                    onVolumeShutter()
                    true
                } else {
                    event.key == Key.VolumeUp && event.type == KeyEventType.KeyDown
                }
            }
            .pointerInput(showGallery, isRecording) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val beganAtRightEdge = down.position.x >= size.width - 36.dp.toPx()
                    var totalX = 0f
                    var totalY = 0f
                    var navigated = false
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        totalX += change.position.x - change.previousPosition.x
                        totalY += change.position.y - change.previousPosition.y
                        val horizontal = kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.25f
                        if (!navigated && !showGallery && !isRecording && horizontal) {
                            if (beganAtRightEdge && totalX < -64.dp.toPx()) {
                                navigated = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showGallery = true
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Derive both control rows from the available screen height. The preview
            // takes the rest, so the two rows always stay exactly the same height.
            val cameraButtonRowHeight = ((maxHeight - 21.dp) * 0.115f).coerceIn(64.dp, 96.dp)
            Column(modifier = Modifier.fillMaxSize()) {
            // 1. CLEAN FULL-TOP VIEWFINDER PREVIEW
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(isRecording) {
                        var dy = 0f
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dy < -50f && !isRecording) {
                                    if (isSettingsExpanded) showSettingsPage = true else isSettingsExpanded = true
                                } else if (dy > 50f) {
                                    isSettingsExpanded = false
                                }
                                dy = 0f
                            }
                        ) { _, dragAmount -> dy += dragAmount }
                    }
            ) {
                // Keep the camera preview in its natural device orientation.
                // Capture use-case target rotations still control saved media orientation.
                if (usingCamera2DiscoveredLens) {
                    AndroidView(
                        factory = {
                            camera2TextureView.apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(surface: android.graphics.SurfaceTexture, width: Int, height: Int) {
                                        selectedCamera2LensId?.let { camera2Controller?.open(it, this@apply) }
                                    }
                                    override fun onSurfaceTextureSizeChanged(surface: android.graphics.SurfaceTexture, width: Int, height: Int) = Unit
                                    override fun onSurfaceTextureDestroyed(surface: android.graphics.SurfaceTexture): Boolean = true
                                    override fun onSurfaceTextureUpdated(surface: android.graphics.SurfaceTexture) = Unit
                                }
                                if (isAvailable) selectedCamera2LensId?.let { id -> camera2Controller?.open(id, this) }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                }
                if (activeFilter.overlay != Color.Transparent) Box(Modifier.fillMaxSize().background(activeFilter.overlay))
                if (cameraXDiscoveryFailure && selectedCamera2LensId != null && !usingCamera2DiscoveredLens) {
                    Row(
                        Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .border(1.dp, NeonLime.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            "CAMERAX FAILED",
                            color = NeonLime, fontSize = 9.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            "USE CAMERA2",
                            color = TextBright, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val lensKey = camera2FallbackStablePreferenceKey(currentLens)
                                camera2PreferredLensKeys = camera2PreferredLensKeys + lensKey
                                lensPreferences.edit().putStringSet("camera2_preferred_lens_keys", camera2PreferredLensKeys).apply()
                                useCamera2DiscoveredLens = true
                                cameraRestartToken++
                            }.padding(horizontal = 3.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // 2. DIRECT-TRACKING RULER SLIDER
            DirectRulerSlider(
                activeLabel = activeDialTarget.label,
                minLabel = when (activeDialTarget) {
                    DialTarget.SHUTTER -> supportedShutterRange(context, camera, currentLens, isPhotoMode, currentFps)?.lower?.let { formatShutterTime(it) } ?: "AUTO"
                    DialTarget.EV -> "-2.0"
                    DialTarget.ISO -> "100"
                    DialTarget.FOCUS -> "FAR"
                    DialTarget.CLIP -> "1S"
                    DialTarget.LENS -> normalLensOptions.firstOrNull()?.mmLabel ?: "AUTO"
                },
                maxLabel = when (activeDialTarget) {
                    DialTarget.SHUTTER -> supportedShutterRange(context, camera, currentLens, isPhotoMode, currentFps)?.upper?.let { formatShutterTime(it) } ?: "AUTO"
                    DialTarget.EV -> "+2.0"
                    DialTarget.ISO -> "3200"
                    DialTarget.FOCUS -> "NEAR"
                    DialTarget.CLIP -> "FREE"
                    DialTarget.LENS -> normalLensOptions.lastOrNull()?.mmLabel ?: "AUTO"
                },
                value = activeDialValue,
                detentCount = if (activeDialTarget == DialTarget.LENS) (normalLensOptions.size - 1).coerceAtLeast(1) else 24,
                onValueChange = { next ->
                    when (activeDialTarget) {
                        DialTarget.SHUTTER -> speedNorm = next
                        DialTarget.EV -> {
                            if (speedNorm != null || isoNorm != null) {
                                speedNorm = null
                                isoNorm = null
                            }
                            evNorm = next
                        }
                        DialTarget.ISO -> isoNorm = next
                        DialTarget.FOCUS -> focusNorm = next
                        DialTarget.CLIP -> {
                            clipDurIdx = (next * (clipDurations.size - 1)).roundToInt()
                                .coerceIn(0, clipDurations.lastIndex)
                        }
                        DialTarget.LENS -> if (normalLensOptions.isNotEmpty()) lensIdx = (next * normalLensOptions.lastIndex).roundToInt().coerceIn(0, normalLensOptions.lastIndex)
                    }
                },
                onDoubleTap = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    when (activeDialTarget) {
                        DialTarget.SHUTTER -> speedNorm = null
                        DialTarget.EV -> evNorm = 0.5f
                        DialTarget.ISO -> isoNorm = null
                        DialTarget.FOCUS -> focusNorm = null
                        DialTarget.CLIP -> clipDurIdx = 2
                        DialTarget.LENS -> { /* Keep selected lens. */ }
                    }
                }
            )

            // 3. CLEAN 3-ROW BUTTON GRID (NO EXTRA BOTTOM ROW)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GridLine),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                // ROW 1: SPEED | EV | ISO | FOCUS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cameraButtonRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "SPEED",
                        onDoubleClick = { speedNorm = null },
                        mainValue = speedButtonValue,
                        isSelected = activeDialTarget == DialTarget.SHUTTER,
                        isDimmed = speedNorm == null && activeDialTarget != DialTarget.SHUTTER,
                        rotateText = isLandscapeShooting,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeDialTarget = DialTarget.SHUTTER
                            if (speedNorm == null) speedNorm = 0.35f
                        }
                    )
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "EV",
                        onDoubleClick = { evNorm = 0.5f; speedNorm = null; isoNorm = null },
                        mainValue = evButtonValue,
                        isSelected = activeDialTarget == DialTarget.EV,
                        isDimmed = false,
                        rotateText = isLandscapeShooting,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeDialTarget = DialTarget.EV
                        }
                    )
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "ISO",
                        onDoubleClick = { isoNorm = null },
                        mainValue = isoButtonValue,
                        isSelected = activeDialTarget == DialTarget.ISO,
                        isDimmed = isoNorm == null && activeDialTarget != DialTarget.ISO,
                        rotateText = isLandscapeShooting,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeDialTarget = DialTarget.ISO
                            if (isoNorm == null) isoNorm = 0.25f
                        }
                    )
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "FOCUS",
                        onDoubleClick = { focusNorm = null },
                        mainValue = focusButtonValue,
                        isSelected = activeDialTarget == DialTarget.FOCUS,
                        isDimmed = focusNorm == null && activeDialTarget != DialTarget.FOCUS,
                        rotateText = isLandscapeShooting,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeDialTarget = DialTarget.FOCUS
                            if (focusNorm == null) focusNorm = 0.5f
                        }
                    )
                }

                // ROW 2: LENS | FILTER | WIDE SHUTTER BUTTON (covers 2 tiles)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cameraButtonRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "LENS",
                        mainValue = currentLens.mmLabel,
                        isSelected = activeDialTarget == DialTarget.LENS,
                        isDimmed = false,
                        rotateText = isLandscapeShooting,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeDialTarget = DialTarget.LENS
                            if (isRecording) {
                                resumeAfterLensSwitch = true
                                stopClipRecording()
                            }
                            lensIdx = (lensIdx + 1) % lensOptions.size
                        }
                    )

                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "FILTER",
                        mainValue = activeFilter.label,
                        isSelected = activeFilter != FilmFilter.NATURAL,
                        isDimmed = false,
                        rotateText = isLandscapeShooting,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = (activeFilter.ordinal + 1) % FilmFilter.entries.size
                            activeFilter = FilmFilter.entries[next]
                        }
                    )

                    Box(
                        modifier = Modifier
                            .weight(2f)
                            .fillMaxHeight()
                            .background(CellSurface)
                            .pointerInput(isPhotoMode, isRecording) {
                                var dragX = 0f
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { _, amount -> dragX += amount },
                                    onDragEnd = {
                                        if (!isRecording && kotlin.math.abs(dragX) > 48f) {
                                            isPhotoMode = dragX > 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        dragX = 0f
                                    }
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isRecording -> RecRed
                                        else -> NeonLime
                                    }
                                )
                                .clickable(enabled = !isExporting && !isCapturingPhoto) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (isPhotoMode) {
                                        captureStillPhoto()
                                    } else if (isTimelapseRecording) {
                                        isTimelapseRecording = false
                                    } else if (isRecording) {
                                        resumeAfterLensSwitch = false
                                        stopClipRecording()
                                    } else if (timelapseMode != "OFF") {
                                        startTimelapse()
                                    } else {
                                        startClipRecording(videoCapture)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isRecording && currentClipSec > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(clipProgress.coerceIn(0.05f, 1f))
                                        .align(Alignment.CenterStart)
                                        .background(Color.Black.copy(alpha = 0.25f))
                                )
                            }
                            if (isRecording) {
                                Box(modifier = Modifier.size(18.dp).background(Color.White, RoundedCornerShape(3.dp)))
                            } else if (isPhotoMode) {
                                Box(modifier = Modifier.size(25.dp).clip(CircleShape).background(Color.Black))
                            } else {
                                Canvas(modifier = Modifier.size(24.dp)) {
                                    val c = Color.Black
                                    val sw = 1.8.dp.toPx()
                                    drawLine(c, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), sw)
                                    drawLine(c, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), sw)
                                }
                            }
                        }
                    }
                }
            }

            // ROW 3: RESOLUTION | FRAME RATE | CLIP LENGTH | FLASH
            AnimatedVisibility(
                visible = isSettingsExpanded && !isRecording,
                enter = expandVertically(expandFrom = Alignment.Bottom),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cameraButtonRowHeight)
                        .background(GridLine)
                        .padding(top = 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "RESOLUTION",
                        mainValue = if (is1080p) "1080P" else "720P",
                        isSelected = false,
                        isDimmed = false,
                        rotateText = isLandscapeShooting,
                        onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); is1080p = !is1080p }
                    )
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "FRAME RATE",
                        mainValue = "${currentFps} FPS",
                        isSelected = false,
                        isDimmed = false,
                        rotateText = isLandscapeShooting,
                        onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); fpsIdx = (fpsIdx + 1) % fpsOptions.size }
                    )
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "CLIP LENGTH",
                        mainValue = clipButtonValue,
                        isSelected = activeDialTarget == DialTarget.CLIP,
                        isDimmed = false,
                        rotateText = isLandscapeShooting,
                        onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); activeDialTarget = DialTarget.CLIP }
                    )
                    val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
                    VwfndrGridCell(
                        modifier = Modifier.weight(1f),
                        topLabel = "FLASH",
                        mainValue = if (!hasFlash) "N/A" else if (flashEnabled) "ON" else "OFF",
                        isSelected = flashEnabled && hasFlash,
                        isDimmed = !hasFlash,
                        rotateText = isLandscapeShooting,
                        onClick = { if (hasFlash) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); flashEnabled = !flashEnabled } }
                    )
                }
            }

            // ROW 4: orientation tile plus three reserved tiles for future options.
            AnimatedVisibility(visible = isSettingsExpanded && !isRecording, enter = expandVertically(expandFrom = Alignment.Bottom), exit = shrinkVertically(shrinkTowards = Alignment.Bottom)) {
                Row(Modifier.fillMaxWidth().height(cameraButtonRowHeight).background(GridLine).padding(top = 1.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    VwfndrGridCell(Modifier.weight(1f), "ORIENTATION", orientationLock, true, false, rotateText = isLandscapeShooting, onClick = {
                        orientationLock = when (orientationLock) { "AUTO" -> "PORTRAIT"; "PORTRAIT" -> "LANDSCAPE"; else -> "AUTO" }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    })
                    VwfndrGridCell(Modifier.weight(1f), "STABILIZATION", if (supportedStabilizationModes.isEmpty()) "OFF" else stabilizationMode, stabilizationMode != "OFF", supportedStabilizationModes.isEmpty(), rotateText = isLandscapeShooting, onClick = {
                        val index = availableStabilizationModes.indexOf(stabilizationMode).coerceAtLeast(0)
                        stabilizationMode = availableStabilizationModes[(index + 1) % availableStabilizationModes.size]
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    })
                    VwfndrGridCell(Modifier.weight(1f), "RECORD MODE", recordingMode, recordingMode == "VLOG", false, rotateText = isLandscapeShooting, onClick = {
                        if (!isRecording) recordingMode = if (recordingMode == "VLOG") "NORMAL" else "VLOG"
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    })
                    val timelapseValue = when (timelapseMode) { "OFF" -> "OFF"; "1S" -> "1S"; "2S" -> "2S"; else -> String.format(Locale.US, "%.1fS", customTimelapseIntervalSec) }
                    VwfndrGridCell(Modifier.weight(1f), "TIMELAPSE", timelapseValue, timelapseMode != "OFF", timelapseMode == "OFF", rotateText = isLandscapeShooting, onClick = {
                        timelapseMode = when (timelapseMode) { "OFF" -> "1S"; "1S" -> "2S"; "2S" -> "CUSTOM"; else -> "OFF" }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    })
                }
            }
            }
        }

        // Reserve the narrow right edge for the in-app gallery gesture rather
        // than letting Android's back gesture swallow the swipe.
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(36.dp)
                .systemGestureExclusion()
        )

        if (showSettingsPage) {
            IzzySettingsPage(
                accentColorIndex = accentColorIndex,
                onAccentColor = { accentColorIndex = it; NeonLime = AccentPalette[it] },
                onClose = { showSettingsPage = false; isSettingsExpanded = true },
                cameraSettingsContent = { onBack ->
                    CameraSettingsPage(
                is1080p = is1080p,
                onResolution = { is1080p = it },
                currentFps = currentFps,
                fpsOptions = fpsOptions,
                onFps = { fpsIdx = fpsOptions.indexOf(it).coerceAtLeast(0) },
                currentClipSec = currentClipSec,
                clipDurations = clipDurations,
                customTimelapseIntervalSec = customTimelapseIntervalSec,
                onCustomTimelapseInterval = { customTimelapseIntervalSec = it.coerceIn(0.1f, 3600f) },
                onClipDuration = { clipDurIdx = clipDurations.indexOf(it).coerceAtLeast(0) },
                onResetExposure = { speedNorm = null; isoNorm = null; focusNorm = null; evNorm = 0.5f },
                allLenses = allLensOptions,
                hardwareInventory = allCameraHardware,
                legacyInventory = legacyCameraInventory,
                cameraXInventory = cameraXInventory,
                cameraXPhysicalInventory = cameraXPhysicalInventory,
                camera2DiscoveryReport = camera2DiscoveryReport,
                camera2LensControlEntries = camera2LensControlEntries,
                advancedCamera2LensEntries = advancedCamera2LensEntries,
                enabledAdvancedCamera2Ids = enabledAdvancedCamera2Ids,
                onToggleAdvancedCamera2Lens = { id ->
                    val next = if (id in enabledAdvancedCamera2Ids) enabledAdvancedCamera2Ids - id else enabledAdvancedCamera2Ids + id
                    enabledAdvancedCamera2Ids = next
                    lensPreferences.edit().putStringSet("enabled_advanced_camera2_lens_ids", next).apply()
                    if (id in next) {
                        activeDialTarget = DialTarget.LENS
                        pendingCamera2LensSelection = id
                    }
                    if (selectedCamera2LensId == id && id !in next) {
                        selectedCamera2LensId = null
                        useCamera2DiscoveredLens = false
                    }
                },
                camera2DiscoveryEnabled = camera2DiscoveryEnabled,
                onToggleCamera2Discovery = { enabled ->
                    camera2DiscoveryEnabled = enabled
                    lensPreferences.edit().putBoolean("camera2_lens_discovery_enabled", enabled).apply()
                    if (!enabled) {
                        camera2DiscoveryReport = Camera2DiscoveryReport(emptyList(), emptyList(), emptyList(), emptyList())
                        selectedCamera2LensId = null
                        useCamera2DiscoveredLens = false
                    }
                },
                enabledCamera2Ids = enabledCamera2Ids,
                onToggleCamera2Lens = { id ->
                    val next = if (id in enabledCamera2Ids) enabledCamera2Ids - id else enabledCamera2Ids + id
                    enabledCamera2Ids = next
                    lensPreferences.edit().putStringSet("enabled_camera2_lens_ids", next).apply()
                    if (id in next) {
                        activeDialTarget = DialTarget.LENS
                        pendingCamera2LensSelection = id
                    }
                    if (selectedCamera2LensId == id && id !in next) {
                        selectedCamera2LensId = null
                        useCamera2DiscoveredLens = false
                    }
                },
                onRescanCamera2 = {
                    coroutineScope.launch {
                        camera2DiscoveryReport = withContext(Dispatchers.IO) {
                            runCatching { Camera2LensDiscoverer.discover(context) }
                                .getOrElse { Camera2DiscoveryReport(emptyList(), emptyList(), emptyList(), emptyList()) }
                        }
                    }
                },
                sensorNames = cameraSensorNames,
                onSensorNameChange = { key, value ->
                    val updated = cameraSensorNames.toMutableMap()
                    if (value.isBlank()) updated.remove(key) else updated[key] = value
                    cameraSensorNames = updated
                    val json = JSONObject()
                    updated.forEach { (nameKey, nameValue) -> json.put(nameKey, nameValue) }
                    lensPreferences.edit().putString("camera_sensor_names", json.toString()).apply()
                },
                disabledLensKeys = disabledLensKeys,
                onToggleLens = { lens ->
                    val key = lensPreferenceKey(lens)
                    val next = if (key in disabledLensKeys) disabledLensKeys - key else disabledLensKeys + key
                    // Always leave at least one camera available to the viewfinder.
                    if (allLensOptions.count { lensPreferenceKey(it) !in next } >= 1) {
                        disabledLensKeys = next
                        lensPreferences.edit().putStringSet("disabled_lenses", next).apply()
                        lensIdx = 0
                    }
                },
                onOpenEditor = { },
                onClose = { onBack() }
                    )
                }
            )
        }

        if (showGallery) {
            IzzyGalleryScreen(context = context, onClose = { showGallery = false })
        }
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VwfndrGridCell(
    modifier: Modifier = Modifier,
    topLabel: String,
    mainValue: String,
    isSelected: Boolean,
    isDimmed: Boolean,
    rotateText: Boolean = false,
    onDoubleClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(if (isSelected) CellSelected else CellSurface)
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick
            )
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        if (rotateText) {
            Column(                modifier = Modifier.align(Alignment.Center).graphicsLayer { rotationZ = 90f },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = topLabel,
                    color = if (isSelected) NeonLime else TextBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = mainValue,
                    color = if (isDimmed) TextDim else TextBright,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        } else {
            Text(
                text = topLabel,
                color = if (isSelected) NeonLime else TextBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Text(
                text = mainValue,
                color = if (isDimmed) TextDim else TextBright,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
fun DirectRulerSlider(
    activeLabel: String,
    minLabel: String,
    maxLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onDoubleTap: () -> Unit,
    detentCount: Int = 24
) {
    val haptics = LocalHapticFeedback.current
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var lastDetent by remember(detentCount) { mutableIntStateOf((value * detentCount).roundToInt()) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(21.dp)
            .background(Color(0xFF070708))
            .border(0.5.dp, GridLine)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onDoubleTap() })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val padPx = 20.dp.toPx()
                    val usableW = (size.width - padPx * 2f).coerceAtLeast(1f)

                    fun updateFromX(x: Float) {
                        val norm = ((x - padPx) / usableW).coerceIn(0f, 1f)
                        val detent = (norm * detentCount).roundToInt()
                        if (detent != lastDetent) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastDetent = detent
                        }
                        currentOnValueChange(norm)
                    }

                    down.consume()
                    updateFromX(down.position.x)

                    var pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId }
                            ?: event.changes.firstOrNull()
                            ?: break
                        if (!change.pressed) break
                        pointerId = change.id
                        change.consume()
                        updateFromX(change.position.x)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padPx = 20.dp.toPx()
            val trackStart = padPx
            val trackEnd = size.width - padPx
            val trackW = (trackEnd - trackStart).coerceAtLeast(1f)
            val thumbX = trackStart + value.coerceIn(0f, 1f) * trackW
            val centerY = size.height * 0.58f

            val totalTicks = detentCount
            for (i in 0..totalTicks) {
                val tx = trackStart + (i.toFloat() / totalTicks) * trackW
                val isMajor = i % 6 == 0
                val isMid = i % 3 == 0
                val tickH = when {
                    isMajor -> 6.dp.toPx()
                    isMid -> 4.5.dp.toPx()
                    else -> 3.dp.toPx()
                }
                val passed = tx <= thumbX
                drawLine(
                    color = if (passed) NeonLime.copy(alpha = 0.75f) else Color(0xFF4A4A52),
                    start = Offset(tx, centerY - tickH / 2f),
                    end = Offset(tx, centerY + tickH / 2f),
                    strokeWidth = if (isMajor) 0.75.dp.toPx() else 0.5.dp.toPx()
                )
            }

            drawLine(
                color = NeonLime,
                start = Offset(trackStart, centerY),
                end = Offset(thumbX, centerY),
                strokeWidth = 0.8.dp.toPx()
            )

            val thumbW = 6.dp.toPx()
            val thumbH = 10.dp.toPx()
            drawRoundRect(
                color = NeonLime,
                topLeft = Offset(thumbX - thumbW / 2f, centerY - thumbH / 2f),
                size = androidx.compose.ui.geometry.Size(thumbW, thumbH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawLine(
                color = Color.Black,
                start = Offset(thumbX, centerY - 3.5.dp.toPx()),
                end = Offset(thumbX, centerY + 3.5.dp.toPx()),
                strokeWidth = 0.9.dp.toPx()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = minLabel, color = TextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(text = activeLabel, color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(text = maxLabel, color = TextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(UnstableApi::class)
private fun renderTimelapseFrames(context: Context, frames: List<File>, outputFile: File, onComplete: (Boolean, String?) -> Unit) {
    try {
        val items = frames.filter { it.exists() && it.length() > 0L }.map { frame ->
            val item = MediaItem.Builder().setUri(Uri.fromFile(frame)).setImageDurationMs(42L).build()
            EditedMediaItem.Builder(item).setDurationUs(41_666L).setFrameRate(24)
                .setEffects(Effects(emptyList(), listOf(Presentation.createForWidthAndHeight(1080, 1920, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)))).build()
        }
        if (items.isEmpty()) { onComplete(false, "No timelapse frames were captured."); return }
        val composition = Composition.Builder(listOf(EditedMediaItemSequence(items))).build()
        val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) { onComplete(true, null) }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { onComplete(false, exportException.message) }
        }).build()
        transformer.start(composition, outputFile.absolutePath)
    } catch (error: Exception) { onComplete(false, error.message) }
}

private fun saveTimelapseVideoToGallery(context: Context, sourceFile: File): Boolean {
    return try {
    val name = "IZZY_TIMELAPSE_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis()) + ".mp4"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, name); put(MediaStore.Video.Media.MIME_TYPE, "video/mp4"); put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/Izzy Cam"); put(MediaStore.Video.Media.IS_PENDING, 1) }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        try {
            context.contentResolver.openOutputStream(uri)?.use { output -> sourceFile.inputStream().use { it.copyTo(output) } } ?: throw IllegalStateException("Output unavailable")
            context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            true
        } catch (error: Exception) { context.contentResolver.delete(uri, null, null); throw error }
    } else {
        val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Izzy Cam").apply { if (!exists()) mkdirs() }
        val destination = File(directory, name)
        sourceFile.copyTo(destination, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf("video/mp4"), null)
        true
    }
    } catch (_: Exception) { false }
}
