package com.example.imaginvending.data.model

import androidx.compose.ui.graphics.Color
import com.google.gson.annotations.SerializedName

// ============================================================================
// CONFIGURACIÓN VISUAL - Colores principales de la aplicación
// ============================================================================

/** Azul corporativo — color de acento principal en botones, títulos e iconos */
val AccentBlue = Color(0xFF004A77)

/** Rojo — usado para errores, alertas y acciones destructivas */
val ErrorRed = Color(0xFFF26E6E)

/** Verde azulado — indica éxito y se usa en operaciones de reposición */
val SuccessTeal = Color(0xFF005662)

// ============================================================================
// MODELOS DE AUTENTICACIÓN
// Adaptados a la API real de FactuSol (https://apidoc.sdelsol.com/)
// ============================================================================

/**
 * Cuerpo de la petición POST /login/Autenticar.
 * IMPORTANTE: La contraseña debe enviarse codificada en Base64.
 *
 * @property codigoFabricante Int — código de fabricante asignado por SDELSOL (1691)
 * @property codigoCliente Int — código de cliente en la plataforma (86680)
 * @property baseDatosCliente String — nombre de la base de datos ("CONSTANTINO TOVAR VERDEJO")
 * @property password String — contraseña codificada en Base64
 */
data class AuthRequest(
    val codigoFabricante: Int,
    val codigoCliente: Int,
    val baseDatosCliente: String,
    val password: String
)

/**
 * Respuesta del servidor tras un login exitoso.
 * @property resultado Token JWT para autenticar las siguientes peticiones
 * @property respuesta "OK" si fue bien, "Unauthorized" si el token caducó
 */
data class AuthResponse(
    val resultado: String,
    val respuesta: String
)

// ============================================================================
// MODELOS DE LA API ADMIN (CargaTabla / EscribirRegistro)
// ============================================================================

/**
 * Par columna-dato que devuelve la API para cada campo de un registro.
 * El tipo de 'dato' puede ser String, Int, Double o null según el campo de BD.
 */
data class ColumnaDato(
    val columna: String,
    val dato: Any?          // Gson lo convierte a Double/String/Boolean/null según el JSON
)

/**
 * Cuerpo de la petición POST /admin/CargaTabla.
 * Permite obtener múltiples registros de una tabla con un filtro SQL.
 *
 * @property ejercicio Año fiscal (ej: "2026")
 * @property tabla Nombre de la tabla FactuSol (ej: "F_ART", "F_CLI", "F_PRO")
 * @property filtro Sentencia SQL WHERE (ej: "CODART LIKE '%' ORDER BY DESART") — puede ser vacío
 */
data class CargaTablaRequest(
    val ejercicio: String,
    val tabla: String,
    val filtro: String = ""
)

/**
 * Respuesta de CargaTabla.
 * 'resultado' es una lista de registros, donde cada registro es una lista de ColumnaDato.
 * Estructura: [ [ {columna, dato}, {columna, dato}, ...], [...], ... ]
 */
data class CargaTablaResponse(
    val resultado: List<List<ColumnaDato>>,
    val respuesta: String
)

/**
 * Cuerpo de la petición POST /admin/EscribirRegistro.
 * Inserta un nuevo registro en la tabla indicada.
 * Para campos autoincrementales usa dato=0 y el servidor asigna el valor.
 *
 * @property ejercicio Año fiscal
 * @property tabla Tabla donde insertar
 * @property registro Lista de pares columna-dato con los campos a escribir
 */
data class EscribirRegistroRequest(
    val ejercicio: String,
    val tabla: String,
    val registro: List<ColumnaDato>
)

/**
 * Respuesta genérica de EscribirRegistro y ActualizarRegistro.
 * @property resultado Vacío ("") en operaciones de escritura
 * @property respuesta "OK" si fue bien
 */
data class GenericResponse(
    val resultado: String,
    val respuesta: String
)

// ============================================================================
// MODELOS DE DOMINIO — Representan entidades del negocio
// Parseados localmente a partir de las respuestas ColumnaDato de la API
// ============================================================================

/**
 * Artículo del catálogo, parseado desde la tabla F_ART de FactuSol.
 *
 * @property codigo CODART — Código interno del artículo
 * @property ean EANART — Código de barras EAN (puede ser null)
 * @property nombre DESART — Nombre/descripción del artículo
 * @property familia FAMART — Código de familia/categoría
 * @property precioCoste PCOART — Precio de coste del artículo
 * @property stock STOART — Stock actual disponible
 */
data class Articulo(
    val codigo: String,
    val ean: String?,
    val nombre: String,
    val familia: String,
    val precioCoste: Double,
    val stock: Double
)

/**
 * Cliente de FactuSol, usado para representar una MÁQUINA de vending.
 * En el modelo de negocio de esta app, cada máquina vending es un cliente en FactuSol.
 * Parseado desde la tabla F_CLI.
 *
 * @property codigo CODCLI — Código interno del cliente
 * @property nombre NOCCLI — Nombre comercial del cliente/máquina
 * @property domicilio DOMCLI — Dirección física donde está la máquina
 * @property poblacion POBCLI — Ciudad/localidad donde está la máquina
 */
data class Cliente(
    val codigo: String,
    val nombre: String,
    val domicilio: String,
    val poblacion: String
)

/**
 * Proveedor de FactuSol. Parseado desde la tabla F_PRO.
 *
 * @property codigo CODPRO — Código interno del proveedor
 * @property nombre NOFPRO — Nombre completo del proveedor
 * @property domicilio DOMPRO — Dirección del proveedor
 * @property poblacion POBPRO — Ciudad del proveedor
 */
data class Proveedor(
    val codigo: String,
    val nombre: String,
    val domicilio: String,
    val poblacion: String
)

/**
 * Producto escaneado y añadido a la lista durante una operación.
 * Contiene el código de artículo de FactuSol, su nombre y la cantidad seleccionada.
 */
data class ProductoEscaneado(
    val codigo: String,
    val nombre: String,
    val cantidad: Int
)

/**
 * Registro de una operación pasada mostrado en el historial.
 */
data class OperacionHistorial(
    val id: String,
    val tipo: String,
    val fecha: String,
    val trabajador: String,
    val detalleEtiqueta: String,
    val detalleValor: String
)

/**
 * Credenciales de un usuario local con acceso permitido a la app.
 */
data class UserCredentials(
    val username: String,
    val password: String,
    val rol: String
)

// ============================================================================
// FUNCIÓN DE EXTENSIÓN — Parseo de registros ColumnaDato
// ============================================================================

/**
 * Obtiene el valor String de un campo en un registro de ColumnaDato.
 * Convierte Double a String sin decimales innecesarios (ej: 1.0 -> "1").
 */
fun List<ColumnaDato>.getString(columna: String): String {
    val dato = find { it.columna == columna }?.dato ?: return ""
    return when (dato) {
        is Double -> if (dato == dato.toLong().toDouble()) dato.toLong().toString() else dato.toString()
        else -> dato.toString()
    }
}

/** Obtiene el valor Double de un campo en un registro de ColumnaDato (0.0 si no existe). */
fun List<ColumnaDato>.getDouble(columna: String): Double {
    val dato = find { it.columna == columna }?.dato ?: return 0.0
    return when (dato) {
        is Double -> dato
        is String -> dato.toDoubleOrNull() ?: 0.0
        else -> 0.0
    }
}
