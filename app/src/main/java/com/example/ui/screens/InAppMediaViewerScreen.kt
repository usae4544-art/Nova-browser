package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.view.WindowManager
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.DownloadEntity
import com.example.downloads.NovaDownloadManager
import com.example.ui.components.GlassIconButton
import com.example.ui.components.consumeAllTouches
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale

enum class InAppViewerKind(val label: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGE("Image"),
    PDF("PDF"),
    HTML("Web Page"),
    TEXT("Document")
}

private val VIDEO_EXTENSIONS = setOf(
    "mp4", "m4v", "webm", "mkv", "mov", "3gp", "3g2", "avi", "flv", "f4v",
    "ts", "m3u8", "mpeg", "mpg", "ogv", "wmv", "vob"
)
private val AUDIO_EXTENSIONS = setOf(
    "mp3", "m4a", "m4b", "wav", "ogg", "oga", "flac", "aac", "opus", "amr", "wma", "mid", "midi"
)
private val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "ico"
)
private val HTML_EXTENSIONS = setOf("html", "htm", "xhtml")
private val TEXT_EXTENSIONS = setOf(
    "txt", "md", "markdown", "json", "xml", "csv", "tsv", "log", "ini", "conf",
    "yaml", "yml", "kt", "java", "py", "js", "mjs", "cjs", "ts", "tsx", "jsx",
    "css", "scss", "sql", "sh", "bash", "gradle", "kts", "properties", "srt", "vtt", "svg"
)

private val IMAGE_FTYP_BRANDS = setOf(
    "heic", "heix", "hevc", "hevx", "avif", "avis", "mif1", "msf1"
)
private val AUDIO_FTYP_BRANDS = setOf("m4a ", "m4b ", "m4p ")

internal fun sniffViewerKindFromHeader(header: ByteArray, length: Int): InAppViewerKind? {
    if (length < 12) return null
    fun ascii(start: Int, len: Int): String =
        String(header, start, len, Charsets.ISO_8859_1)

    val b0 = header[0].toInt() and 0xFF
    val b1 = header[1].toInt() and 0xFF
    val b2 = header[2].toInt() and 0xFF
    val b3 = header[3].toInt() and 0xFF

    // ISO BMFF container: distinguish HEIC/AVIF images & M4A audio from MP4/MOV/M4V/3GP videos!
    if (ascii(4, 4) == "ftyp") {
        val brand = ascii(8, 4).lowercase(Locale.ROOT)
        return when {
            brand in AUDIO_FTYP_BRANDS -> InAppViewerKind.AUDIO
            brand in IMAGE_FTYP_BRANDS -> InAppViewerKind.IMAGE
            else -> InAppViewerKind.VIDEO
        }
    }
    // Matroska / WebM
    if (b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3) return InAppViewerKind.VIDEO
    // FLV
    if (b0 == 0x46 && b1 == 0x4C && b2 == 0x56) return InAppViewerKind.VIDEO
    // AVI / WEBP / WAVE
    if (ascii(0, 4) == "RIFF" && ascii(8, 4) == "AVI ") return InAppViewerKind.VIDEO
    if (ascii(0, 4) == "RIFF" && ascii(8, 4) == "WAVE") return InAppViewerKind.AUDIO
    if (ascii(0, 4) == "RIFF" && ascii(8, 4) == "WEBP") return InAppViewerKind.IMAGE
    // PDF
    if (ascii(0, 4) == "%PDF") return InAppViewerKind.PDF
    // Images
    if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return InAppViewerKind.IMAGE
    if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return InAppViewerKind.IMAGE
    if (ascii(0, 4) == "GIF8") return InAppViewerKind.IMAGE
    // Audio
    if (ascii(0, 3) == "ID3" || (b0 == 0xFF && (b1 and 0xE0) == 0xE0)) return InAppViewerKind.AUDIO
    if (ascii(0, 4) == "fLaC" || ascii(0, 4) == "OggS") return InAppViewerKind.AUDIO
    return null
}

fun detectInAppViewerKind(item: DownloadEntity): InAppViewerKind? {
    val name = item.fileName.lowercase(Locale.ROOT)
    val ext = name.substringAfterLast('.', missingDelimiterValue = "")
    if (ext == "apk" || ext == "apks" || ext == "xapk") return null

    // Sniff magic bytes FIRST so mislabeled videos (.jpg/.webp or image/* MIME) ALWAYS open in the Video player!
    val file = File(item.filePath)
    if (file.exists() && file.isFile && file.length() >= 12L) {
        val header = ByteArray(16)
        val read = runCatching {
            FileInputStream(file).use { it.read(header) }
        }.getOrDefault(0)
        val sniffed = sniffViewerKindFromHeader(header, read)
        if (sniffed != null) return sniffed
    }

    val mime = (NovaDownloadManager.resolveMimeFromFileName(item.fileName) ?: item.mimeType)
        .lowercase(Locale.ROOT)
        .substringBefore(';')
        .trim()

    return when {
        ext in VIDEO_EXTENSIONS || mime.startsWith("video/") -> InAppViewerKind.VIDEO
        ext in AUDIO_EXTENSIONS || mime.startsWith("audio/") -> InAppViewerKind.AUDIO
        ext in IMAGE_EXTENSIONS || mime.startsWith("image/") -> InAppViewerKind.IMAGE
        ext == "pdf" || mime == "application/pdf" -> InAppViewerKind.PDF
        ext in HTML_EXTENSIONS || mime == "text/html" || mime == "application/xhtml+xml" -> InAppViewerKind.HTML
        ext in TEXT_EXTENSIONS ||
            mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml" ||
            mime == "application/javascript" -> InAppViewerKind.TEXT
        else -> null
    }
}

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

@Composable
fun InAppMediaViewerScreen(
    item: DownloadEntity,
    viewerKind: InAppViewerKind,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val file = remember(item.filePath) { File(item.filePath) }

    BackHandler(onBack = onClose)

    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07090D))
            .consumeAllTouches()
    ) {
        if (!file.exists()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CoralDanger,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "File not found on device",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onClose) {
                    Text("Go Back")
                }
            }
        } else {
            when (viewerKind) {
                InAppViewerKind.VIDEO -> InAppVideoPlayerContent(
                    item = item,
                    file = file,
                    activity = activity,
                    onClose = onClose,
                    onShare = onShare,
                    onOpenExternal = onOpenExternal
                )
                InAppViewerKind.AUDIO -> InAppAudioPlayerContent(
                    item = item,
                    file = file,
                    onClose = onClose,
                    onShare = onShare,
                    onOpenExternal = onOpenExternal
                )
                InAppViewerKind.IMAGE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        ViewerHeaderBar(
                            title = item.fileName,
                            subtitle = "Image · ${NovaDownloadManager.formatBytes(file.length())}",
                            onClose = onClose,
                            onShare = onShare,
                            onOpenExternal = onOpenExternal
                        )
                        InAppImageViewerContent(
                            file = file,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                }
                InAppViewerKind.PDF -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        InAppPdfViewerContent(
                            item = item,
                            file = file,
                            onClose = onClose,
                            onShare = onShare,
                            onOpenExternal = onOpenExternal
                        )
                    }
                }
                InAppViewerKind.HTML -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        ViewerHeaderBar(
                            title = item.fileName,
                            subtitle = "HTML · ${NovaDownloadManager.formatBytes(file.length())}",
                            onClose = onClose,
                            onShare = onShare,
                            onOpenExternal = onOpenExternal
                        )
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = true
                                    settings.allowContentAccess = false
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    loadUrl(Uri.fromFile(file).toString())
                                }
                            },
                            onRelease = { wv ->
                                wv.stopLoading()
                                wv.destroy()
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                }
                InAppViewerKind.TEXT -> {
                    InAppTextViewerContent(
                        item = item,
                        file = file,
                        context = context,
                        onClose = onClose,
                        onShare = onShare,
                        onOpenExternal = onOpenExternal,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerHeaderBar(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    extraAction: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.35f))
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = Color.White,
            onClick = onClose
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB6C2D4),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        extraAction?.invoke()
        GlassIconButton(
            icon = Icons.Rounded.Share,
            contentDescription = "Share",
            tint = Color.White,
            onClick = onShare,
            iconSize = 20.dp
        )
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Open in external app",
            tint = Color.White,
            onClick = onOpenExternal,
            iconSize = 20.dp
        )
    }
}

@Composable
private fun InAppVideoPlayerContent(
    item: DownloadEntity,
    file: File,
    activity: Activity?,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var fillZoom by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var speedIdx by remember { mutableIntStateOf(1) } // 1.0x
    var controlsVisible by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderVal by remember { mutableFloatStateOf(0f) }

    fun applySpeed(mp: MediaPlayer?, speed: Float) {
        if (mp != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params: PlaybackParams = mp.playbackParams
                params.speed = speed
                mp.playbackParams = params
            }
        }
    }

    LaunchedEffect(isPlaying, controlsVisible) {
        if (isPlaying) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (isPlaying && controlsVisible && isPrepared && playbackError == null) {
            delay(3600L)
            if (!isSeeking) controlsVisible = false
        }
    }

    LaunchedEffect(isPrepared, isPlaying, isSeeking) {
        while (isPrepared && playbackError == null) {
            val vv = videoViewRef
            if (vv != null && !isSeeking) {
                runCatching {
                    positionMs = vv.currentPosition.toLong().coerceAtLeast(0L)
                    if (durationMs <= 0L) durationMs = vv.duration.toLong().coerceAtLeast(0L)
                }
            }
            delay(if (isPlaying) 250L else 600L)
        }
    }

    DisposableEffect(file.absolutePath) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { controlsVisible = !controlsVisible }
    ) {
        AndroidView(
            factory = { ctx ->
                val frame = FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
                val vv = VideoView(ctx).apply {
                    setVideoPath(file.absolutePath)
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        isPrepared = true
                        playbackError = null
                        durationMs = mp.duration.toLong().coerceAtLeast(0L)
                        mp.isLooping = isLooping
                        mp.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                        applySpeed(mp, SPEED_OPTIONS[speedIdx])
                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        if (!isLooping) {
                            isPlaying = false
                            controlsVisible = true
                        }
                    }
                    setOnErrorListener { _, what, extra ->
                        playbackError = "This codec isn't supported by the system player (code $what/$extra)."
                        isPlaying = false
                        controlsVisible = true
                        true
                    }
                }
                videoViewRef = vv
                frame.addView(
                    vv,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                )
                frame
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = if (fillZoom) 1.32f else 1f
                    scaleX = s
                    scaleY = s
                }
        )

        if (!isPrepared && playbackError == null) {
            CircularProgressIndicator(
                color = glass.accentStart,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        val err = playbackError
        if (err != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xEE141820))
                    .border(1.dp, Color(0xFF2B3446), RoundedCornerShape(22.dp))
                    .padding(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CoralDanger,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onOpenExternal,
                    colors = ButtonDefaults.buttonColors(containerColor = glass.accentStart, contentColor = Color(0xFF041424)),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open in External Player")
                }
            }
        }

        // Top HUD
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ViewerHeaderBar(
                title = item.fileName,
                subtitle = "Playing inside Nova · ${NovaDownloadManager.formatBytes(file.length())}",
                onClose = onClose,
                onShare = onShare,
                onOpenExternal = onOpenExternal
            )
        }

        // Center Controls (-10s · Play/Pause · +10s)
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible && isPrepared && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .clickable {
                            val target = (positionMs - 10_000L).coerceAtLeast(0L)
                            videoViewRef?.seekTo(target.toInt())
                            positionMs = target
                        }
                ) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(glass.accentStart.copy(alpha = 0.90f))
                        .clickable {
                            val vv = videoViewRef ?: return@clickable
                            if (isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                applySpeed(mediaPlayerRef, SPEED_OPTIONS[speedIdx])
                                isPlaying = true
                            }
                        }
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .clickable {
                            val target = (positionMs + 10_000L).let { if (durationMs > 0L) it.coerceAtMost(durationMs) else it }
                            videoViewRef?.seekTo(target.toInt())
                            positionMs = target
                        }
                ) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }

        // Bottom Controls (SeekBar + Time + Speed/Mute/Loop/Zoom/Rotate)
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsVisible && isPrepared && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formatDurationMs(if (isSeeking) seekSliderVal.toLong() else positionMs),
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    Slider(
                        value = if (isSeeking) seekSliderVal else positionMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                        onValueChange = {
                            isSeeking = true
                            seekSliderVal = it
                        },
                        onValueChangeFinished = {
                            val target = seekSliderVal.toLong().coerceIn(0L, durationMs.coerceAtLeast(0L))
                            videoViewRef?.seekTo(target.toInt())
                            positionMs = target
                            isSeeking = false
                        },
                        valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = glass.accentStart,
                            activeTrackColor = glass.accentStart,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatDurationMs(durationMs),
                        fontSize = 11.sp,
                        color = Color(0xFFB6C2D4)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    speedIdx = (speedIdx + 1) % SPEED_OPTIONS.size
                                    applySpeed(mediaPlayerRef, SPEED_OPTIONS[speedIdx])
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${SPEED_OPTIONS[speedIdx]}×",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                        GlassIconButton(
                            icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Mute toggle",
                            tint = if (isMuted) CoralDanger else Color.White,
                            onClick = {
                                isMuted = !isMuted
                                mediaPlayerRef?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                            },
                            iconSize = 20.dp
                        )
                        GlassIconButton(
                            icon = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Loop toggle",
                            tint = if (isLooping) glass.accentStart else Color.White,
                            onClick = {
                                isLooping = !isLooping
                                mediaPlayerRef?.isLooping = isLooping
                            },
                            iconSize = 20.dp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(
                            icon = Icons.Rounded.AspectRatio,
                            contentDescription = "Toggle zoom",
                            tint = if (fillZoom) glass.accentStart else Color.White,
                            onClick = { fillZoom = !fillZoom },
                            iconSize = 20.dp
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotate screen",
                            tint = if (isLandscape) glass.accentStart else Color.White,
                            onClick = {
                                isLandscape = !isLandscape
                                activity?.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                            },
                            iconSize = 20.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InAppAudioPlayerContent(
    item: DownloadEntity,
    file: File,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var speedIdx by remember { mutableIntStateOf(1) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderVal by remember { mutableFloatStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(file.absolutePath) {
        val mp = MediaPlayer()
        playerRef = mp
        runCatching {
            mp.setDataSource(file.absolutePath)
            mp.setOnPreparedListener { ready ->
                durationMs = ready.duration.toLong().coerceAtLeast(0L)
                isPrepared = true
                ready.start()
                isPlaying = true
            }
            mp.setOnCompletionListener {
                if (!isLooping) isPlaying = false
            }
            mp.setOnErrorListener { _, what, extra ->
                errorMsg = "Unable to decode audio format (code $what/$extra)."
                isPlaying = false
                true
            }
            mp.prepareAsync()
        }.onFailure { err ->
            errorMsg = err.localizedMessage ?: "Failed to play audio file."
        }
        onDispose {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
            playerRef = null
        }
    }

    LaunchedEffect(isPrepared, isPlaying, isSeeking) {
        while (isPrepared && errorMsg == null) {
            val mp = playerRef
            if (mp != null && !isSeeking) {
                runCatching { positionMs = mp.currentPosition.toLong().coerceAtLeast(0L) }
            }
            delay(250L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E131D), Color(0xFF07090D))
                )
            )
    ) {
        ViewerHeaderBar(
            title = item.fileName,
            subtitle = "Audio Player · ${NovaDownloadManager.formatBytes(file.length())}",
            onClose = onClose,
            onShare = onShare,
            onOpenExternal = onOpenExternal
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(164.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                glass.accentStart.copy(alpha = 0.28f),
                                glass.accentEnd.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(listOf(glass.accentStart, glass.accentEnd)),
                        shape = RoundedCornerShape(36.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(72.dp)
                )
            }

            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = item.fileName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isPrepared) "Playing in Nova Browser" else errorMsg ?: "Loading audio...",
                style = MaterialTheme.typography.bodySmall,
                color = if (errorMsg != null) CoralDanger else Color(0xFF94A3B8),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (errorMsg != null) {
                Button(onClick = onOpenExternal, shape = RoundedCornerShape(50)) {
                    Text("Open in External Player")
                }
            } else {
                Slider(
                    value = if (isSeeking) seekSliderVal else positionMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                    onValueChange = {
                        isSeeking = true
                        seekSliderVal = it
                    },
                    onValueChangeFinished = {
                        val target = seekSliderVal.toLong().coerceIn(0L, durationMs.coerceAtLeast(0L))
                        playerRef?.seekTo(target.toInt())
                        positionMs = target
                        isSeeking = false
                    },
                    valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = glass.accentStart,
                        activeTrackColor = glass.accentStart,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(formatDurationMs(if (isSeeking) seekSliderVal.toLong() else positionMs), fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    Text(formatDurationMs(durationMs), fontSize = 11.sp, color = Color(0xFF94A3B8))
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.Replay10,
                        contentDescription = "Back 10s",
                        tint = Color.White,
                        onClick = {
                            val target = (positionMs - 10_000L).coerceAtLeast(0L)
                            playerRef?.seekTo(target.toInt())
                            positionMs = target
                        },
                        iconSize = 28.dp
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(glass.accentStart, glass.accentEnd)))
                            .clickable(enabled = isPrepared) {
                                val mp = playerRef ?: return@clickable
                                if (isPlaying) {
                                    mp.pause()
                                    isPlaying = false
                                } else {
                                    mp.start()
                                    isPlaying = true
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10s",
                        tint = Color.White,
                        onClick = {
                            val target = (positionMs + 10_000L).let { if (durationMs > 0L) it.coerceAtMost(durationMs) else it }
                            playerRef?.seekTo(target.toInt())
                            positionMs = target
                        },
                        iconSize = 28.dp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                speedIdx = (speedIdx + 1) % SPEED_OPTIONS.size
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    runCatching {
                                        playerRef?.let { mp ->
                                            val p = mp.playbackParams
                                            p.speed = SPEED_OPTIONS[speedIdx]
                                            mp.playbackParams = p
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("${SPEED_OPTIONS[speedIdx]}×", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    GlassIconButton(
                        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (isMuted) CoralDanger else Color.White,
                        onClick = {
                            isMuted = !isMuted
                            playerRef?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                        }
                    )
                    GlassIconButton(
                        icon = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Loop",
                        tint = if (isLooping) glass.accentStart else Color.White,
                        onClick = {
                            isLooping = !isLooping
                            playerRef?.isLooping = isLooping
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InAppImageViewerContent(
    file: File,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(file.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(file.absolutePath) { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(file.absolutePath) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(file)
                    ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                        val maxDim = maxOf(info.size.width, info.size.height)
                        if (maxDim > 2048) {
                            val ratio = 2048f / maxDim.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * ratio).toInt().coerceAtLeast(1),
                                (info.size.height * ratio).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
                    BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }.getOrNull()
        }
        bitmap = loaded
        failed = loaded == null
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(Color.Black)
            .pointerInput(file.absolutePath) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1.2f) {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    } else {
                        scale = 2.5f
                    }
                })
            }
            .pointerInput(file.absolutePath) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = (scale * zoom).coerceIn(1f, 5f)
                    scale = next
                    if (next > 1f) {
                        offsetX += pan.x
                        offsetY += pan.y
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            }
    ) {
        val bmp = bitmap
        when {
            bmp != null -> {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                )
            }
            failed -> Text("Unable to decode image", color = CoralDanger)
            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}

@Composable
private fun InAppPdfViewerContent(
    item: DownloadEntity,
    file: File,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val renderMutex = remember { Mutex() }
    val listState = rememberLazyListState()

    DisposableEffect(file.absolutePath) {
        runCatching {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdf = PdfRenderer(fd)
            pfd = fd
            renderer = pdf
            pageCount = pdf.pageCount
        }.onFailure { err ->
            errorMsg = err.localizedMessage ?: "Unable to open PDF"
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            renderer = null
            pfd = null
        }
    }

    val currentPage = (listState.firstVisibleItemIndex + 1).coerceAtLeast(1)

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0C0F15))) {
        ViewerHeaderBar(
            title = item.fileName,
            subtitle = if (pageCount > 0) "PDF · Page $currentPage / $pageCount" else "PDF Document",
            onClose = onClose,
            onShare = onShare,
            onOpenExternal = onOpenExternal
        )
        if (errorMsg != null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(errorMsg.orEmpty(), color = CoralDanger, textAlign = TextAlign.Center)
                    Button(onClick = onOpenExternal, shape = RoundedCornerShape(50)) {
                        Text("Open Externally")
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()
            ) {
                items(pageCount, key = { it }) { pageIndex ->
                    var pageBitmap by remember(pageIndex, renderer) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(pageIndex, renderer) {
                        val pdf = renderer ?: return@LaunchedEffect
                        val bmp = withContext(Dispatchers.IO) {
                            renderMutex.withLock {
                                runCatching {
                                    pdf.openPage(pageIndex).use { page ->
                                        val targetWidth = 1080
                                        val targetHeight = (page.height.toFloat() * targetWidth / page.width.toFloat()).toInt().coerceAtLeast(1)
                                        Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).also { out ->
                                            out.eraseColor(android.graphics.Color.WHITE)
                                            page.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        }
                                    }
                                }.getOrNull()
                            }
                        }
                        pageBitmap = bmp
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                    ) {
                        val bmp = pageBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page ${pageIndex + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxWidth().aspectRatio(0.707f)
                            ) {
                                CircularProgressIndicator(color = Color(0xFF2563EB))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InAppTextViewerContent(
    item: DownloadEntity,
    file: File,
    context: Context,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var content by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    var truncated by remember(file.absolutePath) { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        val maxBytes = 512 * 1024
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val len = file.length()
                val buf = ByteArray(len.coerceAtMost(maxBytes.toLong()).toInt())
                FileInputStream(file).use { it.read(buf) }
                Pair(String(buf, Charsets.UTF_8), len > maxBytes)
            }.getOrElse { err -> Pair("Unable to read file: ${err.localizedMessage}", false) }
        }
        content = result.first
        truncated = result.second
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0E1014))) {
        ViewerHeaderBar(
            title = item.fileName,
            subtitle = if (truncated) "Preview (first 512 KB) · ${NovaDownloadManager.formatBytes(file.length())}"
            else "Document · ${NovaDownloadManager.formatBytes(file.length())}",
            onClose = onClose,
            onShare = onShare,
            onOpenExternal = onOpenExternal,
            extraAction = {
                GlassIconButton(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy text",
                    tint = Color.White,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText(item.fileName, content.orEmpty()))
                        onShowMessage("Copied to clipboard")
                    },
                    iconSize = 19.dp
                )
            }
        )
        val txt = content
        if (txt == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                CircularProgressIndicator(color = MintSecure)
            }
        } else {
            Text(
                text = txt,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = Color(0xFFE2E8F0),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp)
            )
        }
    }
}
