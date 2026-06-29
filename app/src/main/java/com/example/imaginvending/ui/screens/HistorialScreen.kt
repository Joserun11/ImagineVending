package com.example.imaginvending.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.imaginvending.data.model.AccentBlue
import com.example.imaginvending.data.model.ErrorRed
import com.example.imaginvending.data.model.SuccessTeal
import com.example.imaginvending.viewmodel.VendingViewModel
import java.util.*

// ============================================================================
// PANTALLA DE HISTORIAL DE OPERACIONES
// ============================================================================
//
// Muestra un listado de todas las operaciones realizadas (reposiciones,
// pedidos, etc.) con capacidad de filtrado:
//
//   - FILTRO POR FECHA: Botón de calendario que abre un DatePickerDialog
//   - FILTRO POR TEXTO: Campo de búsqueda por tipo o trabajador
//   - FILTRO POR ROL: Los Operadores solo ven sus propias operaciones;
//                      los Administradores ven todo
//
// Cada operación se muestra en una tarjeta con:
//   - Icono de color según el tipo (verde = reposición, azul = pedido)
//   - Tipo de operación, nombre del trabajador
//   - Detalle adicional y fecha
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialScreen(
    navController: NavController,
    username: String,
    rol: String,
    viewModel: VendingViewModel
) {
    var queryText by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf("") }
    val context = LocalContext.current

    // --- LÓGICA DE FILTRADO ---
    // Administradores ven todo el historial; Operadores solo ven sus operaciones
    val historialFiltrado = (
            if (rol == "Administrador") viewModel.historial
            else viewModel.historial.filter { it.trabajador == username }
            ).filter {
            // Filtramos por texto (tipo u operador) y por fecha si hay una seleccionada
            val matchesText = it.tipo.contains(queryText, true) ||
                    it.trabajador.contains(queryText, true)
            val matchesDate = if (selectedDate.isEmpty()) true else it.fecha == selectedDate
            matchesText && matchesDate
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // --- CABECERA ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(AccentBlue.copy(alpha = 0.05f))
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column {
                Text(
                    "HISTORIAL DE ACTIVIDAD",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentBlue,
                    letterSpacing = 1.5.sp
                )
                Text(
                    "Operaciones",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // --- BARRA DE FILTROS: Botón de fecha + campo de búsqueda ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Botón de filtro por fecha (abre DatePickerDialog nativo)
            FilledIconButton(
                onClick = {
                    val cal = Calendar.getInstance()
                    android.app.DatePickerDialog(context, { _, y, m, d ->
                        selectedDate = String.format(Locale.getDefault(), "%02d/%02d/%d", d, m + 1, y)
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                },
                modifier = Modifier.size(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (selectedDate.isEmpty()) AccentBlue else SuccessTeal
                )
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, tint = Color.White)
            }

            Spacer(Modifier.width(12.dp))

            // Campo de búsqueda por texto
            OutlinedTextField(
                value = queryText,
                onValueChange = { queryText = it },
                placeholder = { Text("Buscar...", fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = AccentBlue) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedIndicatorColor = Color.Gray.copy(0.2f)
                )
            )
        }

        // --- CHIP DE FILTRO DE FECHA ACTIVO ---
        // Se muestra solo cuando hay una fecha seleccionada, con opción de borrarla
        if (selectedDate.isNotEmpty()) {
            Surface(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                color = SuccessTeal.copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.FilterAlt, null, modifier = Modifier.size(14.dp), tint = SuccessTeal)
                    Text(
                        " Viendo solo el: $selectedDate",
                        fontSize = 12.sp,
                        color = SuccessTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    // Icono para borrar el filtro de fecha
                    Icon(
                        Icons.Default.Close, null,
                        modifier = Modifier.size(14.dp).clickable { selectedDate = "" },
                        tint = ErrorRed
                    )
                }
            }
        }

        // --- LISTA DE OPERACIONES ---
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (historialFiltrado.isEmpty()) {
                // Mensaje cuando no hay datos
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No hay datos para mostrar", color = Color.Gray, fontSize = 16.sp)
                    }
                }
            } else {
                items(historialFiltrado) { op ->
                    // Color según el tipo de operación
                    val colorBase = if (op.tipo.contains("Repo")) SuccessTeal else AccentBlue

                    // Tarjeta de cada operación
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colorBase.copy(alpha = 0.03f)),
                        border = BorderStroke(1.dp, colorBase.copy(alpha = 0.1f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Icono del tipo de operación
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(colorBase.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (op.tipo.contains("Repo")) Icons.Default.Refresh
                                    else Icons.Default.Inventory,
                                    null, tint = colorBase
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            // Información de la operación
                            Column(modifier = Modifier.weight(1f)) {
                                Text(op.tipo, fontWeight = FontWeight.ExtraBold, color = colorBase, fontSize = 14.sp)
                                Text(op.trabajador, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${op.detalleEtiqueta}: ${op.detalleValor}", fontSize = 12.sp, color = Color.Gray)
                            }
                            // Fecha e indicador de estado
                            Column(horizontalAlignment = Alignment.End) {
                                Text(op.fecha, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Box(Modifier.size(8.dp).background(colorBase, CircleShape))
                            }
                        }
                    }
                }
            }
        }

        // --- BOTÓN: Volver al panel ---
        Button(
            onClick = { navController.popBackStack() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
        ) {
            Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("VOLVER AL PANEL", fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
