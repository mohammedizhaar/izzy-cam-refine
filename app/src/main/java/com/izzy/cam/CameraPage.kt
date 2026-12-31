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
import android.view.OrientationEventListener
import android.view.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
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

private fun cameraFacingLabel(value: Int?): String = when (value) {
    CameraCharacteristics.LENS_FACING_BACK -> "BACK"
    CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
    CameraCharacteristics.LENS_FACING_EXTERNAL -> "EXTERNAL"
    null -> "UNKNOWN"
    else -> "UNKNOWN ($value)"
}

private fun cameraHardwareLevelLabel(value: Int?): String = when (value) {
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL 3"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
    null -> "UNKNOWN"
    else -> "UNKNOWN ($value)"
}

private fun cameraCapabilityLabels(values: List<Int>): String = values.map { value ->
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
        // Keep every camera ID Android exposes, including auxiliary/depth IDs and
        // IDs with incomplete metadata. The user can hide unwanted entries in Settings.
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

private fun lensPreferenceKey(lens: DetectedLens): String =
    "${lens.cameraId}|${lens.physicalCameraId.orEmpty()}|${lens.isFront}"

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
    val lensOptions = allLensOptions.filter { lensPreferenceKey(it) !in disabledLensKeys }
        .ifEmpty { allLensOptions.take(1) }
    var lensIdx by remember { mutableIntStateOf(0) }

    var activeFilter by remember { mutableStateOf(FilmFilter.NATURAL) }

    var activeDialTarget by remember { mutableStateOf(DialTarget.EV) }
    var speedNorm by remember { mutableStateOf<Float?>(null) }
    var evNorm by remember { mutableFloatStateOf(0.5f) }
    var isoNorm by remember { mutableStateOf<Float?>(null) }
    var focusNorm by remember { mutableStateOf<Float?>(null) }

    var isSettingsExpanded by remember { mutableStateOf(false) }
    var showVueEditor by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    var showMoments by remember { mutableStateOf(false) }
    var showSettingsPage by remember { mutableStateOf(false) }
    LaunchedEffect(showSettingsPage) {
        if (showSettingsPage) {
            IzzySettingsPage(
                accentColorIndex = accentColorIndex,
                onAccentColor = { accentColorIndex = it; NeonLime = AccentPalette[it] },
                onClose = { showSettingsPage = false; isSettingsExpanded = true },
                cameraSettingsContent = {
                    CameraSettingsPage(
                is1080p = is1080p,
                onResolution = { is1080p = it },
                currentFps = currentFps,
                fpsOptions = fpsOptions,
                onFps = { fpsIdx = fpsOptions.indexOf(it).coerceAtLeast(0) },
                currentClipSec = currentClipSec,
                clipDurations = clipDurations,
                onClipDuration = { clipDurIdx = clipDurations.indexOf(it).coerceAtLeast(0) },
                accentColorIndex = accentColorIndex,
                onAccentColor = { accentColorIndex = it; NeonLime = AccentPalette[it] },
                onResetExposure = { speedNorm = null; isoNorm = null; focusNorm = null; evNorm = 0.5f },
                allLenses = allLensOptions,
                hardwareInventory = allCameraHardware,
                legacyInventory = legacyCameraInventory,
                cameraXInventory = cameraXInventory,
                cameraXPhysicalInventory = cameraXPhysicalInventory,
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
                onClose = { showSettingsPage = false; isSettingsExpanded = true }
                    )
                }
            )
        }

        if (showGallery) {
            IzzyGalleryScreen(context = context, onClose = { showGallery = false })
        }
        if (showMoments) {
            IzzyMomentsScreen(
                context = context,
                onClose = { showMoments = false }
            )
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
fun CameraSettingsPage(
    is1080p: Boolean,
    onResolution: (Boolean) -> Unit,
    currentFps: Int,
    fpsOptions: List<Int>,
    onFps: (Int) -> Unit,
    currentClipSec: Int,
    clipDurations: List<Int>,
    onClipDuration: (Int) -> Unit,
    onResetExposure: () -> Unit,
    allLenses: List<DetectedLens>,
    hardwareInventory: List<CameraHardwareEntry>,
    legacyInventory: List<LegacyCameraDiagnostic>,
    cameraXInventory: List<String>,
    cameraXPhysicalInventory: List<CameraXPhysicalDiagnostic>,
    sensorNames: Map<String, String>,
    onSensorNameChange: (String, String) -> Unit,
    disabledLensKeys: Set<String>,
    onToggleLens: (DetectedLens) -> Unit,
    onOpenEditor: () -> Unit,
    onClose: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("settings", color = TextBright, fontSize = 34.sp, fontWeight = FontWeight.Light)
                Text("DONE  ✕", color = NeonLime, fontSize = 12.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Text("VIDEO QUALITY", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            SettingsChoiceRow("resolution", if (is1080p) "1080P" else "720P", "TAP TO CHANGE") { onResolution(!is1080p) }
            SettingsChoiceRow("frame rate", "$currentFps FPS", "NEXT AVAILABLE • LOW FPS APPLIED ON EXPORT") { onFps(fpsOptions[(fpsOptions.indexOf(currentFps) + 1) % fpsOptions.size]) }
            Text("The selected FPS is a capture target; CameraX and the selected lens may use the nearest supported range. Below 24 FPS is finalized during export. 48/60/120 FPS require matching camera hardware support.", color = TextDim, fontSize = 10.sp)
            SettingsChoiceRow("default clip length", if (currentClipSec == 0) "FREE" else "${currentClipSec} SEC", "NEXT AVAILABLE") { onClipDuration(clipDurations[(clipDurations.indexOf(currentClipSec) + 1) % clipDurations.size]) }
            Text("CAMERA CONTROLS", color = TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            SettingsChoiceRow("EXPOSURE / ISO / FOCUS", "RESET TO AUTO", "CLEAR MANUAL OVERRIDES", onResetExposure)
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
fun DirectRulerSlider(
    activeLabel: String,
    minLabel: String,
    maxLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onDoubleTap: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var lastDetent by remember { mutableIntStateOf((value * 24).roundToInt()) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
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
                        val detent = (norm * 24).roundToInt()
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
            val centerY = size.height * 0.62f

            val totalTicks = 24
            for (i in 0..totalTicks) {
                val tx = trackStart + (i.toFloat() / totalTicks) * trackW
                val isMajor = i % 6 == 0
                val isMid = i % 3 == 0
                val tickH = when {
                    isMajor -> 12.dp.toPx()
                    isMid -> 9.dp.toPx()
                    else -> 6.dp.toPx()
                }
                val passed = tx <= thumbX
                drawLine(
                    color = if (passed) NeonLime.copy(alpha = 0.75f) else Color(0xFF4A4A52),
                    start = Offset(tx, centerY - tickH / 2f),
                    end = Offset(tx, centerY + tickH / 2f),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            drawLine(
                color = NeonLime,
                start = Offset(trackStart, centerY),
                end = Offset(thumbX, centerY),
                strokeWidth = 1.6.dp.toPx()
            )

            val thumbW = 10.dp.toPx()
            val thumbH = 20.dp.toPx()
            drawRoundRect(
                color = NeonLime,
                topLeft = Offset(thumbX - thumbW / 2f, centerY - thumbH / 2f),
                size = androidx.compose.ui.geometry.Size(thumbW, thumbH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawLine(
                color = Color.Black,
                start = Offset(thumbX, centerY - 7.dp.toPx()),
                end = Offset(thumbX, centerY + 7.dp.toPx()),
                strokeWidth = 1.8.dp.toPx()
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

@Composable
