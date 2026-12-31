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

private fun queryIzzyGallery(context: Context): List<GalleryMedia> {
    val result = mutableListOf<GalleryMedia>()
    fun collect(collection: Uri, folder: String, oldFolder: File, mime: String) {
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.DATE_ADDED)
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "${MediaStore.MediaColumns.RELATIVE_PATH} = ?" else "${MediaStore.MediaColumns.DATA} LIKE ?"
        val args = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) arrayOf(folder) else arrayOf(File(oldFolder, "%").absolutePath)
        context.contentResolver.query(collection, projection, selection, args, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            while (c.moveToNext()) result.add(GalleryMedia(
                Uri.withAppendedPath(collection, c.getLong(idCol).toString()),
                c.getString(mimeCol) ?: mime, c.getString(nameCol) ?: "Media", c.getLong(dateCol)
            ))
        }
    }
    val izzyFolder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Izzy Cam")
    collect(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "DCIM/Izzy Cam/", izzyFolder, "image/jpeg")
    collect(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "DCIM/Izzy Cam/", izzyFolder, "video/mp4")
    return result.sortedByDescending { it.dateAdded }
}

private fun loadGalleryThumbnail(context: Context, item: GalleryMedia): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.contentResolver.loadThumbnail(item.uri, android.util.Size(720, 720), null)
    } else if (item.mimeType.startsWith("video/")) {
        MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, android.content.ContentUris.parseId(item.uri), MediaStore.Video.Thumbnails.MINI_KIND, null)
    } else {
        MediaStore.Images.Thumbnails.getThumbnail(context.contentResolver, android.content.ContentUris.parseId(item.uri), MediaStore.Images.Thumbnails.MINI_KIND, null)
    }
} catch (_: Exception) { null }

private fun loadFullGalleryImage(context: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
        android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val sourceWidth = info.size.width.coerceAtLeast(1)
            val sourceHeight = info.size.height.coerceAtLeast(1)
            val scale = minOf(1f, 3072f / maxOf(sourceWidth, sourceHeight).toFloat())
            decoder.setTargetSize(
                (sourceWidth * scale).roundToInt().coerceAtLeast(1),
                (sourceHeight * scale).roundToInt().coerceAtLeast(1)
            )
        }
    } else {
        context.contentResolver.openInputStream(uri)?.use { input ->
            android.graphics.BitmapFactory.decodeStream(input)
        }
    }
} catch (_: Exception) { null }

@Composable
fun IzzyGalleryScreen(context: Context, onClose: () -> Unit) {
    val media = remember { queryIzzyGallery(context) }
    var selectedItem by remember { mutableStateOf<GalleryMedia?>(null) }
    Box(
        Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var dx = 0f
                    var dy = 0f
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        dx += change.position.x - change.previousPosition.x
                        dy += change.position.y - change.previousPosition.y
                    } while (event.changes.any { it.pressed })
                    if (dx > 88.dp.toPx() && dx > kotlin.math.abs(dy) * 1.3f) onClose()
                }
            }
    ) {
        Column(Modifier.fillMaxSize().then(if (selectedItem != null) Modifier.blur(18.dp) else Modifier)) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text("gallery", color = TextBright, fontSize = 32.sp, fontWeight = FontWeight.Light)
                    Text("${media.size} PHOTOS & CLIPS", color = TextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text("CAMERA  ✕", color = NeonLime, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            if (media.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Your Izzy Cam photos and clips will appear here.", color = TextDim, fontSize = 13.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    itemsIndexed(
                        media,
                        key = { _, item -> item.uri.toString() },
                        span = { index, _ -> GridItemSpan(if (index % 5 == 0) 4 else 2) }
                    ) { index, item ->
                        val thumbnail by produceState<Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.IO) { loadGalleryThumbnail(context, item) }
                        }
                        val ratio = when {
                            index % 5 == 0 -> 1.55f
                            index % 3 == 1 -> 0.78f
                            else -> 1.08f
                        }
                        Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(CellSurface).clickable { selectedItem = item }, contentAlignment = Alignment.Center) {
                            if (thumbnail != null) {
                                Image(bitmap = thumbnail!!.asImageBitmap(), contentDescription = item.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Text("IZZY CAM", color = TextDim, fontSize = 10.sp)
                            }
                            if (item.mimeType.startsWith("video/")) {
                                Text("▶", color = Color.White, fontSize = 18.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }
        selectedItem?.let { item ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).clickable { selectedItem = null }, contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.78f).background(Color(0xFF09090A), RoundedCornerShape(12.dp)).clickable(enabled = false) { }, contentAlignment = Alignment.Center) {
                    if (item.mimeType.startsWith("video/")) {
                        GalleryVideoPlayer(context, item)
                    } else {
                        val fullImage by produceState<Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.IO) {
                                loadFullGalleryImage(context, item.uri)
                            }
                        }
                        if (fullImage != null) {
                            Image(bitmap = fullImage!!.asImageBitmap(), contentDescription = item.displayName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp))
                        }
                    }
                    Text("✕", color = TextBright, fontSize = 20.sp, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape).clickable { selectedItem = null }.padding(horizontal = 11.dp, vertical = 6.dp))
                }
            }
        }
    }
}

@Composable
fun IzzyGalleryScreen(context: Context, onClose: () -> Unit) {
    val media = remember { queryIzzyGallery(context) }
    var selectedItem by remember { mutableStateOf<GalleryMedia?>(null) }
    Box(
        Modifier.fillMaxSize().background(BgBlack).systemBarsPadding()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var dx = 0f
                    var dy = 0f
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        dx += change.position.x - change.previousPosition.x
                        dy += change.position.y - change.previousPosition.y
                    } while (event.changes.any { it.pressed })
                    if (dx > 88.dp.toPx() && dx > kotlin.math.abs(dy) * 1.3f) onClose()
                }
            }
    ) {
        Column(Modifier.fillMaxSize().then(if (selectedItem != null) Modifier.blur(18.dp) else Modifier)) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text("gallery", color = TextBright, fontSize = 32.sp, fontWeight = FontWeight.Light)
                    Text("${media.size} PHOTOS & CLIPS", color = TextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text("CAMERA  ✕", color = NeonLime, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            if (media.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Your Izzy Cam photos and clips will appear here.", color = TextDim, fontSize = 13.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    itemsIndexed(
                        media,
                        key = { _, item -> item.uri.toString() },
                        span = { index, _ -> GridItemSpan(if (index % 5 == 0) 4 else 2) }
                    ) { index, item ->
                        val thumbnail by produceState<Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.IO) { loadGalleryThumbnail(context, item) }
                        }
                        val ratio = when {
                            index % 5 == 0 -> 1.55f
                            index % 3 == 1 -> 0.78f
                            else -> 1.08f
                        }
                        Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(CellSurface).clickable { selectedItem = item }, contentAlignment = Alignment.Center) {
                            if (thumbnail != null) {
                                Image(bitmap = thumbnail!!.asImageBitmap(), contentDescription = item.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Text("IZZY CAM", color = TextDim, fontSize = 10.sp)
                            }
                            if (item.mimeType.startsWith("video/")) {
                                Text("▶", color = Color.White, fontSize = 18.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }
        selectedItem?.let { item ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).clickable { selectedItem = null }, contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.78f).background(Color(0xFF09090A), RoundedCornerShape(12.dp)).clickable(enabled = false) { }, contentAlignment = Alignment.Center) {
                    if (item.mimeType.startsWith("video/")) {
                        GalleryVideoPlayer(context, item)
                    } else {
                        val fullImage by produceState<Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.IO) {
                                loadFullGalleryImage(context, item.uri)
                            }
                        }
                        if (fullImage != null) {
                            Image(bitmap = fullImage!!.asImageBitmap(), contentDescription = item.displayName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp))
                        }
                    }
                    Text("✕", color = TextBright, fontSize = 20.sp, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape).clickable { selectedItem = null }.padding(horizontal = 11.dp, vertical = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun GalleryVideoPlayer(context: Context, item: GalleryMedia) {
    val player = remember(item.uri) { VideoView(context) }
    DisposableEffect(player) {
        player.setVideoURI(item.uri)
        player.setOnPreparedListener { mediaPlayer ->
            mediaPlayer.isLooping = true
            player.start()
        }
        onDispose { player.stopPlayback() }
    }
    AndroidView(factory = { player }, modifier = Modifier.fillMaxSize())
}

