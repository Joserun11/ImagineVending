package com.example.imaginvending.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.data.model.ErrorRed

// ============================================================================
// PANTALLA DE ERROR DE LOGIN
// ============================================================================
//
// Se muestra cuando el usuario introduce credenciales incorrectas.
// Presenta un icono rojo de error y un botón para reintentar que
// vuelve a la pantalla de login.
// ============================================================================

@Composable
fun ErrorLoginScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Icono circular rojo con una X grande
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(160.dp)
                .background(ErrorRed.copy(alpha = 0.1f), CircleShape)
        ) {
            Icon(Icons.Default.Close, null, modifier = Modifier.size(90.dp), tint = ErrorRed)
        }

        Spacer(Modifier.height(40.dp))

        // Título de error
        Text(
            "Acceso Denegado",
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF2D3142)
        )

        Spacer(Modifier.height(60.dp))

        // Botón para volver a intentar el login
        Button(
            onClick = { navController.popBackStack() },
            modifier = Modifier.fillMaxWidth().height(58.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("REINTENTAR", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
