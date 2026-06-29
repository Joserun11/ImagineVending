package com.example.imaginvending.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EuroSymbol
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.data.model.AccentBlue
import com.example.imaginvending.data.model.Articulo
import com.example.imaginvending.ui.components.DetailRowSimple

// ============================================================================
// PANTALLA DE DETALLES DE PRODUCTO
// ============================================================================
//
// Muestra la información completa de un artículo consultado por el
// Administrador tras escanear su código de barras.
//
// Datos mostrados (todos reales de FactuSol, tabla F_ART):
//   - Nombre (DESART)
//   - Familia (FAMART)
//   - Código EAN (EANART)
//   - Precio de coste (PCOART)
//   - Stock actual (STOART)
//
// Si el artículo es null (EAN no encontrado en caché), muestra un mensaje
// de "artículo no encontrado" con opción de volver y escanear de nuevo.
// ============================================================================

@Composable
fun DetallesProductoScreen(
    navController: NavController,
    articulo: Articulo?      // Artículo real de FactuSol (o null si no se encontró)
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE) }
    val user = prefs.getString("username", "Admin") ?: "Admin"
    val rol = prefs.getString("rol", "Operador") ?: "Operador"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(24.dp)
    ) {
        // Etiqueta de sección
        Text(
            "CONSULTA DE ARTÍCULO",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AccentBlue,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(12.dp))

        if (articulo != null) {
            // ── NOMBRE Y FAMILIA ──────────────────────────────────────────────
            Text(
                articulo.nombre,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "Familia: ${articulo.familia}",
                fontSize = 14.sp,
                color = Color.Gray
            )

            Spacer(Modifier.height(28.dp))

            // ── TARJETA DE DATOS ECONÓMICOS Y DE STOCK ────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                    .border(1.dp, Color.Gray.copy(0.1f), RoundedCornerShape(12.dp))
                    .padding(20.dp)
            ) {
                // Código EAN del artículo
                DetailRowSimple(
                    Icons.Default.QrCode,
                    "Código EAN",
                    articulo.ean ?: "Sin código de barras"
                )
                Spacer(Modifier.height(20.dp))

                // Precio de coste
                DetailRowSimple(
                    Icons.Default.EuroSymbol,
                    "Precio de coste",
                    "${"%.2f".format(articulo.precioCoste)} €"
                )
                Spacer(Modifier.height(20.dp))

                // Stock actual
                DetailRowSimple(
                    Icons.Default.Inventory,
                    "Stock disponible",
                    "${articulo.stock.toInt()} unidades"
                )
            }

        } else {
            // ── ARTÍCULO NO ENCONTRADO EN CACHÉ ──────────────────────────────
            Box(
                Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.QrCode,
                        null,
                        modifier = Modifier.size(64.dp),
                        tint = Color.Gray.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Artículo no encontrado",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray
                    )
                    Text(
                        "El código escaneado no existe\nen el catálogo de FactuSol.",
                        fontSize = 14.sp,
                        color = Color.Gray.copy(0.7f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // ── BOTÓN: Volver al panel ────────────────────────────────────────────
        Button(
            onClick = {
                navController.navigate("menu/$user/$rol") {
                    popUpTo("menu/$user/$rol") { inclusive = true }
                }
            },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("VOLVER AL PANEL", color = Color.White, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(20.dp))
    }
}
