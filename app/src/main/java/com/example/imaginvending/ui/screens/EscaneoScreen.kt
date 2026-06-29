package com.example.imaginvending.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.example.imaginvending.data.model.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage

// ============================================================================
// PANTALLA DE ESCANEO CON CÁMARA
// ============================================================================
//
// Pantalla que utiliza la cámara del dispositivo y ML Kit para escanear
// códigos de barras EAN de productos.
//
// MODOS DE USO:
//   - isReposicion=true  → Reponer una máquina vending
//   - isReposicion=false → Registrar un pedido a proveedor
//
// FLUJO:
//   1. La cámara analiza cada frame buscando códigos EAN
//   2. Solo acepta el código si está centrado en el visor (zona 30%-70%)
//   3. Al detectar: beep + vibración → llama a onCodigoEscaneado(ean)
//   4. El padre navega a UnidadesScreen con el artículo buscado en caché
//   5. Al volver, el producto con cantidad se añade a 'lista'
//   6. Al pulsar FINALIZAR → llama a onFinalizar(username)
//      El padre ejecuta la escritura del albarán en FactuSol
//
// Si el artículo NO está en el catálogo (EAN no encontrado), se muestra
// un diálogo de "artículo no encontrado" y no se navega.
// ============================================================================

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun EscaneoScreen(
    navController: NavController,
    lista: MutableList<ProductoEscaneado>,
    titulo: String,
    isReposicion: Boolean,
    viewModel: com.example.imaginvending.viewmodel.VendingViewModel,
    /** Callback al detectar un código — el padre busca el artículo y navega */
    onCodigoEscaneado: (ean: String) -> Unit,
    /** Callback al pulsar FINALIZAR/GUARDAR — el padre escribe en FactuSol */
    onFinalizar: (username: String) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
    val perm = rememberPermissionState(android.Manifest.permission.CAMERA)

    // ── ESTADOS DE CONTROL ───────────────────────────────────────────────────
    var estaNavegando by remember { mutableStateOf(false) }     // Evita doble detección
    var isProcesando by remember { mutableStateOf(false) }      // Bloquea mientras se envía
    var showExitDialog by remember { mutableStateOf(false) }    // Confirmación al salir
    var showErrorMsg by remember { mutableStateOf("") }         // Error de red/servidor
    var showArticuloNoEncontrado by remember { mutableStateOf(false) } // EAN no en catálogo

    // Nombre del operario desde SharedPreferences
    val username = remember {
        context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE)
            .getString("username", "Operario") ?: "Operario"
    }

    // ── ESCUCHAMOS ERRORES desde el ViewModel (a través de SavedStateHandle) ─
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val errorMsg by savedStateHandle?.getStateFlow("errorMsg", "")
        ?.collectAsState() ?: remember { mutableStateOf("") }

    LaunchedEffect(errorMsg) {
        if (errorMsg.isNotEmpty()) {
            showErrorMsg = errorMsg
            isProcesando = false
            savedStateHandle?.set("errorMsg", "")
        }
    }

    // Pedimos permiso de cámara al entrar
    LaunchedEffect(Unit) { perm.launchPermissionRequest() }

    // Si hay productos, pedimos confirmación antes de salir
    BackHandler(enabled = lista.isNotEmpty()) { showExitDialog = true }

    // ── DIÁLOGOS ─────────────────────────────────────────────────────────────

    // Confirmar abandono de la operación
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("¿Abandonar?", fontWeight = FontWeight.Bold) },
            text = { Text("Tienes ${lista.size} producto(s) pendientes. Si sales, se perderán.") },
            confirmButton = {
                TextButton(onClick = {
                    lista.clear()
                    showExitDialog = false
                    navController.popBackStack()
                }) { Text("SALIR", color = ErrorRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text("CANCELAR") }
            }
        )
    }

    // Error de red/servidor
    if (showErrorMsg.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showErrorMsg = "" },
            title = { Text("Error", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = { Text(showErrorMsg) },
            confirmButton = {
                TextButton(onClick = { showErrorMsg = "" }) {
                    Text("ENTENDIDO", color = AccentBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Artículo no encontrado en el catálogo
    if (showArticuloNoEncontrado) {
        AlertDialog(
            onDismissRequest = {
                showArticuloNoEncontrado = false
                estaNavegando = false
            },
            title = { Text("Artículo no encontrado", fontWeight = FontWeight.Bold) },
            text = { Text("El código escaneado no existe en el catálogo de FactuSol.\n\nVerifica que el artículo está dado de alta en el sistema.") },
            confirmButton = {
                TextButton(onClick = {
                    showArticuloNoEncontrado = false
                    estaNavegando = false
                }) { Text("OK", color = AccentBlue, fontWeight = FontWeight.Bold) }
            }
        )
    }

    Box(Modifier.fillMaxSize()) {

        // ── VISTA DE CÁMARA ──────────────────────────────────────────────────
        if (perm.status.isGranted) {
            AndroidView(factory = { ctx ->
                PreviewView(ctx).apply {
                    ProcessCameraProvider.getInstance(ctx).addListener({
                        val provider = ProcessCameraProvider.getInstance(ctx).get()

                        // Análisis frame por frame con ML Kit Barcode Scanner
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .apply {
                                setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (!estaNavegando && mediaImage != null && !isProcesando) {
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
                                                        // Solo aceptamos EAN centrado (zona 30%-70%)
                                                        val imgW = mediaImage.width.toFloat()
                                                        val imgH = mediaImage.height.toFloat()
                                                        val cx = bounds.centerX().toFloat()
                                                        val cy = bounds.centerY().toFloat()

                                                        if (cx in (imgW * 0.3f)..(imgW * 0.7f) &&
                                                            cy in (imgH * 0.3f)..(imgH * 0.7f)
                                                        ) {
                                                            estaNavegando = true

                                                            // Verificamos que el artículo existe en catálogo
                                                            val articulo = viewModel.buscarPorEan(rawEan)
                                                            if (articulo != null) {
                                                                // Feedback: vibración + beep
                                                                haptic.performHapticFeedback(
                                                                    HapticFeedbackType.LongPress
                                                                )
                                                                toneGen.startTone(
                                                                    ToneGenerator.TONE_PROP_BEEP, 150
                                                                )
                                                                // Notificamos al padre para navegar
                                                                onCodigoEscaneado(rawEan)
                                                            } else {
                                                                // EAN no encontrado en catálogo
                                                                showArticuloNoEncontrado = true
                                                            }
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

        // ── OVERLAY OSCURO ───────────────────────────────────────────────────
        Box(Modifier.fillMaxSize().background(Color.Black.copy(0.3f)))

        // ── UI SUPERPUESTA ───────────────────────────────────────────────────
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(80.dp))

            // Título del modo actual
            Text(
                titulo,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 28.sp,
                fontWeight = FontWeight.Light
            )

            Spacer(Modifier.height(120.dp))

            // Visor de escaneo (rectángulo donde apuntar el código)
            Box(
                Modifier
                    .size(260.dp, 140.dp)
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            )

            // ── CONTADOR DE PRODUCTOS ────────────────────────────────────────
            if (lista.isNotEmpty()) {
                Spacer(Modifier.height(30.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (isReposicion) SuccessTeal else AccentBlue).copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(8.dp).background(
                                if (isReposicion) SuccessTeal else AccentBlue, CircleShape
                            )
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isReposicion) "Productos a reponer: ${lista.size}"
                            else "Productos a pedir: ${lista.size}",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // ── BOTONES INFERIORES ───────────────────────────────────────────
            Row(
                modifier = Modifier
                    .padding(horizontal = 30.dp, vertical = 40.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                // Botón principal: envía los datos al servidor
                Button(
                    onClick = {
                        isProcesando = true
                        onFinalizar(username)
                    },
                    modifier = Modifier.weight(1.2f).height(55.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isReposicion) Color.White else SuccessTeal
                    ),
                    enabled = lista.isNotEmpty() && !isProcesando,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isProcesando) {
                        CircularProgressIndicator(color = AccentBlue, modifier = Modifier.size(20.dp))
                    } else {
                        Text(
                            if (isReposicion) "FINALIZAR" else "GUARDAR",
                            color = if (isReposicion) Color.Black else Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Botón secundario: volver atrás
                Button(
                    onClick = {
                        if (lista.isNotEmpty()) showExitDialog = true
                        else navController.popBackStack()
                    },
                    modifier = Modifier.weight(0.8f).height(55.dp),
                    colors = ButtonDefaults.buttonColors(Color.White.copy(0.15f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("VOLVER", color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }

    // Al salir de la pantalla, reseteamos el flag para que el escáner
    // pueda detectar de nuevo al volver
    DisposableEffect(Unit) { onDispose { estaNavegando = false } }
}
