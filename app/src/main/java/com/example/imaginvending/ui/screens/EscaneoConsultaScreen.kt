package com.example.imaginvending.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.example.imaginvending.data.model.AccentBlue
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage

// ============================================================================
// PANTALLA DE ESCANEO PARA CONSULTA DE ARTÍCULO
// ============================================================================
//
// Solo disponible para usuarios con rol "Administrador".
// Escanea un código de barras EAN para consultar la información completa
// del artículo en el catálogo de FactuSol (datos en caché).
//
// Al detectar un EAN centrado en el visor, llama a onCodigoEscaneado(ean).
// La lógica en AppNavigation busca el artículo en la caché y navega a
// DetallesProductoScreen con los datos reales.
// ============================================================================

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun EscaneoConsultaScreen(
    navController: NavController,
    /** Callback al detectar un EAN — el padre busca en caché y navega */
    onCodigoEscaneado: (ean: String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val perm = rememberPermissionState(android.Manifest.permission.CAMERA)
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }

    // Evita doble navegación por múltiples detecciones del mismo frame
    var estaNavegando by remember { mutableStateOf(false) }

    // Pedimos permiso de cámara al entrar
    LaunchedEffect(Unit) { perm.launchPermissionRequest() }

    Box(Modifier.fillMaxSize()) {

        // ── VISTA DE CÁMARA ───────────────────────────────────────────────────
        if (perm.status.isGranted) {
            AndroidView(factory = { ctx ->
                PreviewView(ctx).apply {
                    ProcessCameraProvider.getInstance(ctx).addListener({
                        val provider = ProcessCameraProvider.getInstance(ctx).get()

                        // Análisis frame por frame con ML Kit
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .apply {
                                setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (!estaNavegando && mediaImage != null) {
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage, imageProxy.imageInfo.rotationDegrees
                                        )
                                        BarcodeScanning.getClient().process(inputImage)
                                            .addOnSuccessListener { barcodes ->
                                                if (barcodes.isNotEmpty() && !estaNavegando) {
                                                    val barcode = barcodes[0]
                                                    val bounds = barcode.boundingBox
                                                    val rawEan = barcode.rawValue

                                                    if (bounds != null && rawEan != null) {
                                                        // Zona de detección estricta (35%-65%)
                                                        val imgW = mediaImage.width.toFloat()
                                                        val imgH = mediaImage.height.toFloat()
                                                        val cx = bounds.centerX().toFloat()
                                                        val cy = bounds.centerY().toFloat()
                                                        if (cx in (imgW * 0.35f)..(imgW * 0.65f) &&
                                                            cy in (imgH * 0.35f)..(imgH * 0.65f)
                                                        ) {
                                                            estaNavegando = true
                                                            // Feedback: vibración + beep
                                                            haptic.performHapticFeedback(
                                                                HapticFeedbackType.LongPress
                                                            )
                                                            toneGen.startTone(
                                                                ToneGenerator.TONE_PROP_BEEP, 150
                                                            )
                                                            // Notificamos al padre con el EAN real
                                                            onCodigoEscaneado(rawEan)
                                                        }
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener { imageProxy.close() }
                                    } else {
                                        imageProxy.close()
                                    }
                                }
                            }

                        // Vinculamos cámara al ciclo de vida
                        try {
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                Preview.Builder().build().apply { setSurfaceProvider(surfaceProvider) },
                                analysis
                            )
                        } catch (e: Exception) { e.printStackTrace() }

                    }, ContextCompat.getMainExecutor(ctx))
                }
            }, Modifier.fillMaxSize())
        }

        // ── OVERLAY OSCURO ────────────────────────────────────────────────────
        Box(Modifier.fillMaxSize().background(Color.Black.copy(0.4f)))

        // ── UI SUPERPUESTA ────────────────────────────────────────────────────
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(80.dp))

            Text(
                "Consultar artículo",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "Apunta la cámara al código de barras",
                color = Color.White.copy(0.6f),
                fontSize = 14.sp
            )

            Spacer(Modifier.height(120.dp))

            // Visor de escaneo
            Box(
                Modifier
                    .size(280.dp, 150.dp)
                    .border(2.dp, Color.White, RoundedCornerShape(12.dp))
            )

            Spacer(Modifier.weight(1f))

            // Botón de cancelar
            Button(
                onClick = { navController.popBackStack() },
                modifier = Modifier
                    .padding(bottom = 60.dp)
                    .height(60.dp)
                    .width(200.dp),
                colors = ButtonDefaults.buttonColors(Color.White.copy(0.2f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("CANCELAR", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Reset al salir para poder volver a escanear
    DisposableEffect(Unit) { onDispose { estaNavegando = false } }
}
