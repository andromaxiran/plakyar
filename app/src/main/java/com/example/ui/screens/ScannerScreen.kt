package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.model.IranianPlate
import com.example.ui.components.IranianPlateView
import com.example.ui.theme.PelakYarThemeTokens
import com.example.vision.ParsedPlateCandidate
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
  liveCandidate: ParsedPlateCandidate?,
  isAnalyzingGallery: Boolean,
  watchlistCount: Int,
  todayTrafficCount: Int,
  onCameraFrame: (ImageProxy) -> Unit,
  onRequestCapture: () -> Unit,
  onLockLiveCandidate: () -> Unit,
  onGalleryImagePicked: (Uri) -> Unit,
  onOpenManualEntry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onGalleryImagePicked(uri)
      }
    }

  val launchGallery = {
    photoPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    if (hasCameraPermission) {
      CameraGuardScannerView(
        liveCandidate = liveCandidate,
        watchlistCount = watchlistCount,
        todayTrafficCount = todayTrafficCount,
        onCameraFrame = onCameraFrame,
        onRequestCapture = onRequestCapture,
        onLockLiveCandidate = onLockLiveCandidate,
        onPickFromGallery = launchGallery,
        onOpenManualEntry = onOpenManualEntry,
      )
    } else {
      CameraPermissionFallbackView(
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onOpenSettings = {
          val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.fromParts("package", context.packageName, null)
            }
          context.startActivity(intent)
        },
        onPickFromGallery = launchGallery,
        onOpenManualEntry = onOpenManualEntry,
      )
    }

    if (isAnalyzingGallery) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
              text = "در حال پردازش آفلاین تصویر...",
              style = MaterialTheme.typography.titleSmall,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CameraGuardScannerView(
  liveCandidate: ParsedPlateCandidate?,
  watchlistCount: Int,
  todayTrafficCount: Int,
  onCameraFrame: (ImageProxy) -> Unit,
  onRequestCapture: () -> Unit,
  onLockLiveCandidate: () -> Unit,
  onPickFromGallery: () -> Unit,
  onOpenManualEntry: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  val previewView = remember {
    PreviewView(context).apply {
      scaleType = PreviewView.ScaleType.FILL_CENTER
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    }
  }

  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var torchEnabled by remember { mutableStateOf(false) }
  var zoomRatio by remember { mutableFloatStateOf(1f) }
  var cameraError by remember { mutableStateOf<String?>(null) }

  DisposableEffect(lifecycleOwner) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    val mainExecutor = ContextCompat.getMainExecutor(context)

    cameraProviderFuture.addListener(
      {
        try {
          val cameraProvider = cameraProviderFuture.get()
          val preview =
            Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
          val analysisResolution =
            ResolutionSelector.Builder()
              .setResolutionStrategy(
                ResolutionStrategy(
                  android.util.Size(1280, 720),
                  ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                )
              )
              .build()
          val analysis =
            ImageAnalysis.Builder()
              .setResolutionSelector(analysisResolution)
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()
              .also { imageAnalysis ->
                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                  onCameraFrame(imageProxy)
                }
              }

          cameraProvider.unbindAll()
          boundCamera =
            cameraProvider.bindToLifecycle(
              lifecycleOwner,
              CameraSelector.DEFAULT_BACK_CAMERA,
              preview,
              analysis,
            )
          cameraError = null
        } catch (ex: Exception) {
          cameraError = "دوربین روی این دستگاه در دسترس نیست. از گالری یا ورود دستی استفاده کنید."
        }
      },
      mainExecutor,
    )

    onDispose {
      runCatching { cameraProviderFuture.get().unbindAll() }
      analysisExecutor.shutdown()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    if (cameraError == null) {
      AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = cameraError.orEmpty(),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }

    // Tactical Reticle Overlay with Cutout and Animated Cyan Beam
    PlateReticleOverlay(modifier = Modifier.fillMaxSize())

    // Top Guardhouse HUD Bar
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .align(Alignment.TopCenter),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Column {
            Text(
              text = stringResource(R.string.scanner_title),
              style = MaterialTheme.typography.labelLarge,
            )
            Text(
              text =
                "لیست: ${IranianPlate.toPersianDigits(watchlistCount.toString())} • امروز: ${IranianPlate.toPersianDigits(todayTrafficCount.toString())}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Zoom Toggle Chip (1x / 1.5x / 2x)
        Surface(
          onClick = {
            val nextZoom =
              when {
                zoomRatio < 1.3f -> 1.5f
                zoomRatio < 1.8f -> 2.0f
                else -> 1.0f
              }
            zoomRatio = nextZoom
            boundCamera?.cameraControl?.setZoomRatio(nextZoom)
          },
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
          modifier = Modifier.height(48.dp).testTag("zoom_toggle_button"),
        ) {
          Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "${IranianPlate.toPersianDigits(zoomRatio.toString().removeSuffix(".0"))}×",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        // Torch Button
        Surface(
          shape = RoundedCornerShape(14.dp),
          color =
            if (torchEnabled) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        ) {
          IconButton(
            onClick = {
              val next = !torchEnabled
              torchEnabled = next
              boundCamera?.cameraControl?.enableTorch(next)
            },
            modifier = Modifier.testTag("torch_toggle_button"),
          ) {
            Icon(
              imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
              contentDescription = stringResource(R.string.scanner_torch),
              tint =
                if (torchEnabled) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // Bottom Control Deck
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.BottomCenter)
          .padding(horizontal = 16.dp, vertical = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Live OCR Candidate Chip (if detected in real time)
      AnimatedVisibility(
        visible = liveCandidate != null,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        liveCandidate?.let { candidate ->
          Surface(
            onClick = onLockLiveCandidate,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            modifier =
              Modifier.widthIn(max = 420.dp)
                .border(
                  1.5.dp,
                  MaterialTheme.colorScheme.primary,
                  RoundedCornerShape(16.dp),
                )
                .testTag("live_candidate_chip"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "تشخیص زنده • لمس برای بررسی و ثبت",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              IranianPlateView(
                plate = candidate.plate,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }

      // Main Action Bar: Gallery | Capture | Manual Entry
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Gallery Pick Button (Zero-permission Photo Picker)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onPickFromGallery)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("gallery_scan_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = stringResource(R.string.scanner_gallery),
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.scanner_gallery),
              style = MaterialTheme.typography.labelSmall,
            )
          }

          // Primary Capture / Analyze Button
          Surface(
            onClick = onRequestCapture,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(68.dp).testTag("capture_plate_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.QrCodeScanner,
                contentDescription = stringResource(R.string.scanner_capture),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(30.dp),
              )
            }
          }

          // Quick Manual Entry Button
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenManualEntry)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("manual_entry_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Dialpad,
              contentDescription = stringResource(R.string.scanner_manual_entry),
              tint = PelakYarThemeTokens.colors.allowed,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "ورود دستی",
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PlateReticleOverlay(modifier: Modifier = Modifier) {
  val scanLineColor = MaterialTheme.colorScheme.primary
  val overlayScrim = MaterialTheme.colorScheme.background.copy(alpha = 0.56f)
  val transition = rememberInfiniteTransition(label = "scanBeam")
  val beamProgress by
    transition.animateFloat(
      initialValue = 0.1f,
      targetValue = 0.9f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1700, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "beamProgress",
    )

  BoxWithConstraints(modifier = modifier) {
    val guideWidth = maxWidth * 0.86f
    val guideHeight = guideWidth / 3.4f

    Canvas(
      modifier =
        Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
      drawRect(color = overlayScrim)

      val rectW = size.width * 0.86f
      val rectH = rectW / 3.4f
      val left = (size.width - rectW) / 2f
      val top = (size.height - rectH) / 2f - size.height * 0.04f
      val corner = 18.dp.toPx()

      drawRoundRect(
        color = Color.Transparent,
        topLeft = Offset(left, top),
        size = Size(rectW, rectH),
        cornerRadius = CornerRadius(corner, corner),
        blendMode = BlendMode.Clear,
      )

      // Corner brackets
      val stroke = 3.5.dp.toPx()
      val bracketLen = 24.dp.toPx()
      // Top-left
      drawLine(scanLineColor, Offset(left, top + bracketLen), Offset(left, top), stroke, StrokeCap.Round)
      drawLine(scanLineColor, Offset(left, top), Offset(left + bracketLen, top), stroke, StrokeCap.Round)
      // Top-right
      drawLine(scanLineColor, Offset(left + rectW - bracketLen, top), Offset(left + rectW, top), stroke, StrokeCap.Round)
      drawLine(scanLineColor, Offset(left + rectW, top), Offset(left + rectW, top + bracketLen), stroke, StrokeCap.Round)
      // Bottom-left
      drawLine(scanLineColor, Offset(left, top + rectH - bracketLen), Offset(left, top + rectH), stroke, StrokeCap.Round)
      drawLine(scanLineColor, Offset(left, top + rectH), Offset(left + bracketLen, top + rectH), stroke, StrokeCap.Round)
      // Bottom-right
      drawLine(scanLineColor, Offset(left + rectW - bracketLen, top + rectH), Offset(left + rectW, top + rectH), stroke, StrokeCap.Round)
      drawLine(scanLineColor, Offset(left + rectW, top + rectH - bracketLen), Offset(left + rectW, top + rectH), stroke, StrokeCap.Round)

      // Animated scan beam
      val beamY = top + rectH * beamProgress
      drawLine(
        color = scanLineColor.copy(alpha = 0.75f),
        start = Offset(left + 12.dp.toPx(), beamY),
        end = Offset(left + rectW - 12.dp.toPx(), beamY),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }

    // Hint label positioned cleanly above the reticle
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
      modifier =
        Modifier.align(Alignment.Center)
          .padding(bottom = guideHeight + 84.dp),
    ) {
      Text(
        text = stringResource(R.string.scanner_guide_hint),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
      )
    }
  }
}

@Composable
private fun CameraPermissionFallbackView(
  onRequestPermission: () -> Unit,
  onOpenSettings: () -> Unit,
  onPickFromGallery: () -> Unit,
  onOpenManualEntry: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxSize()
        .statusBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_guard_gate_1797738395595),
        contentDescription = "گیت نگهبانی هوشمند پلاک‌یار",
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
      )

      Text(
        text = stringResource(R.string.scanner_permission_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
      )

      Text(
        text = stringResource(R.string.scanner_permission_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Button(
        onClick = onRequestPermission,
        modifier =
          Modifier.fillMaxWidth().height(52.dp).testTag("grant_camera_permission_button"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(imageVector = Icons.Filled.CameraAlt, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.scanner_permission_grant),
          fontWeight = FontWeight.Bold,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = onPickFromGallery,
          modifier = Modifier.weight(1f).height(48.dp).testTag("fallback_gallery_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.PhotoLibrary,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.scanner_gallery))
        }

        FilledTonalButton(
          onClick = onOpenManualEntry,
          modifier = Modifier.weight(1f).height(48.dp).testTag("fallback_manual_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Dialpad,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("ورود دستی")
        }
      }

      OutlinedButton(
        onClick = onOpenSettings,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_settings_button"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Settings,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.scanner_permission_settings))
      }
    }
  }
}
