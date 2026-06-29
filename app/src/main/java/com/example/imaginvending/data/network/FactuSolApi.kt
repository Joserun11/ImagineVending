package com.example.imaginvending.data.network

import com.example.imaginvending.data.model.*
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

// ============================================================================
// INTERFAZ API FACTUSOL — Endpoints de la API REST de SDELSOL
// Documentación oficial: https://apidoc.sdelsol.com/
// ============================================================================
//
// Todas las funciones son suspend para ejecutarlas desde coroutines.
// Las operaciones de Admin requieren el header Authorization: Bearer <token>.
//
// El token tiene carácter TEMPORAL. Cuando caduca la API devuelve:
//   { "resultado": "", "respuesta": "Unauthorized" }
// En ese caso, el ViewModel reautentica automáticamente.
// ============================================================================

interface FactuSolApi {

    // ========================================================================
    // AUTENTICACIÓN
    // ========================================================================

    /**
     * POST /login/Autenticar
     * Obtiene el token JWT necesario para el resto de llamadas.
     *
     * IMPORTANTE: el campo 'password' debe enviarse codificado en Base64.
     *
     * @param request Credenciales: codigoFabricante (int), codigoCliente (int),
     *                baseDatosCliente (string), password (string BASE64)
     * @return Token JWT en [AuthResponse.resultado]
     */
    @POST("login/Autenticar")
    suspend fun autenticar(@Body request: AuthRequest): AuthResponse

    // ========================================================================
    // OPERACIONES ADMIN — Requieren token en Authorization header
    // ========================================================================

    /**
     * POST /admin/CargaTabla
     * Obtiene todos los registros de una tabla que cumplan el filtro SQL.
     *
     * Tablas usadas en esta app:
     *   - F_ART → Catálogo de artículos
     *   - F_CLI → Clientes (= máquinas vending en nuestro modelo)
     *   - F_PRO → Proveedores
     *
     * La respuesta es un array de registros, cada uno siendo un array de {columna, dato}.
     *
     * @param token Token JWT en formato "Bearer <token>"
     * @param request { ejercicio, tabla, filtro (SQL WHERE) }
     */
    @POST("admin/CargaTabla")
    suspend fun cargaTabla(
        @Header("Authorization") token: String,
        @Body request: CargaTablaRequest
    ): CargaTablaResponse

    /**
     * POST /admin/EscribirRegistro
     * Inserta un nuevo registro en la tabla indicada.
     *
     * Para campos auto-incrementales (códigos), enviar dato=0 y el servidor
     * asigna el siguiente valor disponible.
     *
     * Usado para:
     *   - Cabecera albarán de venta (tabla F_FRE)
     *   - Líneas albarán de venta (tabla F_LFR)
     *
     * @param token Token JWT en formato "Bearer <token>"
     * @param request { ejercicio, tabla, registro: [{columna, dato}] }
     */
    @POST("admin/EscribirRegistro")
    suspend fun escribirRegistro(
        @Header("Authorization") token: String,
        @Body request: EscribirRegistroRequest
    ): GenericResponse
}
