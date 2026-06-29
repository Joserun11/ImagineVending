package com.example.imaginvending.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.data.model.AccentBlue
import com.example.imaginvending.data.model.Cliente
import com.example.imaginvending.viewmodel.VendingViewModel

// ============================================================================
// PANTALLA DE SELECCIÓN DE MÁQUINA
// ============================================================================
//
// Muestra la lista de clientes de FactuSol (tabla F_CLI) que en el modelo
// de negocio representan las MÁQUINAS de vending.
//
// La lista se carga al login y se almacena en caché en VendingViewModel.
// Aquí solo se muestra y filtra por búsqueda.
//
// Al confirmar la selección, llama a onMaquinaConfirmada(cliente) para
// que la navegación en AppNavigation guarde la máquina y abra el escáner.
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeleccionMaquinaScreen(
    navController: NavController,
    viewModel: VendingViewModel,
    onMaquinaConfirmada: (Cliente) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var maquinaSeleccionada by remember { mutableStateOf<Cliente?>(null) }
    val focusManager = LocalFocusManager.current

    // Filtramos la lista de clientes por nombre, domicilio o ciudad
    val clientesFiltrados = viewModel.listaClientes.filter { cliente ->
        searchQuery.isBlank() ||
                cliente.nombre.contains(searchQuery, ignoreCase = true) ||
                cliente.domicilio.contains(searchQuery, ignoreCase = true) ||
                cliente.poblacion.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),

        topBar = {
            Surface(shadowElevation = 4.dp) {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text(
                        "Seleccionar Máquina",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "${viewModel.listaClientes.size} máquinas disponibles",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar por nombre o ubicación...") },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = AccentBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }
        },

        bottomBar = {
            Surface(shadowElevation = 16.dp, color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.padding(24.dp).navigationBarsPadding()) {
                    Button(
                        onClick = {
                            maquinaSeleccionada?.let { onMaquinaConfirmada(it) }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        enabled = maquinaSeleccionada != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                    ) {
                        Text("CONFIRMAR Y EMPEZAR", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    TextButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        Text("CANCELAR", color = Color.Gray, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

    ) { paddingValues ->

        // ── LISTA DE CLIENTES/MÁQUINAS ────────────────────────────────────────
        when {
            viewModel.isCargandoDatos.value -> {
                // Mostramos spinner mientras se descarga de FactuSol
                Box(
                    Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AccentBlue)
                        Spacer(Modifier.height(16.dp))
                        Text("Descargando máquinas de FactuSol...", color = Color.Gray)
                    }
                }
            }

            clientesFiltrados.isEmpty() -> {
                Box(
                    Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (viewModel.listaClientes.isEmpty())
                            "Sin datos. Revisa la conexión e inicia sesión de nuevo."
                        else
                            "No hay máquinas con ese nombre.",
                        color = Color.Gray
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(clientesFiltrados) { cliente ->
                        val isSelected = cliente == maquinaSeleccionada
                        val ubicacion = listOf(cliente.domicilio, cliente.poblacion)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")

                        // Tarjeta seleccionable
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    maquinaSeleccionada = cliente
                                    focusManager.clearFocus()
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) AccentBlue.copy(alpha = 0.08f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) AccentBlue else Color.Gray.copy(0.2f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Icono de máquina
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(
                                            if (isSelected) AccentBlue else Color.Gray.copy(0.1f),
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Kitchen, null,
                                        tint = if (isSelected) Color.White else Color.Gray
                                    )
                                }
                                Spacer(Modifier.width(16.dp))

                                Column(Modifier.weight(1f)) {
                                    Text(
                                        cliente.nombre,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = if (isSelected) AccentBlue
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (ubicacion.isNotBlank()) {
                                        Text(
                                            ubicacion,
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    // Código del cliente (útil para depuración)
                                    Text(
                                        "Cód: ${cliente.codigo}",
                                        fontSize = 11.sp,
                                        color = Color.Gray.copy(alpha = 0.6f)
                                    )
                                }

                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, null, tint = AccentBlue)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
