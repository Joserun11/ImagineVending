package com.example.imaginvending.ui.screens

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.R
import com.example.imaginvending.data.model.AccentBlue
import com.example.imaginvending.ui.components.CustomInputLight
import com.example.imaginvending.viewmodel.VendingViewModel

// ============================================================================
// PANTALLA DE LOGIN
// ============================================================================
//
// Pantalla inicial de la aplicación donde el operario introduce sus
// credenciales (usuario y contraseña) para acceder al sistema.
//
// Flujo:
//   1. El usuario rellena los campos de usuario y contraseña
//   2. Al pulsar "ENTRAR", se llama a viewModel.loginYDescargarDatos()
//   3. Si es correcto → navega al menú principal y guarda la sesión
//   4. Si es incorrecto → navega a la pantalla de error
//
// La sesión se guarda en SharedPreferences para recordar al usuario
// y no pedir login cada vez que se abre la app.
// ============================================================================

@Composable
fun LoginScreen(navController: NavController, viewModel: VendingViewModel) {
    // Estado local de los campos del formulario
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Logo de la empresa
        Image(
            painter = painterResource(id = R.drawable.logo_empresa),
            contentDescription = null,
            modifier = Modifier.size(120.dp).padding(bottom = 16.dp),
            contentScale = ContentScale.Fit
        )

        // Título de la app
        Text(
            "ImagineVending",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(40.dp))

        // Campo de usuario — al pulsar "Siguiente" en el teclado, salta a contraseña
        CustomInputLight(
            "Usuario", user,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
        ) { user = it }

        Spacer(modifier = Modifier.height(15.dp))

        // Campo de contraseña — al pulsar "Hecho" en el teclado, cierra el teclado
        CustomInputLight(
            "Contraseña", pass,
            isPass = true,
            passVisible = passVisible,
            onTogglePass = { passVisible = !passVisible },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
        ) { pass = it }

        Spacer(modifier = Modifier.height(40.dp))

        // Botón de login — inicia el proceso de autenticación
        Button(
            onClick = {
                isLoading = true
                viewModel.loginYDescargarDatos(user, pass,
                    onSuccess = { u, r ->
                        isLoading = false
                        // Guardamos la sesión del usuario en SharedPreferences
                        context.getSharedPreferences("vending_prefs", Context.MODE_PRIVATE)
                            .edit()
                            .putString("username", u)
                            .putString("rol", r)
                            .apply()
                        // Navegamos al menú principal eliminando el login del stack
                        navController.navigate("menu/$u/$r") {
                            popUpTo("login") { inclusive = true }
                        }
                    },
                    onError = { _ ->
                        isLoading = false
                        navController.navigate("login_error")
                    }
                )
            },
            modifier = Modifier.fillMaxWidth().height(55.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
            shape = RoundedCornerShape(4.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Text("ENTRAR", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
