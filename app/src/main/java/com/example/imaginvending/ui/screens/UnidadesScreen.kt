package com.example.imaginvending.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.R
import com.example.imaginvending.data.model.*

// ============================================================================
// PANTALLA DE SELECCIÓN DE CANTIDAD (Unidades)
// ============================================================================
//
// Se muestra después de escanear un código de barras válido (encontrado en caché).
// Muestra los datos reales del artículo descargado de FactuSol:
//   - Nombre (DESART)
//   - Familia (FAMART)
//   - Precio de coste (PCOART) — informativo
//
// El usuario selecciona la cantidad con +/- y confirma para añadir el
// producto a la lista activa (reposición o pedido).
// ============================================================================

@Composable
fun UnidadesScreen(
    navController: NavController,
    lista: MutableList<ProductoEscaneado>,
    articulo: Articulo?,         // Artículo real de FactuSol (puede ser null si no se encontró)
    esReposicion: Boolean
) {
    // Estado local: cantidad seleccionada (por defecto 1)
    var cant by remember { mutableStateOf("1") }

    Box(Modifier.fillMaxSize()) {
        // Fondo: imagen de máquina desenfocada
        Image(
            painterResource(R.drawable.fondo_maquina),
            null,
            Modifier.fillMaxSize().blur(25.dp),
            contentScale = ContentScale.Crop
        )

        // Panel inferior con los datos del artículo
        Surface(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.72f),
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            Column(
                Modifier.padding(30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Etiqueta del modo
                Text(
                    text = if (esReposicion) "Añadiendo a reposición" else "Añadiendo a pedido",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (esReposicion) SuccessTeal else AccentBlue,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.height(20.dp))

                // Nombre del artículo real de FactuSol
                Text(
                    text = articulo?.nombre ?: "Artículo no encontrado",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Familia/categoría
                if (articulo != null) {
                    Surface(
                        color = (if (esReposicion) SuccessTeal else AccentBlue).copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(top = 10.dp)
                    ) {
                        Text(
                            text = "Familia: ${articulo.familia}",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (esReposicion) SuccessTeal else AccentBlue
                        )
                    }

                    // Precio de coste informativo
                    Text(
                        text = "P. coste: ${"%.2f".format(articulo.precioCoste)} €",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Divider(Modifier.padding(vertical = 28.dp), color = Color.Gray.copy(0.1f))

                // ── SELECTOR DE CANTIDAD ──────────────────────────────────────
                Text("CANTIDAD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.border(1.5.dp, Color.Gray.copy(0.2f), RoundedCornerShape(12.dp))
                ) {
                    IconButton(onClick = {
                        val n = cant.toIntOrNull() ?: 1
                        if (n > 1) cant = (n - 1).toString()
                    }) {
                        Icon(Icons.Default.Remove, null, tint = AccentBlue, modifier = Modifier.size(30.dp))
                    }

                    BasicTextField(
                        value = cant,
                        onValueChange = { if (it.all { c -> c.isDigit() } && it.isNotEmpty()) cant = it },
                        textStyle = TextStyle(
                            textAlign = TextAlign.Center,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.width(100.dp)
                    )

                    IconButton(onClick = {
                        val n = cant.toIntOrNull() ?: 0
                        cant = (n + 1).toString()
                    }) {
                        Icon(Icons.Default.Add, null, tint = AccentBlue, modifier = Modifier.size(30.dp))
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // ── CONFIRMAR Y AÑADIR ────────────────────────────────────────
                Button(
                    onClick = {
                        if (articulo != null) {
                            lista.add(
                                ProductoEscaneado(
                                    codigo = articulo.codigo,
                                    nombre = articulo.nombre,
                                    cantidad = cant.toIntOrNull() ?: 1
                                )
                            )
                        }
                        navController.popBackStack()
                    },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(16.dp),
                    enabled = articulo != null
                ) {
                    Text("CONFIRMAR Y AÑADIR", color = Color.White, fontWeight = FontWeight.Bold)
                }

                // ── CANCELAR ──────────────────────────────────────────────────
                TextButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    Text("CANCELAR ESCANEO", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
