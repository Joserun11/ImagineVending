package com.example.imaginvending

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.example.imaginvending.data.model.AccentBlue
import com.example.imaginvending.navigation.AppNavigation

// ============================================================================
// MAINACTIVITY - Punto de entrada de la aplicación
// ============================================================================
//
// Esta es la Activity principal y ÚNICO punto de entrada de la app.
// Su responsabilidad es mínima:
//
//   1. Leer las preferencias guardadas (sesión de usuario + tema)
//   2. Configurar el esquema de colores (modo claro / oscuro)
//   3. Lanzar el grafo de navegación (AppNavigation)
//
// Toda la lógica de negocio, pantallas y componentes están en sus
// respectivos módulos. Esta clase solo conecta las piezas.
//
// Estructura modular de la app:
//   - data/model/        → Modelos de datos (UserCredentials, DatosProducto, etc.)
//   - data/network/      → API Retrofit y cliente HTTP
//   - viewmodel/         → Lógica de negocio (VendingViewModel)
//   - navigation/        → Grafo de navegación (AppNavigation)
//   - ui/components/     → Componentes reutilizables (campos, botones, etc.)
//   - ui/screens/        → Una pantalla por archivo
//   - ui/theme/          → Tema, colores y tipografía
// ============================================================================

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Leemos las preferencias guardadas de la sesión anterior
        val prefs = getSharedPreferences("vending_prefs", Context.MODE_PRIVATE)
        val savedUser = prefs.getString("username", null)    // Usuario guardado (o null si no hay sesión)
        val savedRol = prefs.getString("rol", null)          // Rol guardado (o null)
        val savedTheme = prefs.getBoolean("is_dark_mode", false)  // Tema guardado (false = claro)

        setContent {
            // Estado reactivo del tema: al cambiarlo se recompone toda la UI
            var isDarkMode by remember { mutableStateOf(savedTheme) }

            // Definimos el esquema de colores según el modo actual
            val colorScheme = if (isDarkMode) {
                // Modo oscuro: fondos oscuros, texto claro
                darkColorScheme(
                    primary = Color(0xFF90CAF9),
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E1E),
                    onSurface = Color.White,
                    onBackground = Color.White
                )
            } else {
                // Modo claro: fondos blancos, texto oscuro
                lightColorScheme(
                    primary = AccentBlue,
                    background = Color.White,
                    surface = Color(0xFFF7F7F7),
                    onSurface = Color.Black,
                    onBackground = Color.Black
                )
            }

            // Aplicamos el tema y lanzamos la navegación
            MaterialTheme(colorScheme = colorScheme) {
                AppNavigation(isDarkMode, savedUser, savedRol) { newTheme ->
                    // Callback cuando el usuario cambia el tema desde el menú
                    isDarkMode = newTheme
                    prefs.edit().putBoolean("is_dark_mode", newTheme).apply()
                }
            }
        }
    }
}