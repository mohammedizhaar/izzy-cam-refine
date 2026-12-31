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

enum class DialTarget(val label: String) {
    SHUTTER("SPEED"),
    EV("EV"),
    ISO("ISO"),
    FOCUS("FOCUS"),
    CLIP("CLIP"),
    LENS("LENS")
}

enum class FilmFilter(
    val label: String,
    val overlay: Color,
    // Android ColorMatrix layout: four rows of RGBA coefficients plus offset.
    val matrix4x5: FloatArray
) {
    NATURAL("NATURAL", Color.Transparent, floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )),
    CINE("CINE", Color.Transparent, floatArrayOf(
        1.08f, -0.025f, -0.025f, 0f, 0.018f,
        -0.015f, 1.015f, -0.01f, 0f, 0.006f,
        -0.045f, 0.035f, 0.94f, 0f, 0.018f,
        0f, 0f, 0f, 1f, 0f
    )),
    MONOCHROME("B&W", Color.Transparent, floatArrayOf(
        0.299f, 0.587f, 0.114f, 0f, 0f,
        0.299f, 0.587f, 0.114f, 0f, 0f,
        0.299f, 0.587f, 0.114f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )),
    LEICA_BW("LEICA B&W", Color.Transparent, floatArrayOf(
        0.37f, 0.73f, 0.14f, 0f, 0.035f,
        0.37f, 0.73f, 0.14f, 0f, 0.018f,
        0.37f, 0.73f, 0.14f, 0f, -0.012f,
        0f, 0f, 0f, 1f, 0f
    )),
    NIHON("NIHON", Color.Transparent, floatArrayOf(
        0.93f, -0.018f, -0.012f, 0f, 0.004f,
        -0.018f, 0.98f, 0.025f, 0f, 0.002f,
        -0.035f, 0.045f, 1.12f, 0f, 0.022f,
        0f, 0f, 0f, 1f, 0f
    ))
}


data class DetectedLens(
    // CameraX binds to a camera ID exposed by CameraManager. For a physical
    // lens inside a logical multi-camera, this is the parent logical camera ID.
    val cameraId: String,
    val mmLabel: String,
    val subLabel: String,
    val isFront: Boolean,
    val isMacro: Boolean,
    val zoomRatio: Float = 1f,
    val useDirectIdFilter: Boolean = true,
    val opticalFocalLengthMm: Float = 0f,
    val equivalentFocalLengthMm: Float = 0f,
    val physicalCameraId: String? = null
)

data class RecordedClip(
    val id: Long,
    val file: File,
    val filter: FilmFilter,
    val targetFps: Int,
    val is1080p: Boolean,
    val lensLabel: String,
    val durationSec: Float,
    val thumbnail: Bitmap?,

    val trimStartMs: Long = 0L,
    val trimEndMs: Long = -1L
)

internal val BgBlack = Color(0xFF000000)
internal val CellSurface = Color(0xFF0A0A0B)
internal val CellSelected = Color(0xFF151519)
internal val GridLine = Color(0xFF242429)
internal val TextBright = Color(0xFFFFFFFF)
internal val TextDim = Color(0xFF66666E)
internal var NeonLime = Color(0xFFC8E655)
internal val AccentPalette = listOf(Color(0xFFC8E655), Color(0xFFFF8A32), Color(0xFFB18CFF), Color(0xFF55A9FF), Color(0xFFFFD447))
internal val AccentNames = listOf("LIME GREEN", "ORANGE", "PURPLE", "BLUE", "YELLOW")
internal val RecRed = Color(0xFFFF3B30)

data class GalleryMedia(val uri: Uri, val mimeType: String, val displayName: String, val dateAdded: Long, val durationMs: Long = 0L)
