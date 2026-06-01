package com.example.imaginvending.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.imaginvending.R
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.gson.annotations.SerializedName
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import java.io.IOException
import java.util.*

// --- CONFIGURACIÓN VISUAL ---
val AccentBlue = Color(0xFF004A77)
val ErrorRed = Color(0xFFF26E6E)
val SuccessTeal = Color(0xFF005662)

// ====================================================================
// --- MODELOS DE DATOS (ADAPTADOS A FACTUSOL) ---
// ====================================================================

data class UserCredentials(
    val username: String,
    val password: String,
    val rol: String
)

data class LoginRequestFactusol(
    @SerializedName("codigo") val codigoFabricante: String,
    @SerializedName("cliente") val codigoCliente: String,
    @SerializedName("baseDatos") val baseDatos: String,
    @SerializedName("usuario") val usuario: String,
    @SerializedName("password") val contrasena: String
)

data class TokenResponseFactusol(
    @SerializedName("resultado") val token: String
)

data class DatosProducto(
    @SerializedName("CODART") val codigo: String,
    @SerializedName("DESART") val nombre: String,
    @SerializedName("EANART") val codigoBarras: String?,
    @SerializedName("FAMART") val detalle: String?
)

data class LineaPedidoFactusol(
    @SerializedName("ARTLFA") val codigoArticulo: String,
    @SerializedName("CANLFA") val cantidad: Int
)

data class PedidoFactusol(
    @SerializedName("CCOLFA") val observaciones: String,
    @SerializedName("Lineas") val lineas: List<LineaPedidoFactusol>
)

data class ProductoEscaneado(val codigo: String, val nombre: String, val cantidad: Int)
data class OperacionHistorial(val id: String, val tipo: String, val fecha: String, val trabajador: String, val detalleEtiqueta: String, val detalleValor: String)
data class Maquina(val id: String, val nombre: String, val ubicacion: String)

// ====================================================================
// --- ZONA DE CONEXIÓN API FACTUSOL (NUBE) ---
// ====================================================================

interface FactuSolApi {
    @POST("api/login")
    suspend fun autenticarApp(@Body request: LoginRequestFactusol): TokenResponseFactusol

    @GET("api/Articulos")
    suspend fun getArticulos(@Header("Authorization") token: String): List<DatosProducto>

    @POST("api/PedidosClientes")
    suspend fun enviarPedido(
        @Header("Authorization") token: String,
        @Body pedido: PedidoFactusol
    )
}

object RetrofitClient {
    private const val BASE_URL = "https://api.sdelsol.com/"

    val api: FactuSolApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FactuSolApi::class.java)
    }
}

// ====================================================================
// --- VIEWMODEL (Controlador de Datos Reales) ---
// ====================================================================
class VendingViewModel : ViewModel() {
    var catalogoProductos = mutableStateListOf<DatosProducto>()
        private set
    var listaMaquinas = mutableStateListOf<Maquina>()
        private set
    var historial = mutableStateListOf<OperacionHistorial>()
        private set

    private var authToken: String = ""

    // NUEVO: Lista de credenciales de acceso permitidas
    private val allowedUsers = listOf(
        UserCredentials("Admin", "1234", "Administrador"),
        UserCredentials("Jose", "jose11", "Operador"),
        UserCredentials("Jorge", "jorge11", "Operador")
    )

    init {
        // Añadimos máquinas de ejemplo para poder probar la UI y no quedarnos bloqueados
        listaMaquinas.addAll(listOf(
            Maquina("1", "Máquina Central", "Hall Principal"),
            Maquina("2", "Máquina Planta 1", "Zona Descanso"),
            Maquina("3", "Vending Exterior", "Entrada Parking")
        ))

        // Añadimos historial de ejemplo
        historial.addAll(listOf(
            OperacionHistorial("1", "Reposición", "20/05/2026", "Admin", "Máquina", "Central"),
            OperacionHistorial("2", "Pedido", "19/05/2026", "Jose", "Artículos", "12")
        ))
    }

    fun loginYDescargarDatos(user: String, pass: String, onSuccess: (String, String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                // 1. Validamos primero contra los usuarios locales
                val validUser = allowedUsers.find { it.username.equals(user.trim(), ignoreCase = true) && it.password == pass.trim() }

                if (validUser != null) {
                    try {
                        // 2. Si el usuario existe, intentamos conectar a Factusol
                        val credenciales = LoginRequestFactusol(
                            codigoFabricante = "1691",
                            codigoCliente = "86680",
                            baseDatos = "FSOL",
                            usuario = "86680",
                            contrasena = "120556"
                        )

                        val responseToken = RetrofitClient.api.autenticarApp(credenciales)
                        authToken = "Bearer ${responseToken.token}"

                        val articulos = RetrofitClient.api.getArticulos(authToken)
                        catalogoProductos.clear()
                        catalogoProductos.addAll(articulos)
                    } catch (e: Exception) {
                        // Si falla Factusol (ej. sin internet), no bloqueamos el acceso
                        // a la aplicación ya que el usuario local es correcto.
                    }

                    // 3. Todo ha ido bien, dejamos entrar al operario
                    onSuccess(validUser.username, validUser.rol)
                } else {
                    onError("Usuario o contraseña incorrectos.")
                }

            } catch (e: Exception) {
                onError("Error inesperado al validar credenciales.")
            }
        }
    }

    fun enviarReposicion(lista: List<ProductoEscaneado>, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val lineasFactusol = lista.map { LineaPedidoFactusol(it.codigo, it.cantidad) }
                val pedidoAEnviar = PedidoFactusol("Reposición desde App Móvil Vending", lineasFactusol)

                // TODO: Descomentar para enviar realmente a la API
                // RetrofitClient.api.enviarPedido(authToken, pedidoAEnviar)

                delay(800) // Simulación de carga
                onSuccess()

            } catch (e: IOException) {
                onError("No hay conexión a internet.\nMuévete a una zona con cobertura e inténtalo de nuevo. Tus escaneos NO se han perdido.")
            } catch (e: Exception) {
                onError("Error de servidor. No se pudo guardar la operación en FactuSol.")
            }
        }
    }
}

// ====================================================================
// --- NAVEGACIÓN Y COMPONENTES UI RESTANTES ---
// ====================================================================

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun NavController.navigateSafe(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
        navigate(route) { launchSingleTop = true; restoreState = true }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("vending_prefs", Context.MODE_PRIVATE)
        val savedUser = prefs.getString("username", null)
        val savedRol = prefs.getString("rol", null)
        val savedTheme = prefs.getBoolean("is_dark_mode", false)

        setContent {
            var isDarkMode by remember { mutableStateOf(savedTheme) }
            val colorScheme = if (isDarkMode) darkColorScheme(primary = Color(0xFF90CAF9), background = Color(0xFF121212), surface = Color(0xFF1E1E1E), onSurface = Color.White, onBackground = Color.White)
            else lightColorScheme(primary = AccentBlue, background = Color.White, surface = Color(0xFFF7F7F7), onSurface = Color.Black, onBackground = Color.Black)

            MaterialTheme(colorScheme = colorScheme) {
                AppNavigation(isDarkMode, savedUser, savedRol) { newTheme ->
                    isDarkMode = newTheme
                    prefs.edit().putBoolean("is_dark_mode", newTheme).apply()
                }
            }
        }
    }
}

@Composable
fun AppNavigation(isDarkMode: Boolean, savedUser: String?, savedRol: String?, onThemeChange: (Boolean) -> Unit) {
    val navController = rememberNavController()
    val viewModel: VendingViewModel = viewModel()

    val listaReposicion = remember { mutableStateListOf<ProductoEscaneado>() }
    val listaPedidos = remember { mutableStateListOf<ProductoEscaneado>() }
    var listaEnUso by remember { mutableStateOf("reposicion") }

    val startDest = if (savedUser != null && savedRol != null) "menu/$savedUser/$savedRol" else "login"

    NavHost(navController = navController, startDestination = startDest) {
        composable("login") { LoginScreen(navController, viewModel) }
        composable("login_error") { ErrorLoginScreen(navController) }
        composable("menu/{username}/{rol}") { backStackEntry ->
            val u = backStackEntry.arguments?.getString("username") ?: ""
            val r = backStackEntry.arguments?.getString("rol") ?: ""
            MenuPrincipal(navController, u, r, isDarkMode, onThemeChange)
        }

        composable("reponer") {
            listaEnUso = "reposicion"
            navController.navigate("seleccion_maquina")
        }

        composable("escaneo_reponer") {
            EscaneoScreen(navController, listaReposicion, "Reponiendo máquina...", true, viewModel)
        }

        composable("registrar_pedido") {
            listaEnUso = "pedido"
            EscaneoScreen(navController, listaPedidos, "Registrar Pedido", false, viewModel)
        }

        composable("unidades/{codigoBarra}") { backStackEntry ->
            // IGNORAMOS EL CÓDIGO REAL PARA FORZAR LA PRUEBA PEPSI
            // val codigo = backStackEntry.arguments?.getString("codigoBarra") ?: ""
            val esReposicion = (listaEnUso == "reposicion")
            val listaDestino = if (esReposicion) listaReposicion else listaPedidos

            // --- MOCK: CREAMOS EL OBJETO DE PRUEBA PEPSI 500 ML ---
            val productoInfo = DatosProducto(
                codigo = "TEST-PEPSI",
                nombre = "Pepsi 500 ml",
                codigoBarras = "0000000000",
                detalle = "Refresco Botella"
            )

            UnidadesScreen(navController, listaDestino, productoInfo, esReposicion)
        }

        composable("seleccion_maquina") {
            SeleccionMaquinaScreen(navController, listaReposicion, viewModel)
        }

        composable("exito") { ExitoScreen(navController) }
        composable("perfil/{username}/{rol}") { backStackEntry ->
            val u = backStackEntry.arguments?.getString("username") ?: ""
            val r = backStackEntry.arguments?.getString("rol") ?: ""
            PerfilScreen(navController, u, r)
        }
        composable("historial/{username}/{rol}") { backStackEntry ->
            val u = backStackEntry.arguments?.getString("username") ?: ""
            val r = backStackEntry.arguments?.getString("rol") ?: ""
            HistorialScreen(navController, u, r, viewModel)
        }
        composable("escaneo_consulta") { EscaneoConsultaScreen(navController) }
        composable("detalles_producto") { DetallesProductoScreen(navController) }
    }
}

// --- PANTALLAS ---

@Composable
fun LoginScreen(navController: NavController, viewModel: VendingViewModel) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painter = painterResource(id = R.drawable.logo_empresa), contentDescription = null, modifier = Modifier.size(120.dp).padding(bottom = 16.dp), contentScale = ContentScale.Fit)
        Text("ImagineVending", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(40.dp))
        CustomInputLight("Usuario", user, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })) { user = it }
        Spacer(modifier = Modifier.height(15.dp))
        CustomInputLight("Contraseña", pass, isPass = true, passVisible = passVisible, onTogglePass = { passVisible = !passVisible }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })) { pass = it }
        Spacer(modifier = Modifier.height(40.dp))

        Button(onClick = {
            isLoading = true
            viewModel.loginYDescargarDatos(user, pass,
                onSuccess = { u, r ->
                    isLoading = false
                    context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE).edit().putString("username", u).putString("rol", r).apply()
                    navController.navigate("menu/$u/$r") { popUpTo("login") { inclusive = true } }
                },
                onError = { _ ->
                    isLoading = false
                    navController.navigate("login_error")
                }
            )
        }, modifier = Modifier.fillMaxWidth().height(55.dp), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue), shape = RoundedCornerShape(4.dp)) {
            if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            else Text("ENTRAR", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ErrorLoginScreen(navController: NavController) {
    Column(modifier = Modifier.fillMaxSize().background(Color.White).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp).background(ErrorRed.copy(alpha = 0.1f), CircleShape)) {
            Icon(Icons.Default.Close, null, modifier = Modifier.size(90.dp), tint = ErrorRed)
        }
        Spacer(Modifier.height(40.dp))
        Text("Acceso Denegado", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2D3142))
        Spacer(Modifier.height(60.dp))
        Button(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = ErrorRed), shape = RoundedCornerShape(16.dp)) {
            Text("REINTENTAR", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MenuPrincipal(navController: NavController, username: String, rol: String, isDarkMode: Boolean, onThemeChange: (Boolean) -> Unit) {
    var showExitDialog by remember { mutableStateOf(false) }
    val activity = LocalContext.current.findActivity()
    BackHandler { showExitDialog = true }

    if (showExitDialog) {
        AlertDialog(onDismissRequest = { showExitDialog = false }, title = { Text("¿Salir?") }, text = { Text("Se cerrará la aplicación.") }, confirmButton = { TextButton(onClick = { activity?.finish() }) { Text("SALIR", color = ErrorRed) } }, dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("CANCELAR") } })
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(horizontal = 24.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = { onThemeChange(!isDarkMode) }, modifier = Modifier.size(32.dp)) {
                Icon(imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode, tint = MaterialTheme.colorScheme.primary, contentDescription = null)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.align(Alignment.CenterStart).padding(end = 80.dp)) {
                Text("PANEL DE CONTROL", color = MaterialTheme.colorScheme.onBackground, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("Bienvenido/a, $username", color = MaterialTheme.colorScheme.primary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(rol, color = Color.Gray, fontSize = 12.sp)
            }
            Image(painter = painterResource(id = R.drawable.logo_empresa), contentDescription = null, modifier = Modifier.size(60.dp).align(Alignment.CenterEnd))
        }
        Spacer(modifier = Modifier.height(40.dp))
        Text("OPERACIONES", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MenuBlockLight(Icons.Default.Build, "REPONER MÁQUINA", "Inventario") {
                navController.navigateSafe("seleccion_maquina")
            }
            MenuBlockLight(Icons.Default.ShoppingCart, "REGISTRAR PEDIDO", "Stock BBDD") {
                navController.navigateSafe("registrar_pedido")
            }
            if (rol == "Administrador") {
                MenuBlockLight(Icons.Default.Inventory, "CONSULTAR ARTÍCULO", "Stock y Precios") {
                    navController.navigateSafe("escaneo_consulta")
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 30.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BottomRectButtonLight(Icons.Default.Restore, "HISTORIAL", Modifier.weight(1f)) { navController.navigateSafe("historial/$username/$rol") }
            BottomRectButtonLight(Icons.Default.AccountBox, "PERFIL", Modifier.weight(1f)) { navController.navigateSafe("perfil/$username/$rol") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialScreen(navController: NavController, username: String, rol: String, viewModel: VendingViewModel) {
    var queryText by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf("") }
    val context = LocalContext.current

    val historialFiltrado = (if (rol == "Administrador") viewModel.historial else viewModel.historial.filter { it.trabajador == username })
        .filter {
            val matchesText = it.tipo.contains(queryText, true) || it.trabajador.contains(queryText, true)
            val matchesDate = if (selectedDate.isEmpty()) true else it.fecha == selectedDate
            matchesText && matchesDate
        }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Box(modifier = Modifier.fillMaxWidth().background(AccentBlue.copy(alpha = 0.05f)).padding(horizontal = 24.dp, vertical = 20.dp)) {
            Column {
                Text("HISTORIAL DE ACTIVIDAD", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentBlue, letterSpacing = 1.5.sp)
                Text("Operaciones", fontSize = 32.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(
                onClick = {
                    val cal = Calendar.getInstance()
                    android.app.DatePickerDialog(context, { _, y, m, d ->
                        selectedDate = String.format(Locale.getDefault(), "%02d/%02d/%d", d, m + 1, y)
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.size(54.dp), shape = RoundedCornerShape(12.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = if(selectedDate.isEmpty()) AccentBlue else SuccessTeal)
            ) { Icon(Icons.Default.DateRange, contentDescription = null, tint = Color.White) }

            Spacer(Modifier.width(12.dp))

            OutlinedTextField(
                value = queryText, onValueChange = { queryText = it }, placeholder = { Text("Buscar...", fontSize = 14.sp) }, leadingIcon = { Icon(Icons.Default.Search, null, tint = AccentBlue) },
                modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), singleLine = true,
                colors = TextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedIndicatorColor = Color.Gray.copy(0.2f))
            )
        }

        if (selectedDate.isNotEmpty()) {
            Surface(modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp), color = SuccessTeal.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FilterAlt, null, modifier = Modifier.size(14.dp), tint = SuccessTeal)
                    Text(" Viendo solo el: $selectedDate", fontSize = 12.sp, color = SuccessTeal, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp).clickable { selectedDate = "" }, tint = ErrorRed)
                }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (historialFiltrado.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        Text("No hay datos para mostrar", color = Color.Gray, fontSize = 16.sp)
                    }
                }
            } else {
                items(historialFiltrado) { op ->
                    val colorBase = if(op.tipo.contains("Repo")) SuccessTeal else AccentBlue
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colorBase.copy(alpha = 0.03f)), border = BorderStroke(1.dp, colorBase.copy(alpha = 0.1f))) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(48.dp).background(colorBase.copy(alpha = 0.1f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Icon(if(op.tipo.contains("Repo")) Icons.Default.Refresh else Icons.Default.Inventory, null, tint = colorBase)
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(op.tipo, fontWeight = FontWeight.ExtraBold, color = colorBase, fontSize = 14.sp)
                                Text(op.trabajador, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${op.detalleEtiqueta}: ${op.detalleValor}", fontSize = 12.sp, color = Color.Gray)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(op.fecha, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Box(Modifier.size(8.dp).background(colorBase, CircleShape))
                            }
                        }
                    }
                }
            }
        }

        Button(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth().padding(24.dp).height(56.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)) {
            Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("VOLVER AL PANEL", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun EscaneoScreen(navController: NavController, lista: MutableList<ProductoEscaneado>, titulo: String, isReposicion: Boolean, viewModel: VendingViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
    val perm = rememberPermissionState(android.Manifest.permission.CAMERA)

    var estaNavegando by remember { mutableStateOf(false) }
    var isProcesando by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    var mostrarErrorConexion by remember { mutableStateOf(false) }
    var mensajeErrorConexion by remember { mutableStateOf("") }

    BackHandler(enabled = lista.isNotEmpty()) { showExitDialog = true }

    if (showExitDialog) {
        AlertDialog(onDismissRequest = { showExitDialog = false }, title = { Text("¿Abandonar escaneo?", fontWeight = FontWeight.Bold) }, text = { Text("Tienes ${lista.size} productos pendientes. Si sales ahora, se perderán estos datos.") }, confirmButton = { TextButton(onClick = { lista.clear(); showExitDialog = false; navController.popBackStack() }) { Text("SALIR", color = ErrorRed, fontWeight = FontWeight.Bold) } }, dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("CANCELAR") } })
    }

    if (mostrarErrorConexion) {
        AlertDialog(
            onDismissRequest = { mostrarErrorConexion = false },
            title = { Text("Aviso de Red", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = { Text(mensajeErrorConexion) },
            confirmButton = { TextButton(onClick = { mostrarErrorConexion = false }) { Text("ENTENDIDO", color = AccentBlue, fontWeight = FontWeight.Bold) } }
        )
    }

    LaunchedEffect(Unit) { perm.launchPermissionRequest() }

    Box(Modifier.fillMaxSize()) {
        if (perm.status.isGranted) {
            AndroidView(factory = { ctx ->
                PreviewView(ctx).apply {
                    ProcessCameraProvider.getInstance(ctx).addListener({
                        val provider = ProcessCameraProvider.getInstance(ctx).get()
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().apply {
                            setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (!estaNavegando && mediaImage != null && !isProcesando) {
                                    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                    BarcodeScanning.getClient().process(inputImage)
                                        .addOnSuccessListener { barcodes ->
                                            if (barcodes.isNotEmpty() && !estaNavegando) {
                                                val barcode = barcodes[0]
                                                val bounds = barcode.boundingBox
                                                if (bounds != null) {
                                                    val imgW = mediaImage.width.toFloat(); val imgH = mediaImage.height.toFloat()
                                                    if (bounds.centerX().toFloat() in (imgW * 0.3f)..(imgW * 0.7f) && bounds.centerY().toFloat() in (imgH * 0.3f)..(imgH * 0.7f)) {
                                                        estaNavegando = true
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                                                        // FORZADO A PEPSI 500 ML
                                                        navController.navigateSafe("unidades/TEST-PEPSI")
                                                    }
                                                }
                                            }
                                        }.addOnCompleteListener { imageProxy.close() }
                                } else { imageProxy.close() }
                            }
                        }
                        try { provider.unbindAll(); provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, Preview.Builder().build().apply { setSurfaceProvider(surfaceProvider) }, analysis) } catch (e: Exception) { e.printStackTrace() }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            }, Modifier.fillMaxSize())
        }

        Box(Modifier.fillMaxSize().background(Color.Black.copy(0.3f)))

        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(80.dp)); Text(titulo, color = Color.White.copy(alpha = 0.9f), fontSize = 28.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(120.dp)); Box(Modifier.size(260.dp, 140.dp).border(1.5.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(16.dp)))

            if (lista.isNotEmpty()) {
                Spacer(Modifier.height(30.dp))
                Surface(color = Color.Black.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, (if(isReposicion) SuccessTeal else AccentBlue).copy(alpha = 0.6f))) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(if(isReposicion) SuccessTeal else AccentBlue, CircleShape)); Spacer(Modifier.width(10.dp))
                        Text(text = if(isReposicion) "Transacciones a reponer: ${lista.size}" else "Transacciones a guardar: ${lista.size}", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(modifier = Modifier.padding(horizontal = 30.dp, vertical = 40.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                Button(
                    onClick = {
                        isProcesando = true

                        viewModel.enviarReposicion(lista,
                            onSuccess = {
                                isProcesando = false
                                lista.clear()
                                navController.navigate("exito") { popUpTo("menu/{username}/{rol}") { inclusive = false } }
                            },
                            onError = { mensajeError ->
                                isProcesando = false
                                mensajeErrorConexion = mensajeError
                                mostrarErrorConexion = true
                            }
                        )
                    }, modifier = Modifier.weight(1.2f).height(55.dp), colors = ButtonDefaults.buttonColors(containerColor = if(isReposicion) Color.White else SuccessTeal), enabled = lista.isNotEmpty(), shape = RoundedCornerShape(12.dp)
                ) {
                    if (isProcesando) CircularProgressIndicator(color = AccentBlue, modifier = Modifier.size(20.dp))
                    else Text(if(isReposicion) "FINALIZAR" else "GUARDAR", color = if(isReposicion) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { if(lista.isNotEmpty()) showExitDialog = true else navController.popBackStack() }, modifier = Modifier.weight(0.8f).height(55.dp), colors = ButtonDefaults.buttonColors(Color.White.copy(0.15f)), shape = RoundedCornerShape(12.dp)) {
                    Text("VOLVER", color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { estaNavegando = false } }
}

@Composable
fun UnidadesScreen(navController: NavController, lista: MutableList<ProductoEscaneado>, producto: DatosProducto?, esReposicion: Boolean) {
    var cant by remember { mutableStateOf("1") }
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.fondo_maquina), null, Modifier.fillMaxSize().blur(25.dp), contentScale = ContentScale.Crop)
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.7f), color = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
            Column(Modifier.padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = if (esReposicion) "Transacciones a reponer" else "Transacciones a guardar", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = if (esReposicion) SuccessTeal else AccentBlue, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(24.dp))

                Text(text = producto?.nombre ?: "Buscando en servidor...", fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
                Surface(color = (if (esReposicion) SuccessTeal else AccentBlue).copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    Text(text = producto?.detalle ?: "...", modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (esReposicion) SuccessTeal else AccentBlue)
                }

                Divider(Modifier.padding(vertical = 35.dp), color = Color.Gray.copy(0.1f))
                Text("CANTIDAD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Spacer(Modifier.height(15.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.border(1.5.dp, Color.Gray.copy(0.2f), RoundedCornerShape(12.dp))) {
                    IconButton(onClick = { val n = cant.toIntOrNull() ?: 1; if(n > 1) cant = (n-1).toString() }) { Icon(Icons.Default.Remove, null, tint = AccentBlue, modifier = Modifier.size(30.dp)) }
                    BasicTextField(value = cant, onValueChange = { if(it.all { c -> c.isDigit() }) cant = it }, textStyle = TextStyle(textAlign = TextAlign.Center, fontSize = 35.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface), modifier = Modifier.width(100.dp))
                    IconButton(onClick = { val n = cant.toIntOrNull() ?: 0; cant = (n+1).toString() }) { Icon(Icons.Default.Add, null, tint = AccentBlue, modifier = Modifier.size(30.dp)) }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(onClick = {
                    lista.add(ProductoEscaneado(codigo = producto?.codigo ?: "DESCONOCIDO", nombre = producto?.nombre ?: "Producto Desconocido", cantidad = cant.toIntOrNull() ?: 1))
                    navController.popBackStack()
                }, modifier = Modifier.fillMaxWidth().height(60.dp), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue), shape = RoundedCornerShape(16.dp)) {
                    Text("CONFIRMAR Y AÑADIR", color = Color.White, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { navController.popBackStack() }, modifier = Modifier.padding(top = 10.dp)) { Text("CANCELAR ESCANEO", color = ErrorRed, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun PerfilScreen(navController: NavController, username: String, rol: String) {
    val context = LocalContext.current
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        AlertDialog(onDismissRequest = { showLogoutDialog = false }, title = { Text("¿Cerrar sesión?", fontWeight = FontWeight.Bold) }, text = { Text("Se borrarán tus datos de acceso rápido.") }, confirmButton = { TextButton(onClick = { context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE).edit().clear().apply(); navController.navigate("login") { popUpTo(0) } }) { Text("CERRAR SESIÓN", color = ErrorRed, fontWeight = FontWeight.Bold) } }, dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("CANCELAR") } })
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Box(modifier = Modifier.size(100.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surface).border(1.dp, Color.Gray.copy(0.2f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Person, null, modifier = Modifier.size(60.dp), tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.height(24.dp)); Text(username, fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(40.dp))
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).padding(20.dp)) { Text("Rol actual:", fontSize = 12.sp, color = Color.Gray); Text(rol, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface) }
        Spacer(Modifier.weight(1f))
        Button(onClick = { showLogoutDialog = true }, modifier = Modifier.fillMaxWidth().height(60.dp), colors = ButtonDefaults.buttonColors(ErrorRed), shape = RoundedCornerShape(30.dp)) { Text("CERRAR SESIÓN", color = Color.White, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(15.dp))
        OutlinedButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(30.dp)) { Text("VOLVER AL PANEL", color = Color.Gray, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(20.dp))
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun EscaneoConsultaScreen(navController: NavController) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val perm = rememberPermissionState(android.Manifest.permission.CAMERA)
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
    var estaNavegando by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { perm.launchPermissionRequest() }

    Box(Modifier.fillMaxSize()) {
        if (perm.status.isGranted) {
            AndroidView(factory = { ctx ->
                PreviewView(ctx).apply {
                    ProcessCameraProvider.getInstance(ctx).addListener({
                        val provider = ProcessCameraProvider.getInstance(ctx).get()
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().apply {
                            setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (!estaNavegando && mediaImage != null) {
                                    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                    BarcodeScanning.getClient().process(inputImage).addOnSuccessListener { barcodes ->
                                        if (barcodes.isNotEmpty() && !estaNavegando) {
                                            val barcode = barcodes[0]
                                            val bounds = barcode.boundingBox
                                            if (bounds != null) {
                                                val imgW = mediaImage.width.toFloat(); val imgH = mediaImage.height.toFloat()
                                                val centerX = bounds.centerX().toFloat(); val centerY = bounds.centerY().toFloat()
                                                if (centerX in (imgW * 0.35f)..(imgW * 0.65f) && centerY in (imgH * 0.35f)..(imgH * 0.65f)) {
                                                    estaNavegando = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress); toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                                                    // FORZADO A PEPSI 500 ML
                                                    navController.navigate("detalles_producto") { launchSingleTop = true }
                                                }
                                            }
                                        }
                                    }.addOnCompleteListener { imageProxy.close() }
                                } else { imageProxy.close() }
                            }
                        }
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, Preview.Builder().build().apply { setSurfaceProvider(surfaceProvider) }, analysis)
                    }, ContextCompat.getMainExecutor(ctx))
                }
            }, Modifier.fillMaxSize())
        }

        Box(Modifier.fillMaxSize().background(Color.Black.copy(0.4f)))
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(80.dp)); Text("Consultando...", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(120.dp)); Box(Modifier.size(280.dp, 150.dp).border(3.dp, Color.White, RoundedCornerShape(12.dp)))
            Spacer(Modifier.weight(1f))
            Button(onClick = { navController.popBackStack() }, modifier = Modifier.padding(bottom = 60.dp).height(65.dp).width(200.dp), colors = ButtonDefaults.buttonColors(Color.White.copy(0.2f)), shape = RoundedCornerShape(16.dp)) { Text("CANCELAR", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun DetallesProductoScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE) }
    val user = prefs.getString("username", "Admin") ?: "Admin"
    val rol = prefs.getString("rol", "Operador") ?: "Operador"

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(24.dp)) {
        Text("CONSULTA DE ARTÍCULO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue)

        // --- TEXTOS FORZADOS DE LA PEPSI ---
        Text("Pepsi 500 ml", fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
        Text("Refresco Botella", fontSize = 14.sp, color = Color.Gray)

        Spacer(Modifier.height(30.dp))

        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp)).border(1.dp, Color.Gray.copy(0.1f), RoundedCornerShape(4.dp)).padding(20.dp)) {
            // Valores de prueba
            DetailRowSimple(Icons.Default.EuroSymbol, "Precio", "1.00€")
            Spacer(Modifier.height(20.dp))
            DetailRowSimple(Icons.Default.ShoppingCart, "Coste Cliente", "0.65€")
            Spacer(Modifier.height(20.dp))
            DetailRowSimple(Icons.Default.Inventory, "Stock", "24 unidades")
        }

        Spacer(Modifier.weight(1f))

        Button(onClick = { navController.navigate("menu/$user/$rol") { popUpTo("menu/$user/$rol") { inclusive = true } } }, modifier = Modifier.fillMaxWidth().height(60.dp), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue), shape = RoundedCornerShape(4.dp)) {
            Text("VOLVER AL PANEL", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun DetailRowSimple(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AccentBlue, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
        Column { Text(label, fontSize = 12.sp, color = Color.Gray); Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun ExitoScreen(navController: NavController) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(150.dp), tint = SuccessTeal)
        Text("¡Completado!", fontSize = 32.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(50.dp))
        Button(onClick = { navController.popBackStack("menu/{username}/{rol}", inclusive = false) }, Modifier.width(220.dp).height(60.dp), colors = ButtonDefaults.buttonColors(AccentBlue), shape = RoundedCornerShape(30.dp)) { Text("VOLVER AL MENÚ", color = Color.White, fontWeight = FontWeight.Bold) }
    }
}

// --- COMPONENTES AUXILIARES ---

@Composable
fun CustomInputLight(label: String, value: String, isPass: Boolean = false, passVisible: Boolean = false, onTogglePass: (() -> Unit)? = null, keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default, onValueChange: (String) -> Unit) {
    Column {
        Text(label.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        TextField(
            value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth().border(1.dp, Color.Gray.copy(0.2f), RoundedCornerShape(4.dp)),
            visualTransformation = if (isPass && !passVisible) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = { if (isPass) IconButton(onClick = { onTogglePass?.invoke() }) { Icon(if (passVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null) } },
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = true, colors = TextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface)
        )
    }
}

@Composable
fun MenuBlockLight(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().height(90.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).border(1.dp, Color.Gray.copy(0.1f), RoundedCornerShape(8.dp)).clickable { onClick() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)); Spacer(Modifier.width(16.dp)); Column { Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); Text(subtitle, color = Color.Gray, fontSize = 11.sp) } }
}

@Composable
fun BottomRectButtonLight(icon: ImageVector, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.height(65.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).border(1.dp, Color.Gray.copy(0.1f), RoundedCornerShape(8.dp)).clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeleccionMaquinaScreen(navController: NavController, listaAfectada: MutableList<ProductoEscaneado>, viewModel: VendingViewModel) {
    var searchQuery by remember { mutableStateOf("") }
    var maquinaSeleccionada by remember { mutableStateOf<Maquina?>(null) }
    val focusManager = LocalFocusManager.current

    val maquinasFiltradas = viewModel.listaMaquinas.filter {
        it.nombre.contains(searchQuery, ignoreCase = true) || it.ubicacion.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Surface(shadowElevation = 4.dp) {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Text("Seleccionar Máquina", fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text("Buscar máquina o ubicación...") }, leadingIcon = { Icon(Icons.Default.Search, null, tint = AccentBlue) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true, colors = TextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface))
                }
            }
        },
        bottomBar = {
            Surface(shadowElevation = 16.dp, color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.padding(24.dp).navigationBarsPadding()) {
                    Button(onClick = { navController.navigate("escaneo_reponer") }, modifier = Modifier.fillMaxWidth().height(56.dp), enabled = maquinaSeleccionada != null, shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)) { Text("CONFIRMAR Y EMPEZAR", fontWeight = FontWeight.Bold, color = Color.White) }
                    TextButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("CANCELAR", color = Color.Gray, fontWeight = FontWeight.Medium) }
                }
            }
        }
    ) { paddingValues ->
        if (maquinasFiltradas.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                Text("Cargando lista de servidores...", color = Color.Gray)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(paddingValues), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(maquinasFiltradas) { maquina ->
                    val isSelected = maquina == maquinaSeleccionada
                        Card(modifier = Modifier.fillMaxWidth().clickable { maquinaSeleccionada = maquina; focusManager.clearFocus() }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = if (isSelected) AccentBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface), border = BorderStroke(width = if (isSelected) 2.dp else 1.dp, color = if (isSelected) AccentBlue else Color.Gray.copy(0.2f))) {
                        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(48.dp).background(if(isSelected) AccentBlue else Color.Gray.copy(0.1f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Kitchen, null, tint = if(isSelected) Color.White else Color.Gray) }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) { Text(maquina.nombre, fontWeight = FontWeight.Bold, fontSize = 16.sp); Text(maquina.ubicacion, fontSize = 13.sp, color = Color.Gray) }
                            if (isSelected) { Icon(Icons.Default.CheckCircle, null, tint = AccentBlue) }
                        }
                    }
                }
            }
        }
    }
}