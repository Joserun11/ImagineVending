package com.example.imaginvending.data.network

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.lang.reflect.Type

// ============================================================================
// CLIENTE HTTP RETROFIT — Singleton para las peticiones a la API de FactuSol
// ============================================================================
//
// URL base: https://api.sdelsol.com/
//
// Configuración especial: Se usa un Gson personalizado para manejar el tipo
// 'Any' en el campo 'dato' de ColumnaDato. La API de FactuSol devuelve ese
// campo como String, Number o null según el tipo de columna en la BD.
//
// Uso:
//   RetrofitClient.api.autenticar(...)
//   RetrofitClient.api.cargaTabla(...)
//   RetrofitClient.api.escribirRegistro(...)
// ============================================================================

object RetrofitClient {

    /** URL base de la API de FactuSol en la nube de SDELSOL */
    private const val BASE_URL = "https://api.sdelsol.com/"

    /**
     * Deserializador personalizado para el tipo Any.
     * Necesario porque el campo 'dato' en ColumnaDato puede ser:
     *   - String (textos como nombres, códigos alfanuméricos)
     *   - Double (números: precios, cantidades, códigos numéricos)
     *   - null (campos vacíos)
     *
     * Gson por defecto no maneja bien Any, por eso necesitamos esto.
     */
    private val anyDeserializer = object : JsonDeserializer<Any> {
        override fun deserialize(
            json: JsonElement,
            typeOfT: Type,
            context: JsonDeserializationContext
        ): Any? {
            return when {
                json.isJsonNull -> null
                json.isJsonPrimitive -> {
                    val prim = json.asJsonPrimitive
                    when {
                        prim.isNumber -> prim.asDouble   // números siempre como Double
                        prim.isBoolean -> prim.asBoolean
                        else -> prim.asString            // el resto como String
                    }
                }
                else -> json.toString()
            }
        }
    }

    /**
     * Gson configurado con el deserializador personalizado para Any.
     * Permite parsear correctamente el campo 'dato' de ColumnaDato.
     */
    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(Any::class.java, anyDeserializer)
        .create()

    /**
     * Instancia lazy de la API.
     * Se crea una sola vez y se reutiliza durante toda la vida de la app.
     */
    val api: FactuSolApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(FactuSolApi::class.java)
    }
}
