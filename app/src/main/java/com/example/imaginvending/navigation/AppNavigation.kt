package com.example.imaginvending.navigation

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.imaginvending.data.model.Articulo
import com.example.imaginvending.data.model.ProductoEscaneado
import com.example.imaginvending.ui.screens.*
import com.example.imaginvending.viewmodel.VendingViewModel

// ============================================================================
// GRAFO DE NAVEGACIÓN DE LA APP
// ============================================================================
//
// Define todas las rutas (pantallas) y gestiona el estado compartido entre ellas.
//
// RUTAS DISPONIBLES:
//   login                        → Pantalla de inicio de sesión
//   login_error                  → Error de credenciales
//   menu/{username}/{rol}        → Panel de control principal
//   seleccion_maquina            → Elegir máquina para reponer
//   escaneo_reponer              → Escáner para reposición
//   escaneo_pedido               → Escáner para pedido
//   seleccion_proveedor          → Elegir proveedor para pedido
//   unidades/{ean}               → Selección de cantidad tras escanear
//   perfil/{username}/{rol}      → Perfil del usuario
//   historial/{username}/{rol}   → Historial de operaciones
//   escaneo_consulta             → Escáner para consultar artículo (Admin)
//   detalles_producto/{ean}      → Detalles de artículo consultado (Admin)
//   exito                        → Operación completada con éxito
//
// ESTADO COMPARTIDO:
//   - listaReposicion: productos escaneados en la operación actual de reposición
//   - listaPedido: productos escaneados en la operación actual de pedido
//   - articuloActual: artículo escaneado pendiente de añadir a la lista
//   - maquinaSeleccionada / proveedorSeleccionado: selección actual
// ============================================================================

@Composable
fun AppNavigation(
    isDarkMode: Boolean,
    savedUser: String?,
    savedRol: String?,
    onThemeChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()

    // ViewModel compartido por todas las pantallas
    val viewModel = remember { VendingViewModel() }

    // ── ESTADO COMPARTIDO DE OPERACIONES ────────────────────────────────────
    // Estas listas se comparten entre EscaneoScreen y UnidadesScreen.
    // Se limpian al finalizar cada operación (en ExitoScreen o al cancelar).
    val listaReposicion = remember { mutableStateListOf<ProductoEscaneado>() }
    val listaPedido = remember { mutableStateListOf<ProductoEscaneado>() }

    // Artículo pendiente de añadir a la lista (resultado de un escaneo).
    // Se pasa de EscaneoScreen → UnidadesScreen (sin serialización por NavArgs).
    var articuloActual by remember { mutableStateOf<Articulo?>(null) }

    // Máquina y proveedor seleccionados para la operación actual
    var maquinaSeleccionadaCodigo by remember { mutableStateOf("") }
    var maquinaSeleccionadaNombre by remember { mutableStateOf("") }
    var proveedorSeleccionadoCodigo by remember { mutableStateOf("") }
    var proveedorSeleccionadoNombre by remember { mutableStateOf("") }

    // ── PUNTO DE INICIO ─────────────────────────────────────────────────────
    // Si hay sesión guardada → vamos directo al menú
    // Si no hay sesión → mostramos el login
    val startDestination = if (savedUser != null && savedRol != null) {
        "menu/$savedUser/$savedRol"
    } else {
        "login"
    }

    NavHost(navController = navController, startDestination = startDestination) {

        // ── LOGIN ────────────────────────────────────────────────────────────
        composable("login") {
            LoginScreen(navController, viewModel)
        }

        // ── ERROR LOGIN ──────────────────────────────────────────────────────
        composable("login_error") {
            ErrorLoginScreen(navController)
        }

        // ── MENÚ PRINCIPAL ───────────────────────────────────────────────────
        composable(
            route = "menu/{username}/{rol}",
            arguments = listOf(
                navArgument("username") { type = NavType.StringType },
                navArgument("rol") { type = NavType.StringType }
            )
        ) { backStack ->
            val username = backStack.arguments?.getString("username") ?: ""
            val rol = backStack.arguments?.getString("rol") ?: ""
            MenuPrincipal(navController, username, rol, isDarkMode, onThemeChange)
        }

        // ── SELECCIÓN DE MÁQUINA (para reposición) ───────────────────────────
        composable("seleccion_maquina") {
            SeleccionMaquinaScreen(
                navController = navController,
                viewModel = viewModel,
                onMaquinaConfirmada = { cliente ->
                    maquinaSeleccionadaCodigo = cliente.codigo
                    maquinaSeleccionadaNombre = cliente.nombre
                    navController.navigate("escaneo_reponer")
                }
            )
        }

        // ── ESCANEO — REPOSICIÓN ─────────────────────────────────────────────
        composable("escaneo_reponer") {
            val operarioFromNav = navController.previousBackStackEntry
                ?.savedStateHandle?.get<String>("operario") ?: ""
            EscaneoScreen(
                navController = navController,
                lista = listaReposicion,
                titulo = "Reponiendo",
                isReposicion = true,
                viewModel = viewModel,
                onCodigoEscaneado = { ean ->
                    articuloActual = viewModel.buscarPorEan(ean)
                    navController.navigate("unidades/$ean")
                },
                onFinalizar = { username ->
                    // Buscamos el objeto Cliente completo por código
                    val maquina = viewModel.listaClientes.find {
                        it.codigo == maquinaSeleccionadaCodigo
                    } ?: com.example.imaginvending.data.model.Cliente(
                        maquinaSeleccionadaCodigo, maquinaSeleccionadaNombre, "", ""
                    )
                    viewModel.escribirAlbaranReposicion(
                        maquina = maquina,
                        lista = listaReposicion.toList(),
                        nombreOperario = username,
                        onSuccess = {
                            listaReposicion.clear()
                            navController.navigate("exito") {
                                popUpTo("menu/{username}/{rol}") { inclusive = false }
                            }
                        },
                        onError = { msg ->
                            // El error se muestra dentro de EscaneoScreen
                            navController.currentBackStackEntry
                                ?.savedStateHandle?.set("errorMsg", msg)
                        }
                    )
                }
            )
        }

        // ── SELECCIÓN DE PROVEEDOR (para pedido) ─────────────────────────────
        composable("seleccion_proveedor") {
            SeleccionProveedorScreen(
                navController = navController,
                viewModel = viewModel,
                onProveedorConfirmado = { proveedor ->
                    proveedorSeleccionadoCodigo = proveedor.codigo
                    proveedorSeleccionadoNombre = proveedor.nombre
                    navController.navigate("escaneo_pedido")
                }
            )
        }

        // ── ESCANEO — PEDIDO ─────────────────────────────────────────────────
        composable("escaneo_pedido") {
            EscaneoScreen(
                navController = navController,
                lista = listaPedido,
                titulo = "Pedido",
                isReposicion = false,
                viewModel = viewModel,
                onCodigoEscaneado = { ean ->
                    articuloActual = viewModel.buscarPorEan(ean)
                    navController.navigate("unidades/$ean")
                },
                onFinalizar = { username ->
                    val proveedor = viewModel.listaProveedores.find {
                        it.codigo == proveedorSeleccionadoCodigo
                    } ?: com.example.imaginvending.data.model.Proveedor(
                        proveedorSeleccionadoCodigo, proveedorSeleccionadoNombre, "", ""
                    )
                    viewModel.registrarPedidoLocal(
                        proveedor = proveedor,
                        lista = listaPedido.toList(),
                        nombreOperario = username,
                        onSuccess = {
                            listaPedido.clear()
                            navController.navigate("exito") {
                                popUpTo("menu/{username}/{rol}") { inclusive = false }
                            }
                        }
                    )
                }
            )
        }

        // ── UNIDADES (selección de cantidad tras escanear) ───────────────────
        // El EAN viene en la ruta, pero el artículo completo lo pasamos por
        // la variable articuloActual para evitar serialización en NavArgs.
        composable(
            route = "unidades/{ean}",
            arguments = listOf(navArgument("ean") { type = NavType.StringType })
        ) { backStack ->
            val ean = backStack.arguments?.getString("ean") ?: ""
            // Determinamos si venimos de reposición o pedido mirando la pila
            val sourceRoute = navController.previousBackStackEntry?.destination?.route ?: ""
            val isReposicion = sourceRoute.contains("reponer")
            val listaActual = if (isReposicion) listaReposicion else listaPedido

            UnidadesScreen(
                navController = navController,
                lista = listaActual,
                articulo = articuloActual,
                esReposicion = isReposicion
            )
        }

        // ── PERFIL ───────────────────────────────────────────────────────────
        composable(
            route = "perfil/{username}/{rol}",
            arguments = listOf(
                navArgument("username") { type = NavType.StringType },
                navArgument("rol") { type = NavType.StringType }
            )
        ) { backStack ->
            val username = backStack.arguments?.getString("username") ?: ""
            val rol = backStack.arguments?.getString("rol") ?: ""
            PerfilScreen(navController, username, rol)
        }

        // ── HISTORIAL ────────────────────────────────────────────────────────
        composable(
            route = "historial/{username}/{rol}",
            arguments = listOf(
                navArgument("username") { type = NavType.StringType },
                navArgument("rol") { type = NavType.StringType }
            )
        ) { backStack ->
            val username = backStack.arguments?.getString("username") ?: ""
            val rol = backStack.arguments?.getString("rol") ?: ""
            HistorialScreen(navController, username, rol, viewModel)
        }

        // ── ESCANEO CONSULTA (Admin) ──────────────────────────────────────────
        composable("escaneo_consulta") {
            EscaneoConsultaScreen(
                navController = navController,
                onCodigoEscaneado = { ean ->
                    articuloActual = viewModel.buscarPorEan(ean)
                    navController.navigate("detalles_producto/${Uri.encode(ean)}") {
                        launchSingleTop = true
                    }
                }
            )
        }

        // ── DETALLES PRODUCTO (Admin) ─────────────────────────────────────────
        composable(
            route = "detalles_producto/{ean}",
            arguments = listOf(navArgument("ean") { type = NavType.StringType })
        ) {
            DetallesProductoScreen(
                navController = navController,
                articulo = articuloActual
            )
        }

        // ── ÉXITO ────────────────────────────────────────────────────────────
        composable("exito") {
            ExitoScreen(navController)
        }
    }
}

// ============================================================================
// EXTENSIONES DE NAVEGACIÓN — Utilidades
// ============================================================================

/**
 * Navegación segura que evita crashes por doble pulsación o múltiples taps.
 * Antes de navegar comprueba que el destino no es el mismo que el actual.
 */
fun NavController.navigateSafe(route: String) {
    if (this.currentDestination?.route != route) {
        navigate(route)
    }
}

/**
 * Obtiene la Activity asociada al contexto actual.
 * Usada para cerrar la app al pulsar "Atrás" en el menú principal.
 */
fun Context.findActivity(): Activity? {
    var context = this
    while (context is android.content.ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
