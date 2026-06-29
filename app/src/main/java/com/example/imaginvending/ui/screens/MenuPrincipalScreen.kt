package com.example.imaginvending.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.R
import com.example.imaginvending.data.model.ErrorRed
import com.example.imaginvending.navigation.findActivity
import com.example.imaginvending.navigation.navigateSafe
import com.example.imaginvending.ui.components.BottomRectButtonLight
import com.example.imaginvending.ui.components.MenuBlockLight

// ============================================================================
// PANTALLA DE MENÚ PRINCIPAL (Panel de Control)
// ============================================================================
//
// Es la pantalla central de la aplicación tras el login. Muestra:
//   - Cabecera con el nombre del usuario, su rol y el logo de la empresa
//   - Botón de cambio de tema (claro/oscuro)
//   - Bloques de operaciones según el rol:
//       * REPONER MÁQUINA (todos los roles)
//       * REGISTRAR PEDIDO (todos los roles)
//       * CONSULTAR ARTÍCULO (solo Administrador)
//   - Barra inferior con accesos a HISTORIAL y PERFIL
//
// Al pulsar el botón "Atrás" del sistema, se muestra un diálogo de
// confirmación para cerrar la aplicación.
// ============================================================================

@Composable
fun MenuPrincipal(
    navController: NavController,
    username: String,
    rol: String,
    isDarkMode: Boolean,
    onThemeChange: (Boolean) -> Unit
) {
    var showExitDialog by remember { mutableStateOf(false) }
    val activity = LocalContext.current.findActivity()

    // Interceptamos el botón "Atrás" para mostrar diálogo de confirmación
    BackHandler { showExitDialog = true }

    // --- DIÁLOGO DE CONFIRMACIÓN PARA SALIR ---
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("¿Salir?") },
            text = { Text("Se cerrará la aplicación.") },
            confirmButton = {
                TextButton(onClick = { activity?.finish() }) {
                    Text("SALIR", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("CANCELAR")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        // --- BOTÓN DE CAMBIO DE TEMA (esquina superior derecha) ---
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(
                onClick = { onThemeChange(!isDarkMode) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- CABECERA: Título, nombre del usuario, rol y logo ---
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(end = 80.dp)
            ) {
                Text(
                    "PANEL DE CONTROL",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    "Bienvenido/a, $username",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(rol, color = Color.Gray, fontSize = 12.sp)
            }
            Image(
                painter = painterResource(id = R.drawable.logo_empresa),
                contentDescription = null,
                modifier = Modifier.size(60.dp).align(Alignment.CenterEnd)
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // --- SECCIÓN DE OPERACIONES ---
        Text(
            "OPERACIONES",
            color = Color.Gray,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Botón: Reponer Máquina (disponible para todos los roles)
            MenuBlockLight(Icons.Default.Build, "REPONER MÁQUINA", "Inventario") {
                navController.navigateSafe("seleccion_maquina")
            }

            // Botón: Registrar Pedido — navega a selección de proveedor
            MenuBlockLight(Icons.Default.ShoppingCart, "REGISTRAR PEDIDO", "Pedidos a proveedor") {
                navController.navigateSafe("seleccion_proveedor")
            }

            // Botón: Consultar Artículo (solo visible para Administradores)
            if (rol == "Administrador") {
                MenuBlockLight(Icons.Default.Inventory, "CONSULTAR ARTÍCULO", "Stock y Precios") {
                    navController.navigateSafe("escaneo_consulta")
                }
            }
        }

        // Espaciador flexible para empujar los botones inferiores al fondo
        Spacer(modifier = Modifier.weight(1f))

        // --- BARRA INFERIOR: Historial y Perfil ---
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BottomRectButtonLight(Icons.Default.Restore, "HISTORIAL", Modifier.weight(1f)) {
                navController.navigateSafe("historial/$username/$rol")
            }
            BottomRectButtonLight(Icons.Default.AccountBox, "PERFIL", Modifier.weight(1f)) {
                navController.navigateSafe("perfil/$username/$rol")
            }
        }
    }
}
