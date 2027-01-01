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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.AlphaScale
import androidx.media3.effect.TimestampWrapper
import android.text.SpannableString
import com.google.common.collect.ImmutableList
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

@Composable
private fun MomentsVideoPlayer(context: Context, item: GalleryMedia, trimStartMs: Long = 0L, trimEndMs: Long = item.durationMs) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(item.uri, trimStartMs, trimEndMs, item.durationMs) {
        val hasValidTrim = item.durationMs > 0L && trimEndMs > trimStartMs
        val mediaItem = if (hasValidTrim) {
            val end = trimEndMs.coerceAtMost(item.durationMs).coerceAtLeast(trimStartMs + 1L)
            MediaItem.Builder().setUri(item.uri)
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(trimStartMs.coerceAtLeast(0L)).setEndPositionMs(end).build()).build()
        } else MediaItem.fromUri(item.uri)
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(mediaItem)
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> player.pause()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) player.pause()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.pause()
            player.release()
        }
    }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                this.player = player
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun MomentChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(7.dp))
            .background(if (selected) NeonLime else CellSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color.Black else TextBright,
            fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MomentToolIcon(tool: String, active: Boolean, onClick: () -> Unit) {
    val iconColor = if (active) NeonLime else TextDim
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp)) {
        Canvas(Modifier.size(25.dp)) {
            val stroke = 1.8.dp.toPx()
            val style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round)
            val w = size.width
            val h = size.height
            when (tool) {
                "TRIM" -> {
                    drawCircle(iconColor, w * .13f, Offset(w * .22f, h * .76f), style = style)
                    drawCircle(iconColor, w * .13f, Offset(w * .78f, h * .76f), style = style)
                    drawLine(iconColor, Offset(w * .30f, h * .66f), Offset(w * .76f, h * .16f), stroke)
                    drawLine(iconColor, Offset(w * .70f, h * .66f), Offset(w * .24f, h * .16f), stroke)
                }
                "CROP" -> {
                    drawLine(iconColor, Offset(w*.12f,h*.38f), Offset(w*.12f,h*.12f), stroke)
                    drawLine(iconColor, Offset(w*.12f,h*.12f), Offset(w*.38f,h*.12f), stroke)
                    drawLine(iconColor, Offset(w*.62f,h*.12f), Offset(w*.88f,h*.12f), stroke)
                    drawLine(iconColor, Offset(w*.88f,h*.12f), Offset(w*.88f,h*.38f), stroke)
                    drawLine(iconColor, Offset(w*.12f,h*.62f), Offset(w*.12f,h*.88f), stroke)
                    drawLine(iconColor, Offset(w*.12f,h*.88f), Offset(w*.38f,h*.88f), stroke)
                    drawLine(iconColor, Offset(w*.62f,h*.88f), Offset(w*.88f,h*.88f), stroke)
                    drawLine(iconColor, Offset(w*.88f,h*.88f), Offset(w*.88f,h*.62f), stroke)
                }
                "ROTATE" -> {
                    drawArc(iconColor, 205f, 285f, false, Offset(w*.12f,h*.12f),
                        androidx.compose.ui.geometry.Size(w*.76f,h*.76f), style = style)
                    drawLine(iconColor, Offset(w*.72f,h*.10f), Offset(w*.91f,h*.12f), stroke)
                    drawLine(iconColor, Offset(w*.91f,h*.12f), Offset(w*.86f,h*.31f), stroke)
                }
                "FILTER" -> {
                    drawCircle(iconColor, w*.24f, Offset(w*.38f,h*.38f), style = style)
                    drawCircle(iconColor, w*.24f, Offset(w*.62f,h*.38f), style = style)
                    drawCircle(iconColor, w*.24f, Offset(w*.50f,h*.65f), style = style)
                }
                "TEXT" -> {
                    drawLine(iconColor, Offset(w*.15f,h*.22f), Offset(w*.85f,h*.22f), stroke)
                    drawLine(iconColor, Offset(w*.50f,h*.22f), Offset(w*.50f,h*.82f), stroke)
                    drawLine(iconColor, Offset(w*.30f,h*.82f), Offset(w*.70f,h*.82f), stroke)
                }
            }
        }
        if (active) Spacer(Modifier.padding(top = 4.dp).width(18.dp).height(2.dp).background(NeonLime))
    }
}

private fun queryTodaysIzzyVideos(context: Context): List<GalleryMedia> {
    val startOfTodaySeconds = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis / 1000L
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.MIME_TYPE,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.DURATION
    )
    val selection: String
    val args: Array<String>
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        selection = "${MediaStore.Video.Media.RELATIVE_PATH} = ? AND ${MediaStore.Video.Media.DATE_ADDED} >= ?"
        args = arrayOf("DCIM/Izzy Cam/", startOfTodaySeconds.toString())
    } else {
        selection = "${MediaStore.Video.Media.DATA} LIKE ? AND ${MediaStore.Video.Media.DATE_ADDED} >= ?"
        args = arrayOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Izzy Cam/%").absolutePath,
            startOfTodaySeconds.toString()
        )
    }
    val result = mutableListOf<GalleryMedia>()
    context.contentResolver.query(collection, projection, selection, args, "${MediaStore.Video.Media.DATE_ADDED} ASC")?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        while (cursor.moveToNext()) {
            result.add(
                GalleryMedia(
                    Uri.withAppendedPath(collection, cursor.getLong(idCol).toString()),
                    cursor.getString(mimeCol) ?: "video/mp4",
                    cursor.getString(nameCol) ?: "Clip",
                    cursor.getLong(dateCol),
                    cursor.getLong(durationCol).coerceAtLeast(0L)
                )
            )
        }
    }
    return result
}

private fun isLandscapeMomentClip(context: Context, media: GalleryMedia): Boolean? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, media.uri)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val rotated = rotation == 90 || rotation == 270
        if (rotated) height > width else width > height
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private data class MomentClip(
    val media: GalleryMedia,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = media.durationMs,
    val cropMode: String = "FIT",
    val rotationDegrees: Float = 0f,
    val filterName: String = "NONE",
    val overlayText: String = ""
) {
    val keptDurationMs: Long get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)
}

@OptIn(UnstableApi::class)
private fun renderMomentsMontage(
    context: Context,
    clips: List<MomentClip>,
    outputFile: File,
    onComplete: (Boolean, String?) -> Unit
) {
    try {
        val editedItems = mutableListOf<EditedMediaItem>()
        var remainingUs = 60_000_000L
        clips.forEach { clip ->
            if (remainingUs <= 0L) return@forEach
            val sourceStart = clip.trimStartMs.coerceAtLeast(0L)
            val sourceEnd = clip.trimEndMs.coerceAtLeast(sourceStart + 1L)
            val selectedDurationUs = ((sourceEnd - sourceStart) * 1000L).coerceAtMost(remainingUs)
            if (selectedDurationUs <= 0L) return@forEach
            val actualEndMs = sourceStart + (selectedDurationUs / 1000L)
            val mediaItem = MediaItem.Builder()
                .setUri(clip.media.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(sourceStart)
                        .setEndPositionMs(actualEndMs.coerceAtLeast(sourceStart + 1L))
                        .build()
                )
                .build()
            val outputWidth = 1080
            val outputHeight = 1920
            val videoEffects = mutableListOf<androidx.media3.common.Effect>()
            if (clip.rotationDegrees != 0f) {
                videoEffects.add(ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDegrees).build())
            }
            when (clip.filterName) {
                "B&W" -> videoEffects.add(RgbFilter.createGrayscaleFilter())
                "WARM" -> videoEffects.add(RgbMatrix { _, _ ->
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f,
                        0.349f, 0.686f, 0.168f, 0f,
                        0.272f, 0.534f, 0.131f, 0f,
                        0f, 0f, 0f, 1f
                    )
                })
                "COOL" -> videoEffects.add(RgbMatrix { _, _ ->
                    floatArrayOf(
                        0.92f, 0f, 0f, 0f,
                        0f, 1.00f, 0f, 0f,
                        0f, 0f, 1.10f, 0f,
                        0f, 0f, 0f, 1f
                    )
                })
            }
            if (clip.overlayText.isNotBlank()) {
                videoEffects.add(OverlayEffect(ImmutableList.of(
                    TextOverlay.createStaticTextOverlay(SpannableString(clip.overlayText))
                )))
            }
            videoEffects.add(Presentation.createForWidthAndHeight(
                outputWidth, outputHeight,
                if (clip.cropMode == "FILL") Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                else Presentation.LAYOUT_SCALE_TO_FIT
            ))
            editedItems.add(
                EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()
            )
            remainingUs -= selectedDurationUs
        }
        if (editedItems.isEmpty()) {
            onComplete(false, "There are no usable clips to make today's video.")
            return
        }
        val sequence = EditedMediaItemSequence(editedItems)
        val composition = Composition.Builder(listOf(sequence)).build()
        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    onComplete(true, null)
                }
                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    onComplete(false, exportException.message ?: "Couldn't create today's video.")
                }
            })
            .build()
        outputFile.parentFile?.mkdirs()
        transformer.start(composition, outputFile.absolutePath)
    } catch (error: Exception) {
        onComplete(false, error.message ?: "Couldn't create today's video.")
    }
}

private fun saveMomentsVideoToGallery(context: Context, sourceFile: File): Boolean {
    return try {
        val name = "IZZY_MOMENTS_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.mp4"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Izzy Cam/Moments")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { output ->
                sourceFile.inputStream().use { input -> input.copyTo(output) }
            } ?: return false
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "Izzy Cam/Moments"
            ).apply { if (!exists()) mkdirs() }
            sourceFile.copyTo(File(directory, name), overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(File(directory, name).absolutePath), arrayOf("video/mp4"), null)
            true
        }
    } catch (_: Exception) {
        false
    }
}

@Composable
fun IzzyMomentsScreen(context: Context, onClose: () -> Unit) {
    var customMode by remember { mutableStateOf(false) }
    val loadedTodayClips by produceState<List<GalleryMedia>?>(initialValue = null, context) {
        while (true) {
            value = withContext(Dispatchers.IO) { queryTodaysIzzyVideos(context) }
            delay(4_000L)
        }
    }
    val todayClips = loadedTodayClips ?: emptyList()
    val clips = remember { mutableStateListOf<MomentClip>() }
    val addedClips = remember { mutableStateListOf<GalleryMedia>() }
    LaunchedEffect(todayClips, addedClips.toList(), customMode) {
        val previous = clips.associateBy { it.media.uri.toString() }
        val sourceClips = if (customMode) addedClips.toList() else todayClips + addedClips
        val matchingClips = withContext(Dispatchers.IO) {
            sourceClips.distinctBy { it.uri.toString() }.filter { media ->
                isLandscapeMomentClip(context, media) == false
            }
        }
        val refreshed = matchingClips.map { media ->
            previous[media.uri.toString()]?.copy(media = media) ?: MomentClip(media)
        }
        clips.clear()
        clips.addAll(refreshed)
    }
    var selectedClipIndex by remember { mutableIntStateOf(-1) }
    var highlightedClipIndex by remember { mutableIntStateOf(-1) }
    var activeMomentTool by remember { mutableStateOf("CLIPS") }
    var trimDragHandle by remember { mutableIntStateOf(0) }
    var editingTrimStartMs by remember { mutableFloatStateOf(0f) }
    var editingTrimEndMs by remember { mutableFloatStateOf(1f) }
    val latestEditingTrimStartMs = rememberUpdatedState(editingTrimStartMs)
    val latestEditingTrimEndMs = rememberUpdatedState(editingTrimEndMs)
    val momentsPreferences = remember(context) { context.getSharedPreferences("izzy_moments_cache", Context.MODE_PRIVATE) }
    val cachedPreview = remember(context, customMode) { File(context.cacheDir, if (customMode) "izzy_moments_custom.mp4" else "izzy_moments_today.mp4") }
    var previewFile by remember(customMode) { mutableStateOf(cachedPreview.takeIf { it.exists() && it.length() > 0L }) }
    var isBuilding by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var buildError by remember { mutableStateOf<String?>(null) }
    var renderVersion by remember { mutableIntStateOf(0) }
    val clipSignature = (if (customMode) "custom|" else "today|") + clips.joinToString("|") {
        "${it.media.uri}:${it.trimStartMs}:${it.trimEndMs}:${it.cropMode}:${it.rotationDegrees}:${it.filterName}:${it.overlayText}"
    }
    val signatureKey = if (customMode) "custom_clip_signature" else "clip_signature"

    LaunchedEffect(loadedTodayClips, clipSignature, customMode) {
        if (!customMode && loadedTodayClips == null) return@LaunchedEffect
        if (!customMode && todayClips.isNotEmpty() && clips.isEmpty()) return@LaunchedEffect
        if ((customMode && clips.isEmpty()) || (!customMode && (todayClips.isEmpty() || clips.isEmpty()))) {
            renderVersion += 1
            previewFile = null
            cachedPreview.delete()
            momentsPreferences.edit().remove(signatureKey).apply()
            isBuilding = false
            buildError = null
        } else if (momentsPreferences.getString(signatureKey, null) != clipSignature || !cachedPreview.exists() || cachedPreview.length() == 0L) {
            renderVersion += 1
            previewFile = null
            val version = renderVersion
            val output = File(context.cacheDir, "izzy_moments_build_" + version + ".mp4")
            isBuilding = true
            buildError = null
            renderMomentsMontage(context, clips.toList(), output) { success, error ->
                if (renderVersion == version) {
                    isBuilding = false
                    if (success) {
                        runCatching {
                            output.copyTo(cachedPreview, overwrite = true)
                            momentsPreferences.edit().putString(signatureKey, clipSignature).apply()
                            output.delete()
                            previewFile = cachedPreview
                        }.onFailure {
                            output.delete()
                            buildError = it.message ?: "Preview cache failed."
                        }
                    } else {
                        output.delete()
                        buildError = error
                    }
                } else output.delete()
            }
        } else {
            previewFile = cachedPreview
            isBuilding = false
            buildError = null
        }
    }

    val totalSelectedMs = clips.sumOf { it.keptDurationMs }
    val montageDurationMs = totalSelectedMs.coerceAtMost(60_000L)
    val selectedClip = clips.getOrNull(selectedClipIndex)
    val todayLabel = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(System.currentTimeMillis()).lowercase()
    val scope = rememberCoroutineScope()
    val customClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        scope.launch {
            val mediaItems = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, uri)
                            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            if (duration <= 0L) null else GalleryMedia(uri, context.contentResolver.getType(uri) ?: "video/mp4", "Selected clip", System.currentTimeMillis() / 1000L, duration)
                        } finally { retriever.release() }
                    }.getOrNull()
                }
            }
            addedClips.clear()
            addedClips.addAll(mediaItems.distinctBy { it.uri.toString() })
            if (mediaItems.isEmpty()) Toast.makeText(context, "No usable videos selected", Toast.LENGTH_SHORT).show()
        }
    }
    val addClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                val media = withContext(Dispatchers.IO) {
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, uri)
                            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
                            GalleryMedia(uri, mime, "Added clip", System.currentTimeMillis() / 1000L, duration)
                        } finally { retriever.release() }
                    }.getOrNull()
                }
                if (media != null && media.durationMs > 0L) addedClips.add(media)
                else Toast.makeText(context, "Couldn't add this video", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Trim and filmstrip swipes belong to the editor; never navigate back to Camera from a swipe.
    Box(Modifier.fillMaxSize().background(BgBlack)) {
        Column(Modifier.fillMaxSize()) {
            // Full-bleed preview: no title bar, side inset, or rounded frame.
            Box(
                Modifier.fillMaxWidth().weight(1f).background(Color(0xFF09090A)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    Modifier.align(Alignment.TopStart).zIndex(2f).padding(start = 14.dp, top = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Canvas(Modifier.size(34.dp)) {
                        val stroke = 2.8.dp.toPx()
                        drawRoundRect(NeonLime, topLeft = Offset(size.width * .08f, size.height * .08f),
                            size = androidx.compose.ui.geometry.Size(size.width * .84f, size.height * .84f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * .18f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                        drawCircle(NeonLime, size.width * .25f, center = Offset(size.width * .5f, size.height * .52f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                        drawCircle(NeonLime, size.width * .065f, center = Offset(size.width * .73f, size.height * .27f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("moments", color = NeonLime, fontSize = 18.sp, fontWeight = FontWeight.Light)
                        Text("MEMORIES OF YOUR LIFE", color = NeonLime.copy(alpha = .72f), fontSize = 6.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Image(
                    painter = painterResource(R.drawable.ic_moments_brand),
                    contentDescription = "Return to camera",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.TopEnd).zIndex(2f)
                        .padding(end = 14.dp, top = 58.dp)
                        .size(34.dp)
                        .clickable(enabled = !isExporting) { onClose() }
                )
                val operationIndex = selectedClipIndex.takeIf { it in clips.indices }
                    ?: highlightedClipIndex.takeIf { it in clips.indices }
                    ?: clips.indices.firstOrNull()
                val operationClip = operationIndex?.let { clips.getOrNull(it) }
                when {
                    activeMomentTool != "CLIPS" && operationClip != null -> {
                        MomentsVideoPlayer(context, operationClip.media,
                            if (activeMomentTool == "TRIM") editingTrimStartMs.toLong() else operationClip.trimStartMs,
                            if (activeMomentTool == "TRIM") editingTrimEndMs.toLong() else operationClip.trimEndMs)
                    }
                    previewFile != null && previewFile!!.exists() -> {
                        MomentsVideoPlayer(context, GalleryMedia(Uri.fromFile(previewFile!!), "video/mp4", "Today's Moments", 0L))
                    }
                    customMode && clips.isEmpty() -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("make your own moment", color = TextBright, fontSize = 20.sp, fontWeight = FontWeight.Light)
                            Text("Choose videos from your phone gallery below.", color = TextDim, fontSize = 10.sp)
                        }
                    }
                    loadedTodayClips == null -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("loading today's clips…", color = TextBright, fontSize = 18.sp, fontWeight = FontWeight.Light)
                            Text("Finding videos in your Izzy Cam gallery", color = TextDim, fontSize = 10.sp)
                        }
                    }
                    isBuilding -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("putting today together…", color = TextBright, fontSize = 18.sp, fontWeight = FontWeight.Light)
                            Text("Preparing your one-minute cut", color = TextDim, fontSize = 10.sp)
                        }
                    }
                    todayClips.isEmpty() -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("nothing captured today", color = TextBright, fontSize = 21.sp, fontWeight = FontWeight.Light)
                            Text("Today's videos from your Izzy Cam gallery will appear here.", color = TextDim, fontSize = 11.sp, textAlign = TextAlign.Center)
                        }
                    }
                    else -> Text(buildError ?: "Couldn't prepare today's video.", color = TextDim, fontSize = 12.sp)
                }

            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (customMode) "CUSTOM CUT" else "TODAY'S CUT", color = TextBright, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${clips.size} CLIPS  •  ${(montageDurationMs / 1000L)} SEC / 60 SEC",
                        color = TextDim, fontSize = 9.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(CellSurface)
                            .clickable(enabled = !isExporting && !isBuilding) {
                                customMode = !customMode
                                addedClips.clear()
                                clips.clear()
                                selectedClipIndex = -1
                                highlightedClipIndex = -1
                                previewFile = null
                            }
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (customMode) "TODAY'S CLIP" else "CUSTOM", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (previewFile != null && !isBuilding && !isExporting) NeonLime else CellSurface)
                        .clickable(enabled = previewFile != null && !isBuilding && !isExporting) {
                            val source = previewFile ?: return@clickable
                            isExporting = true
                            scope.launch {
                                val saved = withContext(Dispatchers.IO) { saveMomentsVideoToGallery(context, source) }
                                isExporting = false
                                Toast.makeText(context, if (saved) (if (customMode) "Custom Moments exported to Movies/Izzy Cam/Moments" else "Today's Moments exported to Movies/Izzy Cam/Moments") else "Export failed", Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isExporting) "EXPORTING…" else "EXPORT  ↗", color = if (previewFile != null && !isBuilding) Color.Black else TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (activeMomentTool == "CLIPS") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("TRIM", "CROP", "ROTATE", "FILTER", "TEXT").forEach { tool ->
                        MomentToolIcon(tool, false) {
                            activeMomentTool = tool
                            val index = selectedClipIndex.takeIf { it in clips.indices }
                                ?: highlightedClipIndex.takeIf { it in clips.indices }
                                ?: clips.indices.firstOrNull() ?: -1
                            if (index >= 0) {
                                selectedClipIndex = index
                                highlightedClipIndex = index
                                editingTrimStartMs = clips[index].trimStartMs.toFloat()
                                editingTrimEndMs = clips[index].trimEndMs.toFloat()
                            }
                        }
                    }
                    Box(Modifier.size(34.dp).clip(CircleShape).background(NeonLime)
                        .clickable {
                            if (customMode) customClipPicker.launch(arrayOf("video/*"))
                            else addClipPicker.launch(arrayOf("video/*"))
                        }, contentAlignment = Alignment.Center) {
                        Text("+", color = BgBlack, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 5.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (customMode) "SELECTED CLIPS" else "TODAY'S CLIPS", color = TextBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("TAP TO EDIT", color = TextDim, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
                if (clips.isEmpty()) {
                    Text(if (customMode) "No clips selected. Tap + to choose videos from your phone gallery." else "No clips selected for today's cut.",
                        color = TextDim, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp))
                } else {
                    LazyRow(Modifier.fillMaxWidth().height(116.dp).padding(bottom = 4.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        itemsIndexed(clips, key = { _, clip -> clip.media.uri.toString() }) { index, clip ->
                            val thumb by produceState<Bitmap?>(null, clip.media.uri) {
                                value = withContext(Dispatchers.IO) { loadGalleryThumbnail(context, clip.media) }
                            }
                            Box(Modifier.width(65.dp).height(110.dp).clip(RoundedCornerShape(6.dp))
                                .border(if (highlightedClipIndex == index) 2.dp else 1.dp,
                                    if (highlightedClipIndex == index) NeonLime else GridLine, RoundedCornerShape(6.dp))
                                .background(CellSurface).clickable {
                                    highlightedClipIndex = index
                                    selectedClipIndex = index
                                    editingTrimStartMs = clip.trimStartMs.toFloat()
                                    editingTrimEndMs = clip.trimEndMs.toFloat()
                                }) {
                                if (thumb != null) Image(thumb!!.asImageBitmap(), clip.media.displayName,
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                Text("${index + 1}", color = TextBright, fontSize = 9.sp,
                                    modifier = Modifier.align(Alignment.TopStart).background(Color.Black.copy(alpha = .7f)).padding(3.dp))
                                Text("×", color = Color.White, fontSize = 14.sp,
                                    modifier = Modifier.align(Alignment.TopEnd).clickable {
                                        clips.removeAt(index)
                                        if (highlightedClipIndex == index) highlightedClipIndex = -1
                                        else if (highlightedClipIndex > index) highlightedClipIndex -= 1
                                        selectedClipIndex = -1
                                    }.padding(horizontal = 5.dp, vertical = 1.dp))
                                Text("${(clip.keptDurationMs / 1000f * 10f).roundToInt() / 10f}s", color = TextBright,
                                    fontSize = 8.sp, modifier = Modifier.align(Alignment.BottomEnd)
                                        .background(Color.Black.copy(alpha = .75f)).padding(3.dp))
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().background(Color(0xFF151518)).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(activeMomentTool, color = NeonLime, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("DONE", color = TextBright, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { activeMomentTool = "CLIPS" }.padding(5.dp))
                    }
                    val targetIndex = selectedClipIndex.takeIf { it in clips.indices }
                        ?: highlightedClipIndex.takeIf { it in clips.indices }
                        ?: clips.indices.firstOrNull()
                    val target = targetIndex?.let { clips.getOrNull(it) }
                    when (activeMomentTool) {
                        "TRIM" -> if (target != null) {
                            Box(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(6.dp)).background(CellSurface)
                                .pointerInput(target.media.uri, target.media.durationMs) {
                                    detectHorizontalDragGestures(onDragStart = { point ->
                                        val sx = editingTrimStartMs / target.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                                        val ex = editingTrimEndMs / target.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                                        trimDragHandle = if (abs(point.x - sx) <= abs(point.x - ex)) 1 else 2
                                    }, onHorizontalDrag = { change, dragAmount ->
                                        val delta = dragAmount / size.width.coerceAtLeast(1) * target.media.durationMs
                                        if (trimDragHandle == 1) editingTrimStartMs = (editingTrimStartMs + delta).coerceIn(0f, editingTrimEndMs - 500f)
                                        else editingTrimEndMs = (editingTrimEndMs + delta).coerceIn(editingTrimStartMs + 500f, target.media.durationMs.toFloat())
                                        change.consume()
                                    })
                                }) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val sx = editingTrimStartMs / target.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                                    val ex = editingTrimEndMs / target.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                                    drawRect(Color.Black.copy(alpha = .55f), Offset.Zero, androidx.compose.ui.geometry.Size(sx, size.height))
                                    drawRect(Color.Black.copy(alpha = .55f), Offset(ex, 0f), androidx.compose.ui.geometry.Size(size.width-ex, size.height))
                                    drawLine(NeonLime, Offset(sx,0f), Offset(sx,size.height), 3.dp.toPx())
                                    drawLine(NeonLime, Offset(ex,0f), Offset(ex,size.height), 3.dp.toPx())
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("IN ${editingTrimStartMs / 1000f}s", color = NeonLime, fontSize = 9.sp)
                                Text("OUT ${editingTrimEndMs / 1000f}s", color = NeonLime, fontSize = 9.sp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                MomentChoiceChip("APPLY TRIM", true) {
                                    targetIndex?.let { i -> clips[i] = clips[i].copy(
                                        trimStartMs = editingTrimStartMs.toLong().coerceAtLeast(0L),
                                        trimEndMs = editingTrimEndMs.toLong().coerceAtLeast(editingTrimStartMs.toLong()+500L).coerceAtMost(target.media.durationMs))
                                    }
                                    activeMomentTool = "CLIPS"
                                }
                            }
                        } else Text("Select a clip below first.", color = TextDim, fontSize = 10.sp)
                        "CROP" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("FIT", "FILL").forEach { choice -> MomentChoiceChip(choice, target?.cropMode == choice) {
                                targetIndex?.let { clips[it] = clips[it].copy(cropMode = choice) }
                            } }
                        }
                        "ROTATE" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("0°", "90°", "180°", "270°").forEachIndexed { i, choice -> MomentChoiceChip(choice, target?.rotationDegrees == i*90f) {
                                targetIndex?.let { clips[it] = clips[it].copy(rotationDegrees = i*90f) }
                            } }
                        }
                        "FILTER" -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("NONE", "B&W", "WARM", "COOL").forEach { choice -> MomentChoiceChip(choice, target?.filterName == choice) {
                                targetIndex?.let { clips[it] = clips[it].copy(filterName = choice) }
                            } }
                        }
                        "TEXT" -> {
                            var textValue by remember(targetIndex, target?.overlayText) { mutableStateOf(target?.overlayText.orEmpty()) }
                            BasicTextField(value = textValue, onValueChange = { value ->
                                textValue = value
                                targetIndex?.let { clips[it] = clips[it].copy(overlayText = value) }
                            }, singleLine = true, textStyle = TextStyle(color = TextBright, fontSize = 14.sp),
                                modifier = Modifier.fillMaxWidth().background(CellSurface, RoundedCornerShape(7.dp)).padding(10.dp),
                                decorationBox = { inner -> Box {
                                    if (textValue.isEmpty()) Text("Enter text to place over this clip", color = TextDim, fontSize = 12.sp)
                                    inner()
                                } })
                        }
                    }
                }
            }
        }

        selectedClip?.let { clip ->
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFF202024)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TRIM CLIP", color = TextBright, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("DONE", color = NeonLime, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val index = selectedClipIndex
                            val current = clips.getOrNull(index)
                            if (current != null) {
                                clips[index] = current.copy(
                                    trimStartMs = editingTrimStartMs.toLong().coerceAtLeast(0L),
                                    trimEndMs = editingTrimEndMs.toLong().coerceAtLeast(editingTrimStartMs.toLong() + 500L)
                                        .coerceAtMost(current.media.durationMs)
                                )
                            }
                            selectedClipIndex = -1
                        }.padding(6.dp))
                }
                // Selected clip playback is in the main preview, using the active trim range.
                Box(
                    Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(6.dp)).background(CellSurface)
                        .pointerInput(clip.media.uri, clip.media.durationMs) {
                            detectHorizontalDragGestures(
                                onDragStart = { point ->
                                    val sx = latestEditingTrimStartMs.value / clip.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                                    val ex = latestEditingTrimEndMs.value / clip.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                                    trimDragHandle = if (kotlin.math.abs(point.x - sx) <= kotlin.math.abs(point.x - ex)) 1 else 2
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    val deltaMs = dragAmount / size.width.coerceAtLeast(1) * clip.media.durationMs
                                    if (trimDragHandle == 1) {
                                        editingTrimStartMs = (latestEditingTrimStartMs.value + deltaMs)
                                            .coerceIn(0f, latestEditingTrimEndMs.value - 500f)
                                    } else {
                                        editingTrimEndMs = (latestEditingTrimEndMs.value + deltaMs)
                                            .coerceIn(latestEditingTrimStartMs.value + 500f, clip.media.durationMs.toFloat())
                                    }
                                    change.consume()
                                }
                            )
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val sx = editingTrimStartMs / clip.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                        val ex = editingTrimEndMs / clip.media.durationMs.coerceAtLeast(1L).toFloat() * size.width
                        drawRect(Color.Black.copy(alpha = .58f), Offset.Zero, androidx.compose.ui.geometry.Size(sx, size.height))
                        drawRect(Color.Black.copy(alpha = .58f), Offset(ex, 0f), androidx.compose.ui.geometry.Size(size.width - ex, size.height))
                        drawRoundRect(NeonLime, Offset(sx, 0f), androidx.compose.ui.geometry.Size((ex - sx).coerceAtLeast(0f), size.height), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                        drawLine(NeonLime, Offset(sx, 0f), Offset(sx, size.height), 4.dp.toPx())
                        drawLine(NeonLime, Offset(ex, 0f), Offset(ex, size.height), 4.dp.toPx())
                        drawCircle(NeonLime, 7.dp.toPx(), Offset(sx, size.height / 2f))
                        drawCircle(NeonLime, 7.dp.toPx(), Offset(ex, size.height / 2f))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("IN  •  ${editingTrimStartMs / 1000f}s", color = NeonLime, fontSize = 10.sp)
                    Text("OUT  •  ${editingTrimEndMs / 1000f}s", color = NeonLime, fontSize = 10.sp)
                }
                Text("Drag either lime handle to trim. Original clip stays unchanged.", color = TextDim, fontSize = 9.sp)
            }
        }
    }
}


@Composable
fun VueVlogEditorScreen(
    clips: List<RecordedClip>,
    isExporting: Boolean,
    onReorder: (Int, Int) -> Unit,
    onDeleteClip: (Int) -> Unit,
    onTrimClip: (Int, Long, Long) -> Unit,
    onClose: () -> Unit,
    onExport: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    var selectedIndex by remember(clips.size) { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf("CLIPS") }
    var trimStart by remember { mutableLongStateOf(0L) }
    var trimEnd by remember { mutableLongStateOf(0L) }
    var dragHandle by remember { mutableIntStateOf(0) }
    val selected = clips.getOrNull(selectedIndex)
    val durationMs = selected?.let { (it.durationSec * 1000f).toLong().coerceAtLeast(1L) } ?: 1L
    val effectiveEnd = selected?.let { if (it.trimEndMs < 0L) durationMs else it.trimEndMs.coerceIn(1L, durationMs) } ?: 1L

    LaunchedEffect(selected?.id, selected?.trimStartMs, selected?.trimEndMs) {
        if (selected != null) {
            trimStart = selected.trimStartMs.coerceIn(0L, durationMs - 1L)
            trimEnd = effectiveEnd
        }
    }

    val filmstrip by produceState<List<Bitmap?>>(initialValue = emptyList(), selected?.file) {
        val file = selected?.file
        value = if (file == null) emptyList() else withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val durationUs = durationMs * 1000L
                (0 until 7).map { index ->
                    retriever.getFrameAtTime((durationUs * index / 6L).coerceIn(0L, durationUs), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            } catch (_: Exception) {
                listOf(selected?.thumbnail, selected?.thumbnail, selected?.thumbnail, selected?.thumbnail, selected?.thumbnail, selected?.thumbnail, selected?.thumbnail)
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(BgBlack)) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("← CAM", color = TextBright, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.clickable(enabled = !isExporting) { onClose() }.padding(vertical = 10.dp))
            Text("${clips.size} CLIPS", color = TextDim, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Box(
                Modifier.clip(RoundedCornerShape(5.dp))
                    .background(if (clips.isNotEmpty() && !isExporting) NeonLime else CellSurface)
                    .clickable(enabled = clips.isNotEmpty() && !isExporting) { onExport() }
                    .padding(horizontal = 15.dp, vertical = 9.dp)
            ) {
                Text(if (isExporting) "EXPORTING…" else "EXPORT", color = if (clips.isNotEmpty() && !isExporting) Color.Black else TextDim,
                    fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().background(Color(0xFF080809))
                .pointerInput(Unit) {
                    var totalDx = 0f
                    detectDragGestures(
                        onDragStart = { totalDx = 0f },
                        onDrag = { change, amount -> totalDx += amount.x; change.consume() },
                        onDragEnd = { if (totalDx > 88.dp.toPx()) onClose() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (selected == null) {
                Text("NO CLIPS YET", color = TextDim, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            } else {
                GalleryVideoPlayer(
                    context,
                    GalleryMedia(Uri.fromFile(selected.file), "video/mp4", selected.file.name, 0L, durationMs)
                )
            }
        }

        if (activeTool == "TRIM" && selected != null) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF111114)).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("TRIM", color = TextBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        Text("✕", color = TextBright, fontSize = 20.sp, modifier = Modifier.clickable {
                            trimStart = selected.trimStartMs.coerceAtLeast(0L)
                            trimEnd = effectiveEnd
                            activeTool = "CLIPS"
                        }.padding(horizontal = 4.dp))
                        Text("✓", color = NeonLime, fontSize = 20.sp, modifier = Modifier.clickable {
                            val minimumSpan = 500L.coerceAtMost(durationMs)
                            val safeStart = trimStart.coerceIn(0L, (durationMs - minimumSpan).coerceAtLeast(0L))
                            val safeEnd = trimEnd.coerceIn((safeStart + minimumSpan).coerceAtMost(durationMs), durationMs)
                            onTrimClip(selectedIndex, safeStart, safeEnd)
                            activeTool = "CLIPS"
                        }.padding(horizontal = 4.dp))
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(5.dp)).background(CellSurface)
                        .pointerInput(selected.id, durationMs, trimStart, trimEnd) {
                            detectDragGestures(
                                onDragStart = { point ->
                                    val sx = trimStart.toFloat() / durationMs * size.width
                                    val ex = trimEnd.toFloat() / durationMs * size.width
                                    dragHandle = if (kotlin.math.abs(point.x - sx) <= kotlin.math.abs(point.x - ex)) 1 else 2
                                },
                                onDrag = { change, _ ->
                                    val position = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val value = (position * durationMs).toLong()
                                    if (dragHandle == 1) trimStart = value.coerceIn(0L, (trimEnd - 500L).coerceAtLeast(0L))
                                    else trimEnd = value.coerceIn((trimStart + 500L).coerceAtMost(durationMs), durationMs)
                                    change.consume()
                                }
                            )
                        }
                ) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        filmstrip.forEach { frame ->
                            Box(Modifier.weight(1f).fillMaxHeight().background(CellSurface)) {
                                if (frame != null) Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val sx = trimStart.toFloat() / durationMs * size.width
                        val ex = trimEnd.toFloat() / durationMs * size.width
                        drawRect(Color.Black.copy(alpha = 0.48f), Offset.Zero, androidx.compose.ui.geometry.Size(sx, size.height.toFloat()))
                        drawRect(Color.Black.copy(alpha = 0.48f), Offset(ex, 0f), androidx.compose.ui.geometry.Size(size.width.toFloat() - ex, size.height.toFloat()))
                        drawLine(NeonLime, Offset(sx, 0f), Offset(sx, size.height), 4.dp.toPx())
                        drawLine(NeonLime, Offset(ex, 0f), Offset(ex, size.height), 4.dp.toPx())
                        drawLine(Color.White, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.dp.toPx())
                        drawCircle(NeonLime, 7.dp.toPx(), Offset(sx, size.height / 2f))
                        drawCircle(NeonLime, 7.dp.toPx(), Offset(ex, size.height / 2f))
                    }
                }
                Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                    val seconds = (durationMs / 1000L).coerceAtLeast(1L)
                    val count = seconds.coerceAtMost(30L).toInt()
                    for (i in 0..count) {
                        val x = size.width * i / count.coerceAtLeast(1)
                        val major = i % 5 == 0
                        drawLine(TextDim, Offset(x, 0f), Offset(x, if (major) 12.dp.toPx() else 6.dp.toPx()), 1.dp.toPx())
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("IN  ${String.format(Locale.US, "%.1f", trimStart / 1000f)}s", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("OUT  ${String.format(Locale.US, "%.1f", trimEnd / 1000f)}s", color = NeonLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Text("Drag either handle to set the cut. Original clip stays unchanged.", color = TextDim, fontSize = 9.sp)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                listOf("CLIPS", "TRIM", "FILTER", "MUSIC", "SPEED").forEach { tool ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            activeTool = tool
                            if (tool == "TRIM" && selected != null) {
                                trimStart = selected.trimStartMs.coerceAtLeast(0L)
                                trimEnd = effectiveEnd
                            }
                        }.padding(horizontal = 5.dp, vertical = 6.dp)) {
                        Text(tool, color = if (activeTool == tool) NeonLime else TextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        if (activeTool == tool) Spacer(Modifier.padding(top = 4.dp).width(18.dp).height(2.dp).background(NeonLime))
                    }
                }
            }
            Text(
                when (activeTool) {
                    "FILTER" -> "FILTERS COMING LATER"
                    "MUSIC" -> "MUSIC TOOLS COMING LATER"
                    "SPEED" -> "SPEED CONTROL COMING LATER"
                    else -> "PLAYBACK"
                },
                color = TextDim, fontSize = 8.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp)
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth().height(132.dp).padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(clips, key = { _, clip -> clip.id }) { index, clip ->
                    Box(
                        Modifier.width(78.dp).height(112.dp).clip(RoundedCornerShape(5.dp))
                            .border(if (selectedIndex == index) 2.dp else 1.dp, if (selectedIndex == index) NeonLime else GridLine)
                            .background(CellSurface)
                            .clickable { selectedIndex = index; activeTool = "CLIPS" }
                            .pointerInput(clips.size, index) {
                                detectDragGestures(
                                    onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        if (amount.x > 22.dp.toPx() && index < clips.lastIndex) onReorder(index, index + 1)
                                        else if (amount.x < -22.dp.toPx() && index > 0) onReorder(index, index - 1)
                                    }
                                )
                            }
                    ) {
                        if (clip.thumbnail != null) Image(clip.thumbnail.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Text("${index + 1}", color = TextBright, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopStart).background(Color.Black.copy(alpha = 0.7f)).padding(4.dp))
                        Text("×", color = RecRed, fontSize = 18.sp, modifier = Modifier.align(Alignment.TopEnd).clickable {
                            onDeleteClip(index)
                            if (selectedIndex >= clips.size - 1) selectedIndex = (clips.size - 2).coerceAtLeast(0)
                        }.padding(horizontal = 6.dp, vertical = 2.dp))
                        Text(String.format(Locale.US, "%.1fs", clip.durationSec), color = TextBright, fontSize = 9.sp,
                            modifier = Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.75f)).padding(4.dp))
                    }
                }
            }
        }
    }
}

