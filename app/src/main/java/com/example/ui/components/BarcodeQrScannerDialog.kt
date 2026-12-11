package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.BrandGoldBright
import com.example.ui.theme.BrandTealDeep
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class ScanTargetMode(
    val title: String,
    val subtitle: String,
    val badge: String,
    val manualHint: String
) {
    STB_BARCODE(
        title = "Scan STB Barcode / QR",
        subtitle = "Align the Set-Top Box sticker barcode inside the frame",
        badge = "STB SERIAL",
        manualHint = "Or paste / type STB number..."
    ),
    VIEWING_CARD(
        title = "Scan Viewing Card (VC)",
        subtitle = "Align the Smart Card / VC barcode inside the frame",
        badge = "VIEWING CARD",
        manualHint = "Or paste / type VC number..."
    ),
    UPI_PAYMENT_QR(
        title = "Scan UPI Payment QR",
        subtitle = "Point camera at any UPI QR code to extract payment details",
        badge = "UPI QR",
        manualHint = "Or paste UPI URI (upi://pay?pa=...)"
    )
}

@Composable
fun BarcodeQrScannerDialog(
    mode: ScanTargetMode,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var manualEntryVisible by remember { mutableStateOf(false) }
    var manualCode by remember { mutableStateOf("") }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF071112))
        ) {
            if (hasCameraPermission && cameraError == null) {
                CameraBarcodePreview(
                    mode = mode,
                    onCameraReady = { boundCamera = it },
                    onError = { cameraError = it },
                    onScanned = onResult
                )
                ScannerReticleOverlay(
                    isQrMode = mode == ScanTargetMode.UPI_PAYMENT_QR,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Permission denied or camera unavailable fallback
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BrandTealDeep.copy(alpha = 0.6f),
                        modifier = Modifier.size(76.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Camera unavailable",
                                tint = BrandGoldBright,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (!hasCameraPermission) "Camera Permission Needed" else "Camera Unavailable",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = cameraError
                            ?: "Allow camera access to scan Set-Top Box barcodes and UPI QR codes offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    if (!hasCameraPermission) {
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGoldBright, contentColor = Color(0xFF102022)),
                            modifier = Modifier.testTag("grant_camera_permission_button")
                        ) {
                            Text("Allow Camera", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Top Floating Controls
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
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .testTag("scanner_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close scanner",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = BrandTealDeep.copy(alpha = 0.9f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = BrandGoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mode.badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val next = !torchEnabled
                        torchEnabled = next
                        boundCamera?.cameraControl?.enableTorch(next)
                    },
                    enabled = boundCamera?.cameraInfo?.hasFlashUnit() == true,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        .testTag("scanner_torch_button")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Toggle flashlight",
                        tint = if (torchEnabled) BrandGoldBright else Color.White
                    )
                }
            }

            // Bottom Instructions & Quick Manual Fallback
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = Color(0xFF0E1D1F).copy(alpha = 0.96f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mode.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = mode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(12.dp))
                    if (manualEntryVisible || !hasCameraPermission || cameraError != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualCode,
                                onValueChange = { manualCode = it },
                                placeholder = { Text(mode.manualHint, color = Color.White.copy(alpha = 0.5f)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = BrandGoldBright,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("scanner_manual_input")
                            )
                            Button(
                                onClick = {
                                    if (manualCode.isNotBlank()) {
                                        onResult(manualCode.trim())
                                    }
                                },
                                enabled = manualCode.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandGoldBright,
                                    contentColor = Color(0xFF102022)
                                ),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("scanner_manual_apply_button")
                            ) {
                                Text("Use", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        TextButton(
                            onClick = { manualEntryVisible = true },
                            modifier = Modifier.testTag("scanner_toggle_manual_button")
                        ) {
                            Text(
                                text = "Enter / Paste Code Manually",
                                color = BrandGoldBright,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraBarcodePreview(
    mode: ScanTargetMode,
    onCameraReady: (Camera) -> Unit,
    onError: (String) -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val hasEmitted = remember { AtomicBoolean(false) }

    val barcodeScanner = remember(mode) {
        val optionsBuilder = BarcodeScannerOptions.Builder()
        if (mode == ScanTargetMode.UPI_PAYMENT_QR) {
            optionsBuilder.setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        } else {
            optionsBuilder.setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
        }
        BarcodeScanning.getClient(optionsBuilder.build())
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, mode) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && !hasEmitted.get()) {
                        val inputImage = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        barcodeScanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }
                                if (raw != null && hasEmitted.compareAndSet(false, true)) {
                                    mainExecutor.execute { onScanned(raw) }
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                onCameraReady(camera)
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Could not start camera preview")
            }
        }, mainExecutor)

        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ScannerReticleOverlay(
    isQrMode: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "scanline")
    val lineProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lineY"
    )

    Canvas(modifier = modifier) {
        val boxWidth = if (isQrMode) size.width * 0.68f else size.width * 0.84f
        val boxHeight = if (isQrMode) boxWidth else boxWidth * 0.52f
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f - 48.dp.toPx()

        // Dimmed backdrop outside reticle
        val scrim = Color.Black.copy(alpha = 0.52f)
        drawRect(scrim, topLeft = Offset.Zero, size = Size(size.width, top))
        drawRect(scrim, topLeft = Offset(0f, top + boxHeight), size = Size(size.width, size.height - (top + boxHeight)))
        drawRect(scrim, topLeft = Offset(0f, top), size = Size(left, boxHeight))
        drawRect(scrim, topLeft = Offset(left + boxWidth, top), size = Size(size.width - (left + boxWidth), boxHeight))

        // Reticle border
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(left, top),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx())
        )

        // Bright saffron corner brackets
        val cornerLen = 28.dp.toPx()
        val stroke = 4.dp.toPx()
        val gold = BrandGoldBright
        // Top-left
        drawLine(gold, Offset(left, top + cornerLen), Offset(left, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(gold, Offset(left, top), Offset(left + cornerLen, top), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-right
        drawLine(gold, Offset(left + boxWidth - cornerLen, top), Offset(left + boxWidth, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(gold, Offset(left + boxWidth, top), Offset(left + boxWidth, top + cornerLen), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-left
        drawLine(gold, Offset(left, top + boxHeight - cornerLen), Offset(left, top + boxHeight), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(gold, Offset(left, top + boxHeight), Offset(left + cornerLen, top + boxHeight), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-right
        drawLine(gold, Offset(left + boxWidth - cornerLen, top + boxHeight), Offset(left + boxWidth, top + boxHeight), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(gold, Offset(left + boxWidth, top + boxHeight), Offset(left + boxWidth, top + boxHeight - cornerLen), strokeWidth = stroke, cap = StrokeCap.Round)

        // Animated laser line
        val scanY = top + 12.dp.toPx() + (boxHeight - 24.dp.toPx()) * lineProgress
        drawLine(
            color = BrandGoldBright.copy(alpha = 0.9f),
            start = Offset(left + 12.dp.toPx(), scanY),
            end = Offset(left + boxWidth - 12.dp.toPx(), scanY),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
