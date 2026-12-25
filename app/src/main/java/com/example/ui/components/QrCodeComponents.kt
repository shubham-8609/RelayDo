package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface as AndroidSurface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.RelayFormatters
import com.example.domain.model.TaskGroup
import com.example.ui.theme.LocalAppAppearance
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens
import com.example.ui.theme.activeMonoFontFamily
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

fun generateQrImageBitmap(
    content: String,
    sizePx: Int = 640
): ImageBitmap? {
    if (content.isBlank()) return null
    return runCatching {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                pixels[rowOffset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }.asImageBitmap()
    }.getOrNull()
}

private val QR_DECODE_HINTS = mapOf(
    DecodeHintType.TRY_HARDER to true,
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)
)

fun decodeQrFromYuvPlane(
    yData: ByteArray,
    width: Int,
    height: Int
): String? {
    val reader = QRCodeReader()
    val direct = runCatching {
        val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
        reader.decode(BinaryBitmap(HybridBinarizer(source)), QR_DECODE_HINTS).text
    }.getOrNull()
    if (!direct.isNullOrBlank()) return direct

    // Also try 90-degree rotated luminance buffer for tightly framed portrait camera captures
    return runCatching {
        val rotated = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                rotated[x * height + (height - 1 - y)] = yData[y * width + x]
            }
        }
        val source = PlanarYUVLuminanceSource(rotated, height, width, 0, 0, height, width, false)
        reader.decode(BinaryBitmap(HybridBinarizer(source)), QR_DECODE_HINTS).text
    }.getOrNull()
}

fun decodeQrFromBitmap(bitmap: Bitmap): String? = runCatching {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val source = RGBLuminanceSource(width, height, pixels)
    QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), QR_DECODE_HINTS).text
}.getOrNull()

private fun decodeQrFromUri(context: Context, uri: Uri): String? = runCatching {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, boundsOpts)
    }
    var sampleSize = 1
    while (boundsOpts.outWidth / sampleSize > 1280 || boundsOpts.outHeight / sampleSize > 1280) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bmp = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, decodeOpts)
    } ?: return null
    try {
        decodeQrFromBitmap(bmp)
    } finally {
        bmp.recycle()
    }
}.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamQrInviteSheet(
    group: TaskGroup,
    onDismiss: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    onShareGroup: () -> Unit
) {
    val context = LocalContext.current
    val appearance = LocalAppAppearance.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val qrPayload = group.inviteCode.trim().uppercase()
    val qrBitmap = remember(qrPayload, group.inviteRevoked) {
        if (!group.inviteRevoked && qrPayload.isNotBlank()) {
            generateQrImageBitmap(qrPayload)
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(
            topStart = appearance.sheetCornerRadius,
            topEnd = appearance.sheetCornerRadius
        )
    ) {
        ProvideRelayScaledDensity {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${group.groupType().label.uppercase()} QR INVITE",
                            style = RelayTypeTokens.SectionEyebrow,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    RelayIconBadge(
                        icon = Icons.Rounded.QrCode2,
                        tint = MaterialTheme.colorScheme.primary,
                        size = 42.dp,
                        iconSize = 22.dp,
                        circle = true
                    )
                }

                if (group.inviteRevoked || qrBitmap == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "This invite code is currently revoked. Generate a new code in Team Actions to activate QR invites again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 6.dp
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "QR code to join ${group.name}",
                            modifier = Modifier
                                .padding(16.dp)
                                .size(216.dp)
                                .testTag("team_qr_image")
                        )
                    }

                    // Prominent Team Code right underneath the QR code
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "TEAM CODE",
                                style = RelayTypeTokens.SectionEyebrow,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = group.inviteCode,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = activeMonoFontFamily(),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 4.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("team_qr_code_text")
                            )
                            Text(
                                text = "Enter this code or scan the QR badge in Join Team",
                                style = RelayTypeTokens.TabularCaption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RelayOutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("RelayDo Code", group.inviteCode))
                                onCopyFeedback("Copied code ${group.inviteCode}")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("team_qr_copy_code_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Code", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }

                        RelayPrimaryButton(
                            onClick = {
                                onShareGroup()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("team_qr_share_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Invite", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/**
 * Self-contained live Camera2 + ZXing QR Scanner modal with gallery fallback.
 * Captures frames asynchronously on a background thread and extracts RelayDo invite codes
 * without relying on Play Services external downloads.
 */
@SuppressLint("MissingPermission")
@Composable
fun QrCameraScannerDialog(
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onCodeDetected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var scannerError by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    val detectedOnce = remember { AtomicBoolean(false) }

    val captureController = remember { QrCamera2Controller() }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.Default) {
                    decodeQrFromUri(context, uri)
                }
                val code = decoded?.let { RelayFormatters.extractInviteCode(it) }.orEmpty()
                if (code.matches(Regex("^[A-Z0-9]{6,12}$"))) {
                    if (detectedOnce.compareAndSet(false, true)) {
                        onCodeDetected(decoded.orEmpty())
                    }
                } else {
                    scannerError = "No RelayDo team QR code found in the selected photo."
                }
            }
        }
    }

    var activeTextureView by remember { mutableStateOf<TextureView?>(null) }
    val latestOnCodeDetected by androidx.compose.runtime.rememberUpdatedState(onCodeDetected)

    fun startCameraPreview(view: TextureView, surface: SurfaceTexture, width: Int, height: Int) {
        captureController.startCamera(
            context = context,
            textureView = view,
            surfaceTexture = surface,
            viewWidth = width,
            viewHeight = height,
            onFlashAvailable = { hasFlashUnit = it },
            onError = { scannerError = it },
            onQrText = { raw ->
                val extracted = RelayFormatters.extractInviteCode(raw)
                if (extracted.matches(Regex("^[A-Z0-9]{6,12}$"))) {
                    if (detectedOnce.compareAndSet(false, true)) {
                        latestOnCodeDetected(raw)
                    }
                }
            }
        )
    }

    DisposableEffect(lifecycleOwner, hasCameraPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    captureController.closeCamera()
                    torchEnabled = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    val tv = activeTextureView
                    val st = tv?.surfaceTexture
                    if (hasCameraPermission && tv != null && st != null && tv.isAvailable) {
                        startCameraPreview(tv, st, tv.width, tv.height)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            captureController.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ProvideRelayScaledDensity(contentColor = Color.White) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0C10))
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                activeTextureView = this
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(
                                        surface: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) {
                                        startCameraPreview(this@apply, surface, width, height)
                                    }

                                    override fun onSurfaceTextureSizeChanged(
                                        surface: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) {
                                        captureController.configureTransform(this@apply, width, height)
                                    }

                                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                        captureController.closeCamera()
                                        if (activeTextureView === this@apply) activeTextureView = null
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Scanner Reticle & Animated Scan Beam
                    ScannerViewfinderOverlay(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.72f)
                            .widthIn(max = 280.dp)
                            .aspectRatio(1f)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RelayIconBadge(
                            icon = Icons.Rounded.QrCode2,
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            size = 64.dp,
                            iconSize = 32.dp,
                            circle = true
                        )
                        Text(
                            text = "Camera Access Needed",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Allow camera access to scan a team QR code, or pick a QR screenshot from your gallery.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        RelayPrimaryButton(onClick = onRequestCameraPermission) {
                            Text("Grant Camera Permission")
                        }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            android.net.Uri.fromParts("package", context.packageName, null)
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        ) {
                            Text("Open App Settings", color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                }

                // Top Bar Controls (Close + Flash)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                            .testTag("qr_scanner_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close scanner",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = "Scan Team QR",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )

                    if (hasCameraPermission && hasFlashUnit) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                captureController.setTorch(next)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                                contentDescription = if (torchEnabled) "Turn flash off" else "Turn flash on",
                                tint = Color.White
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }

                // Bottom Status & Photo Picker Fallback
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (scannerError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = scannerError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Surface(
                            color = Color.Black.copy(alpha = 0.56f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "Align a RelayDo QR code inside the frame",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        onClick = {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("qr_pick_from_gallery_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Choose QR from Gallery",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerViewfinderOverlay(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "qrBeam")
    val beamProgress by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beamY"
    )

    Canvas(modifier = modifier) {
        val cornerPx = 24.dp.toPx()
        val strokePx = 3.5.dp.toPx()
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawRoundRect(
            color = accent,
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = strokePx),
            alpha = 0.92f
        )
        val y = size.height * beamProgress
        drawLine(
            color = accent,
            start = Offset(16.dp.toPx(), y),
            end = Offset(size.width - 16.dp.toPx(), y),
            strokeWidth = 2.dp.toPx()
        )
    }
}

private class QrCamera2Controller {
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewBuilder: CaptureRequest.Builder? = null
    private var previewSurface: AndroidSurface? = null
    private var reusableYBytes: ByteArray = ByteArray(0)
    private var reusableRowBuf: ByteArray = ByteArray(0)
    private var previewSize: Size = Size(1280, 720)
    private var sensorOrientation: Int = 90
    private var lastAnalyzedAtMs: Long = 0L

    private fun ensureThread(): Handler {
        val existing = backgroundHandler
        if (existing != null) return existing
        val thread = HandlerThread("RelayDoQrCamera").apply { start() }
        backgroundThread = thread
        val handler = Handler(thread.looper)
        backgroundHandler = handler
        return handler
    }

    @SuppressLint("MissingPermission")
    fun startCamera(
        context: Context,
        textureView: TextureView,
        surfaceTexture: SurfaceTexture,
        viewWidth: Int,
        viewHeight: Int,
        onFlashAvailable: (Boolean) -> Unit,
        onError: (String) -> Unit,
        onQrText: (String) -> Unit
    ) {
        val handler = ensureThread()
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: run {
            onError("Camera service unavailable on this device.")
            return
        }

        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val chars = manager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: manager.cameraIdList.firstOrNull()

        if (cameraId == null) {
            onError("No camera found. Choose a QR image from your gallery below.")
            return
        }

        val chars = manager.getCameraCharacteristics(cameraId)
        onFlashAvailable(chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true)
        sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewCandidates = map?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
        previewSize = chooseOptimalSize(previewCandidates, 1280, 720)
        val yuvCandidates = map?.getOutputSizes(ImageFormat.YUV_420_888)?.toList().orEmpty()
        val analyzeSize = chooseOptimalSize(yuvCandidates, 960, 720)

        configureTransform(textureView, viewWidth, viewHeight)

        imageReader?.close()
        imageReader = ImageReader.newInstance(
            analyzeSize.width,
            analyzeSize.height,
            ImageFormat.YUV_420_888,
            2
        ).apply {
            setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val now = System.currentTimeMillis()
                    if (now - lastAnalyzedAtMs < 180L) return@setOnImageAvailableListener
                    lastAnalyzedAtMs = now
                    val plane = image.planes[0]
                    val w = image.width
                    val h = image.height
                    val rowStride = plane.rowStride
                    val pixelStride = plane.pixelStride
                    val buf = plane.buffer
                    val needed = w * h
                    if (reusableYBytes.size < needed) {
                        reusableYBytes = ByteArray(needed)
                    }
                    val yBytes = reusableYBytes
                    if (rowStride == w && pixelStride == 1 && buf.remaining() >= needed) {
                        buf.get(yBytes, 0, needed)
                    } else {
                        if (reusableRowBuf.size < rowStride) {
                            reusableRowBuf = ByteArray(rowStride)
                        }
                        val rowBuf = reusableRowBuf
                        val limit = buf.limit()
                        for (row in 0 until h) {
                            val rowStart = row * rowStride
                            if (rowStart >= limit) break
                            buf.position(rowStart)
                            val readLen = minOf(rowStride, limit - rowStart)
                            buf.get(rowBuf, 0, readLen)
                            val outOffset = row * w
                            if (pixelStride == 1) {
                                System.arraycopy(rowBuf, 0, yBytes, outOffset, minOf(w, readLen))
                            } else {
                                for (col in 0 until w) {
                                    val src = col * pixelStride
                                    yBytes[outOffset + col] = if (src < readLen) rowBuf[src] else 0
                                }
                            }
                        }
                    }
                    val decoded = decodeQrFromYuvPlane(yBytes, w, h)
                    if (!decoded.isNullOrBlank()) {
                        textureView.post { onQrText(decoded) }
                    }
                } finally {
                    image.close()
                }
            }, handler)
        }

        runCatching {
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(device: CameraDevice) {
                        cameraDevice = device
                        createSession(device, surfaceTexture, handler, onError)
                    }

                    override fun onDisconnected(device: CameraDevice) {
                        device.close()
                        cameraDevice = null
                    }

                    override fun onError(device: CameraDevice, error: Int) {
                        device.close()
                        cameraDevice = null
                        onError("Could not start camera preview (error $error). Pick a QR image from Gallery.")
                    }
                },
                handler
            )
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Failed to open camera")
        }
    }

    private fun createSession(
        device: CameraDevice,
        surfaceTexture: SurfaceTexture,
        handler: Handler,
        onError: (String) -> Unit
    ) {
        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        runCatching { previewSurface?.release() }
        val surface = AndroidSurface(surfaceTexture)
        previewSurface = surface
        val readerSurface = imageReader?.surface ?: return

        runCatching {
            val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(surface)
                addTarget(readerSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }
            previewBuilder = builder
            @Suppress("DEPRECATION")
            device.createCaptureSession(
                listOf(surface, readerSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(builder.build(), null, handler)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        onError("Unable to configure camera session.")
                    }
                },
                handler
            )
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Failed to start camera stream")
        }
    }

    fun setTorch(enabled: Boolean) {
        val session = captureSession ?: return
        val builder = previewBuilder ?: return
        val handler = backgroundHandler ?: return
        runCatching {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (enabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, handler)
        }
    }

    fun configureTransform(textureView: TextureView, viewWidth: Int, viewHeight: Int) {
        if (viewWidth <= 0 || viewHeight <= 0) return
        val matrix = Matrix()
        val viewRect = android.graphics.RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
        val rotatedW = if (sensorOrientation == 90 || sensorOrientation == 270) previewSize.height else previewSize.width
        val rotatedH = if (sensorOrientation == 90 || sensorOrientation == 270) previewSize.width else previewSize.height
        val bufferRect = android.graphics.RectF(0f, 0f, rotatedW.toFloat(), rotatedH.toFloat())
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()
        bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
        matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
        val scale = maxOf(
            viewHeight.toFloat() / rotatedH.coerceAtLeast(1),
            viewWidth.toFloat() / rotatedW.coerceAtLeast(1)
        )
        matrix.postScale(scale, scale, centerX, centerY)
        val rotationDegrees = ((textureView.display?.rotation ?: 0) * 90).toFloat()
        if (rotationDegrees != 0f) {
            matrix.postRotate(-rotationDegrees, centerX, centerY)
        }
        textureView.setTransform(matrix)
    }

    fun closeCamera() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { previewSurface?.release() }
        previewSurface = null
        previewBuilder = null
    }

    fun release() {
        closeCamera()
        runCatching { backgroundThread?.quitSafely() }
        backgroundThread = null
        backgroundHandler = null
    }

    private fun chooseOptimalSize(sizes: List<Size>, targetW: Int, targetH: Int): Size {
        if (sizes.isEmpty()) return Size(targetW, targetH)
        return sizes.minByOrNull { size ->
            abs(size.width - targetW) + abs(size.height - targetH) +
                if (size.width > 1920 || size.height > 1920) 5000 else 0
        } ?: Size(targetW, targetH)
    }
}
