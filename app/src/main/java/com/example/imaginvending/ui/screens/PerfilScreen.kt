package com.example.imaginvending.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.data.model.ErrorRed

// ============================================================================
// PANTALLA DE PERFIL DE USUARIO
// ============================================================================
//
// Muestra la información del usuario actualmente conectado:
//   - Avatar con icono de persona
//   - Nombre del usuario
//   - Rol actual (Administrador / Operador)
//   - Botón para cerrar sesión (borra SharedPreferences y vuelve al login)
//   - Botón para volver al panel principal
//
// Al cerrar sesión se borran las preferencias guardadas, por lo que
// la próxima vez que se abra la app se pedirá login de nuevo.
// ============================================================================

@Composable
fun PerfilScreen(navController: NavController, username: String, rol: String) {
    val context = LocalContext.current
    var showLogoutDialog by remember { mutableStateOf(false) }

    // --- DIÁLOGO DE CONFIRMACIÓN DE CIERRE DE SESIÓN ---
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("¿Cerrar sesión?", fontWeight = FontWeight.Bold) },
            text = { Text("Se borrarán tus datos de acceso rápido.") },
            confirmButton = {
                TextButton(onClick = {
                    // Borramos todos los datos guardados de la sesión
                    context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE)
                        .edit().clear().apply()
                    // Navegamos al login limpiando todo el stack de navegación
                    navController.navigate("login") { popUpTo(0) }
                }) {
                    Text("CERRAR SESIÓN", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("CANCELAR") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(25.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))

        // --- AVATAR DEL USUARIO ---
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color.Gray.copy(0.2f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Person, null,
                modifier = Modifier.size(60.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(24.dp))

        // --- NOMBRE DEL USUARIO ---
        Text(
            username,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(40.dp))

        // --- TARJETA CON EL ROL ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                .padding(20.dp)
        ) {
            Text("Rol actual:", fontSize = 12.sp, color = Color.Gray)
            Text(
                rol,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.weight(1f))

        // --- BOTÓN: Cerrar sesión ---
        Button(
            onClick = { showLogoutDialog = true },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            colors = ButtonDefaults.buttonColors(ErrorRed),
            shape = RoundedCornerShape(30.dp)
        ) {
            Text("CERRAR SESIÓN", color = Color.White, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(15.dp))

        // --- BOTÓN: Volver al panel ---
        OutlinedButton(
            onClick = { navController.popBackStack() },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(30.dp)
        ) {
            Text("VOLVER AL PANEL", color = Color.Gray, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(20.dp))
    }
}
