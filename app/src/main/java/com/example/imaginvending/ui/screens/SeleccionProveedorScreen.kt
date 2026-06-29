package com.example.imaginvending.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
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
import com.example.imaginvending.data.model.SuccessTeal
import com.example.imaginvending.data.model.Proveedor
import com.example.imaginvending.viewmodel.VendingViewModel

// ============================================================================
// PANTALLA DE SELECCIÓN DE PROVEEDOR
// ============================================================================
//
// Muestra la lista de proveedores de FactuSol (tabla F_PRO), cargada al
// login en la caché del ViewModel.
//
// Diseño idéntico a SeleccionMaquinaScreen pero con color verde (SuccessTeal)
// para diferenciar visualmente que estamos en el flujo de PEDIDO (no reposición).
//
// Al confirmar, llama a onProveedorConfirmado(proveedor) para guardar la
// selección en AppNavigation y abrir el escáner de pedido.
//
// NOTA: La escritura del pedido en FactuSol está pendiente de confirmar
// la tabla (F_LPP vs F_LFA). Por ahora solo se registra en historial local.
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeleccionProveedorScreen(
    navController: NavController,
    viewModel: VendingViewModel,
    onProveedorConfirmado: (Proveedor) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var proveedorSeleccionado by remember { mutableStateOf<Proveedor?>(null) }
    val focusManager = LocalFocusManager.current

    // Filtramos por nombre, domicilio o ciudad
    val proveedoresFiltrados = viewModel.listaProveedores.filter { prov ->
        searchQuery.isBlank() ||
                prov.nombre.contains(searchQuery, ignoreCase = true) ||
                prov.domicilio.contains(searchQuery, ignoreCase = true) ||
                prov.poblacion.contains(searchQuery, ignoreCase = true)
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
                        "Seleccionar Proveedor",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "${viewModel.listaProveedores.size} proveedores disponibles",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar proveedor...") },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = SuccessTeal) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedIndicatorColor = SuccessTeal,
                            cursorColor = SuccessTeal
                        )
                    )
                }
            }
        },

        bottomBar = {
            Surface(shadowElevation = 16.dp, color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.padding(24.dp).navigationBarsPadding()) {
                    // Aviso de que la escritura en FactuSol está pendiente
                    if (proveedorSeleccionado != null) {
                        Surface(
                            color = SuccessTeal.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            Text(
                                "Los artículos escaneados se registrarán en el historial local.\nLa integración con FactuSol estará disponible próximamente.",
                                fontSize = 11.sp,
                                color = SuccessTeal,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            proveedorSeleccionado?.let { onProveedorConfirmado(it) }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        enabled = proveedorSeleccionado != null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessTeal)
                    ) {
                        Text("CONFIRMAR Y ESCANEAR", fontWeight = FontWeight.Bold, color = Color.White)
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

        when {
            viewModel.isCargandoDatos.value -> {
                Box(
                    Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = SuccessTeal)
                        Spacer(Modifier.height(16.dp))
                        Text("Descargando proveedores de FactuSol...", color = Color.Gray)
                    }
                }
            }

            proveedoresFiltrados.isEmpty() -> {
                Box(
                    Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (viewModel.listaProveedores.isEmpty())
                            "Sin datos. Revisa la conexión e inicia sesión de nuevo."
                        else
                            "No hay proveedores con ese nombre.",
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
                    items(proveedoresFiltrados) { proveedor ->
                        val isSelected = proveedor == proveedorSeleccionado
                        val ubicacion = listOf(proveedor.domicilio, proveedor.poblacion)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    proveedorSeleccionado = proveedor
                                    focusManager.clearFocus()
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) SuccessTeal.copy(alpha = 0.08f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) SuccessTeal else Color.Gray.copy(0.2f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Icono de empresa/proveedor
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(
                                            if (isSelected) SuccessTeal else Color.Gray.copy(0.1f),
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Business, null,
                                        tint = if (isSelected) Color.White else Color.Gray
                                    )
                                }
                                Spacer(Modifier.width(16.dp))

                                Column(Modifier.weight(1f)) {
                                    Text(
                                        proveedor.nombre,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = if (isSelected) SuccessTeal
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (ubicacion.isNotBlank()) {
                                        Text(ubicacion, fontSize = 12.sp, color = Color.Gray)
                                    }
                                    Text(
                                        "Cód: ${proveedor.codigo}",
                                        fontSize = 11.sp,
                                        color = Color.Gray.copy(alpha = 0.6f)
                                    )
                                }

                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, null, tint = SuccessTeal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
