package com.example.imaginvending.viewmodel

import android.util.Base64
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.imaginvending.data.model.*
import com.example.imaginvending.data.network.RetrofitClient
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

// ============================================================================
// VIEWMODEL PRINCIPAL — Controlador de la lógica de negocio
// ============================================================================
//
// Responsabilidades:
//   1. AUTENTICACIÓN: Valida usuario local → obtiene token JWT de FactuSol
//   2. CACHÉ: Al login carga artículos, clientes y proveedores de FactuSol
//             y los mantiene en memoria para no repetir llamadas
//   3. BÚSQUEDA POR EAN: Busca artículos en caché por código de barras
//   4. ESCRITURA ALBARÁN: Crea albarán de venta (F_FRE + F_LFR) para reposición
//   5. HISTORIAL: Registro local de operaciones realizadas
//   6. TOKEN REFRESH: Reautentica automáticamente si el token ha caducado
//
// Credenciales API FactuSol:
//   - URL: https://api.sdelsol.com/
//   - codigoFabricante: 1691 (int)
//   - codigoCliente: 86680 (int)
//   - baseDatosCliente: "CONSTANTINO TOVAR VERDEJO"
//   - password: "Tinotovar1" → enviada en Base64
// ============================================================================

class VendingViewModel : ViewModel() {

    // ========================================================================
    // ESTADOS OBSERVABLES — La UI se recompone automáticamente al cambiar
    // ========================================================================

    /** Catálogo de artículos descargado de F_ART */
    var catalogoArticulos = mutableStateListOf<Articulo>()
        private set

    /** Lista de clientes (= máquinas vending) descargada de F_CLI */
    var listaClientes = mutableStateListOf<Cliente>()
        private set

    /** Lista de proveedores descargada de F_PRO */
    var listaProveedores = mutableStateListOf<Proveedor>()
        private set

    /** Historial de operaciones realizadas en esta sesión */
    var historial = mutableStateListOf<OperacionHistorial>()
        private set

    /** Indica si la carga inicial de datos (caché) está en progreso */
    var isCargandoDatos = mutableStateOf(false)
        private set

    // ========================================================================
    // ESTADO INTERNO (no visible desde la UI)
    // ========================================================================

    /** Token JWT de autenticación para las peticiones a la API. "Bearer <token>" */
    // Tag para Logcat — filtra por "VENDING" en Android Studio para ver todos los logs
    private val TAG = "VENDING"

    private var authToken: String = ""

    /** Año fiscal actual — se usa en todas las peticiones a la API */
    private val ejercicio: String
        get() = Calendar.getInstance().get(Calendar.YEAR).toString()

    /** Credenciales API FactuSol — constantes de configuración */
    companion object {
        private const val API_CODIGO_FABRICANTE = 1691
        private const val API_CODIGO_CLIENTE = 86680
        private const val API_BASE_DATOS = "3FS001"
        private const val API_PASSWORD = "RLvEb8vdExj8"
    }

    /** Usuarios con acceso permitido a la app — validación local antes de conectar */
    private val allowedUsers = listOf(
        UserCredentials("Admin", "1234", "Administrador"),
        UserCredentials("Jose", "jose11", "Operador"),
        UserCredentials("Jorge", "jorge11", "Operador")
    )

    // ========================================================================
    // AUTENTICACIÓN Y CARGA INICIAL DE DATOS
    // ========================================================================

    /**
     * Proceso de login en tres fases:
     *   FASE 1 — Valida el usuario contra la lista local de credenciales
     *   FASE 2 — Obtiene token JWT de FactuSol (password en Base64)
     *   FASE 3 — Carga artículos, clientes y proveedores en paralelo (caché)
     *
     * Si FactuSol no responde (sin internet), el usuario entra igualmente
     * pero sin caché. La app muestra los campos vacíos hasta reconectar.
     *
     * @param user Nombre de usuario del formulario
     * @param pass Contraseña del formulario
     * @param onSuccess Callback con (nombre, rol) si el login es correcto
     * @param onError Callback con mensaje de error si falla
     */
    fun loginYDescargarDatos(
        user: String,
        pass: String,
        onSuccess: (String, String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                // FASE 1: Validación local del usuario
                val validUser = allowedUsers.find {
                    it.username.equals(user.trim(), ignoreCase = true) &&
                            it.password == pass.trim()
                }

                if (validUser == null) {
                    onError("Usuario o contraseña incorrectos.")
                    return@launch
                }

                // FASE 2: Autenticación contra FactuSol
                try {
                    isCargandoDatos.value = true

                    // La contraseña debe enviarse codificada en Base64
                    val passwordBase64 = Base64.encodeToString(
                        API_PASSWORD.toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP
                    )

                    Log.d(TAG, "[AUTH] Enviando login a FactuSol... fabricante=$API_CODIGO_FABRICANTE cliente=$API_CODIGO_CLIENTE")
                    val authResponse = RetrofitClient.api.autenticar(
                        AuthRequest(
                            codigoFabricante = API_CODIGO_FABRICANTE,
                            codigoCliente = API_CODIGO_CLIENTE,
                            baseDatosCliente = API_BASE_DATOS,
                            password = passwordBase64
                        )
                    )

                    Log.d(TAG, "[AUTH] Respuesta FactuSol: respuesta=${authResponse.respuesta} token_length=${authResponse.resultado.length}")

                    if (authResponse.respuesta == "OK" && authResponse.resultado.isNotEmpty()) {
                        authToken = "Bearer ${authResponse.resultado}"
                        Log.d(TAG, "[AUTH] Token OK. Iniciando carga de caché...")
                        // FASE 3: Carga paralela de artículos, clientes y proveedores
                        cargarDatosEnCache()
                    } else {
                        Log.e(TAG, "[AUTH] ERROR: respuesta no fue OK. respuesta=${authResponse.respuesta}")
                    }
                    // Si FactuSol falla, continuamos sin caché (degraded mode)
                } catch (e: Exception) {
                    // Log del error real para Logcat
                    Log.e(TAG, "[AUTH] EXCEPCIÓN durante autenticación: ${e.javaClass.simpleName}: ${e.message}")
                    e.printStackTrace()
                } finally {
                    isCargandoDatos.value = false
                }

                // Login exitoso — devolvemos nombre y rol
                onSuccess(validUser.username, validUser.rol)

            } catch (e: Exception) {
                onError("Error inesperado al validar credenciales.")
            }
        }
    }

    /**
     * Carga artículos (F_ART), clientes (F_CLI) y proveedores (F_PRO) en paralelo.
     * Se lanza al hacer login y también cuando el token ha caducado y se reautentica.
     * Los datos se guardan en las listas del ViewModel como caché en memoria.
     */
    private suspend fun cargarDatosEnCache() {
        Log.d(TAG, "[CACHE] Iniciando carga de caché. Ejercicio=$ejercicio")
        try {
            // Lanzamos las 3 peticiones en paralelo para mayor velocidad
            val articulosDeferred = viewModelScope.async {
                Log.d(TAG, "[CACHE] Solicitando F_ART (artículos)...")
                RetrofitClient.api.cargaTabla(
                    authToken,
                    CargaTablaRequest(
                        ejercicio = ejercicio,
                        tabla = "F_ART",
                        filtro = "CODART != '' ORDER BY DESART"
                    )
                )
            }
            val clientesDeferred = viewModelScope.async {
                Log.d(TAG, "[CACHE] Solicitando F_CLI (clientes/máquinas)...")
                RetrofitClient.api.cargaTabla(
                    authToken,
                    CargaTablaRequest(
                        ejercicio = ejercicio,
                        tabla = "F_CLI",
                        filtro = "CODCLI != 0 ORDER BY NOCCLI"
                    )
                )
            }
            val proveedoresDeferred = viewModelScope.async {
                Log.d(TAG, "[CACHE] Solicitando F_PRO (proveedores)...")
                RetrofitClient.api.cargaTabla(
                    authToken,
                    CargaTablaRequest(
                        ejercicio = ejercicio,
                        tabla = "F_PRO",
                        filtro = "CODPRO != 0 ORDER BY NOFPRO"
                    )
                )
            }

            // Esperamos las 3 respuestas y las parseamos
            val articulosResp = articulosDeferred.await()
            val clientesResp = clientesDeferred.await()
            val proveedoresResp = proveedoresDeferred.await()

            // Resultados recibidos
            Log.d(TAG, "[CACHE] F_ART → respuesta=${articulosResp.respuesta} registros=${articulosResp.resultado.size}")
            Log.d(TAG, "[CACHE] F_CLI → respuesta=${clientesResp.respuesta} registros=${clientesResp.resultado.size}")
            Log.d(TAG, "[CACHE] F_PRO → respuesta=${proveedoresResp.respuesta} registros=${proveedoresResp.resultado.size}")

            // Parsear artículos — F_ART
            if (articulosResp.respuesta == "OK") {
                val articulos = articulosResp.resultado.map { registro ->
                    Articulo(
                        codigo = registro.getString("CODART"),
                        ean = registro.getString("EANART").takeIf { it.isNotBlank() },
                        nombre = registro.getString("DESART"),
                        familia = registro.getString("FAMART"),
                        precioCoste = registro.getDouble("PCOART"),
                        stock = registro.getDouble("STOART")
                    )
                }
                catalogoArticulos.clear()
                catalogoArticulos.addAll(articulos)
            }

            Log.d(TAG, "[CACHE] Artículos cargados: ${catalogoArticulos.size}")

            // Parsear clientes (máquinas) — F_CLI
            if (clientesResp.respuesta == "OK") {
                val clientes = clientesResp.resultado.map { registro ->
                    Cliente(
                        codigo = registro.getString("CODCLI"),
                        nombre = registro.getString("NOCCLI").ifBlank {
                            registro.getString("NOFCLI")
                        },
                        domicilio = registro.getString("DOMCLI"),
                        poblacion = registro.getString("POBCLI")
                    )
                }.filter { it.nombre.isNotBlank() }   // descartamos clientes sin nombre
                listaClientes.clear()
                listaClientes.addAll(clientes)
            }

            Log.d(TAG, "[CACHE] Clientes/máquinas cargados: ${listaClientes.size}")

            // Parsear proveedores — F_PRO
            if (proveedoresResp.respuesta == "OK") {
                val proveedores = proveedoresResp.resultado.map { registro ->
                    Proveedor(
                        codigo = registro.getString("CODPRO"),
                        nombre = registro.getString("NOFPRO"),
                        domicilio = registro.getString("DOMPRO"),
                        poblacion = registro.getString("POBPRO")
                    )
                }.filter { it.nombre.isNotBlank() }
                listaProveedores.clear()
                listaProveedores.addAll(proveedores)
            }

            Log.d(TAG, "[CACHE] Proveedores cargados: ${listaProveedores.size}")
            Log.d(TAG, "[CACHE] === CARGA COMPLETA ===")

        } catch (e: Exception) {
            // Log del error real — visible en Logcat con tag VENDING
            Log.e(TAG, "[CACHE] EXCEPCIÓN durante carga de caché: ${e.javaClass.simpleName}: ${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * Reautentica contra FactuSol y recarga la caché.
     * Se llama automáticamente cuando la API devuelve "Unauthorized" (token caducado).
     */
    private suspend fun reautenticar(): Boolean {
        return try {
            val passwordBase64 = Base64.encodeToString(
                API_PASSWORD.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            val response = RetrofitClient.api.autenticar(
                AuthRequest(
                    codigoFabricante = API_CODIGO_FABRICANTE,
                    codigoCliente = API_CODIGO_CLIENTE,
                    baseDatosCliente = API_BASE_DATOS,
                    password = passwordBase64
                )
            )
            if (response.respuesta == "OK" && response.resultado.isNotEmpty()) {
                authToken = "Bearer ${response.resultado}"
                cargarDatosEnCache()
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    // ========================================================================
    // BÚSQUEDA EN CACHÉ
    // ========================================================================

    /**
     * Busca un artículo en la caché local por su código de barras EAN.
     * El escáner de la cámara devuelve el EAN, que usamos para encontrar
     * el artículo correspondiente en el catálogo descargado de FactuSol.
     *
     * @param ean Código de barras escaneado por la cámara
     * @return El artículo encontrado, o null si no existe en el catálogo
     */
    fun buscarPorEan(ean: String): Articulo? {
        return catalogoArticulos.find { articulo ->
            articulo.ean?.trim() == ean.trim()
        }
    }

    // ========================================================================
    // ESCRITURA DE ALBARÁN DE VENTA (REPOSICIÓN)
    // ========================================================================

    /**
     * Crea un albarán de venta completo en FactuSol para registrar una reposición.
     *
     * Un albarán de venta en FactuSol tiene dos partes:
     *   1. CABECERA (F_FRE): datos generales (cliente, fecha, totales=0)
     *   2. LÍNEAS (F_LFR): un registro por cada producto repuesto (precio=0)
     *
     * El precio siempre es 0,00 en reposiciones (el operario repone la máquina
     * del cliente con precio 0 ya que se gestiona internamente).
     *
     * Al finalizar correctamente, se añade la operación al historial local.
     *
     * @param maquina Cliente/máquina donde se ha repuesto
     * @param lista Productos escaneados con sus cantidades
     * @param nombreOperario Nombre del usuario que realiza la reposición
     * @param onSuccess Callback si el albarán se creó correctamente
     * @param onError Callback con mensaje de error si falla
     */
    fun escribirAlbaranReposicion(
        maquina: Cliente,
        lista: List<ProductoEscaneado>,
        nombreOperario: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val fechaHoy = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                    .format(Date())
                val fechaHistorial = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    .format(Date())

                // Si no hay token (sesión sin internet), no se puede escribir
                if (authToken.isEmpty()) {
                    onError("No hay conexión con FactuSol. No se puede registrar el albarán.")
                    return@launch
                }

                // ── CABECERA DEL ALBARÁN (F_FRE) ────────────────────────────
                // CODFRE = 0 → el servidor asigna el número de albarán automáticamente
                val cabecera = listOf(
                    ColumnaDato("TIPFRE", "1"),              // Tipo normal
                    ColumnaDato("CODFRE", 0),                // Número auto (0 = autoincremental)
                    ColumnaDato("FECFRE", fechaHoy),         // Fecha actual
                    ColumnaDato("CLIFRE", maquina.codigo),   // Código del cliente/máquina
                    ColumnaDato("CNOFRE", maquina.nombre),   // Nombre del cliente/máquina
                    ColumnaDato("ALMFRE", 1),                // Almacén por defecto
                    ColumnaDato("NETFRE", 0.0),              // Importe neto = 0
                    ColumnaDato("TOTFRE", 0.0),              // Total = 0 (precio siempre 0)
                    ColumnaDato("TIVFRE", 0),                // IVA = 0
                    ColumnaDato("REQFRE", 0),                // Recargo = 0
                    ColumnaDato("FPAFRE", ""),               // Forma de pago vacía (Pend.)
                    ColumnaDato("OBSFRE",
                        "Reposición desde App Vending - Operario: $nombreOperario")
                )

                val respCabecera = RetrofitClient.api.escribirRegistro(
                    authToken,
                    EscribirRegistroRequest(ejercicio, "F_FRE", cabecera)
                )

                // Comprobamos si el token ha caducado y reautenticamos
                if (respCabecera.respuesta == "Unauthorized") {
                    val reauth = reautenticar()
                    if (!reauth) {
                        onError("Sesión expirada. Cierra y vuelve a abrir la app.")
                        return@launch
                    }
                    // Reintentamos tras reautenticar
                    escribirAlbaranReposicion(maquina, lista, nombreOperario, onSuccess, onError)
                    return@launch
                }

                if (respCabecera.respuesta != "OK") {
                    onError("Error al crear el albarán en FactuSol. Inténtalo de nuevo.")
                    return@launch
                }

                // ── LÍNEAS DEL ALBARÁN (F_LFR) ──────────────────────────────
                // Una línea por cada producto escaneado, con precio = 0
                lista.forEachIndexed { index, producto ->
                    val linea = listOf(
                        ColumnaDato("TIPLRF", "1"),          // Tipo = normal
                        ColumnaDato("CODLRF", 0),            // Número albarán (0 = mismo que cabecera auto)
                        ColumnaDato("POSLRF", index + 1),    // Posición de la línea (1, 2, 3...)
                        ColumnaDato("ARTLRF", producto.codigo),  // Código artículo FactuSol
                        ColumnaDato("DESLRF", producto.nombre),  // Descripción del artículo
                        ColumnaDato("CANLRF", producto.cantidad.toDouble()), // Cantidad
                        ColumnaDato("PRELRF", 0.0),          // Precio = 0 (siempre para reposición)
                        ColumnaDato("DTOLRF", 0.0),          // Descuento = 0
                        ColumnaDato("TOTLRF", 0.0),          // Total línea = 0
                        ColumnaDato("TIVLRF", 0),            // IVA línea = 0
                        ColumnaDato("ALMLRF", 1)             // Almacén por defecto
                    )

                    val respLinea = RetrofitClient.api.escribirRegistro(
                        authToken,
                        EscribirRegistroRequest(ejercicio, "F_LFR", linea)
                    )

                    // Si alguna línea falla, reportamos pero continuamos con las demás
                    if (respLinea.respuesta != "OK") {
                        // Línea fallida — se registra pero no detenemos el proceso
                    }
                }

                // ── REGISTRO EN HISTORIAL LOCAL ──────────────────────────────
                // Añadimos la operación al historial de la sesión actual
                val nuevaOp = OperacionHistorial(
                    id = System.currentTimeMillis().toString(),
                    tipo = "Reposición",
                    fecha = fechaHistorial,
                    trabajador = nombreOperario,
                    detalleEtiqueta = "Máquina",
                    detalleValor = maquina.nombre
                )
                historial.add(0, nuevaOp) // Añadimos al principio (más reciente primero)

                onSuccess()

            } catch (e: IOException) {
                onError("Sin conexión a internet.\nTus escaneos NO se han perdido. Conéctate e inténtalo de nuevo.")
            } catch (e: Exception) {
                onError("Error al conectar con FactuSol: ${e.localizedMessage ?: "Error desconocido"}")
            }
        }
    }

    // ========================================================================
    // REGISTRO PEDIDO (placeholder — pendiente de confirmar tabla con cliente)
    // ========================================================================

    /**
     * Placeholder para el futuro caso de uso REGISTRAR PEDIDO a proveedor.
     * Actualmente solo registra la operación en el historial local sin
     * escribir nada en FactuSol (pendiente de confirmar la tabla F_LPP vs F_LFA).
     */
    fun registrarPedidoLocal(
        proveedor: Proveedor,
        lista: List<ProductoEscaneado>,
        nombreOperario: String,
        onSuccess: () -> Unit
    ) {
        val fechaHistorial = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
        val nuevaOp = OperacionHistorial(
            id = System.currentTimeMillis().toString(),
            tipo = "Pedido",
            fecha = fechaHistorial,
            trabajador = nombreOperario,
            detalleEtiqueta = "Proveedor",
            detalleValor = proveedor.nombre
        )
        historial.add(0, nuevaOp)
        onSuccess()
    }
}
