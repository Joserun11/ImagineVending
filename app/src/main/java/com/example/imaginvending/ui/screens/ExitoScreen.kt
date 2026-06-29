package com.example.imaginvending.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.data.model.AccentBlue
import com.example.imaginvending.data.model.SuccessTeal

// ============================================================================
// PANTALLA DE ÉXITO (Operación Completada)
// ============================================================================
//
// Se muestra tras completar exitosamente una operación (reposición o pedido).
// Presenta un icono grande de check verde y un botón para volver al menú.
//
// Esta pantalla es puramente informativa — confirma al operario que sus
// datos se han enviado correctamente al servidor.
// ============================================================================

@Composable
fun ExitoScreen(navController: NavController) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Icono grande de éxito (check verde)
        Icon(
            Icons.Default.CheckCircle, null,
            modifier = Modifier.size(150.dp),
            tint = SuccessTeal
        )

        // Mensaje de confirmación
        Text(
            "¡Completado!",
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(50.dp))

        // Botón para volver al menú principal
        Button(
            onClick = {
                navController.popBackStack("menu/{username}/{rol}", inclusive = false)
            },
            Modifier.width(220.dp).height(60.dp),
            colors = ButtonDefaults.buttonColors(AccentBlue),
            shape = RoundedCornerShape(30.dp)
        ) {
            Text("VOLVER AL MENÚ", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
