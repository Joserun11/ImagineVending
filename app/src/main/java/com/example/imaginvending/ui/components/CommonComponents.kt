package com.example.imaginvending.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.imaginvending.data.model.AccentBlue

// ============================================================================
// COMPONENTES UI REUTILIZABLES
// ============================================================================
//
// Este archivo contiene los componentes visuales que se reutilizan en varias
// pantallas de la aplicación. Centralizarlos aquí evita duplicar código y
// facilita cambiar el aspecto de toda la app desde un solo lugar.
// ============================================================================

// ============================================================================
// CAMPO DE TEXTO PERSONALIZADO
// Usado en: LoginScreen (campo de usuario y contraseña)
// ============================================================================

/**
 * Campo de entrada de texto con estilo corporativo.
 * Soporta modo contraseña con botón para mostrar/ocultar el texto.
 *
 * @param label Etiqueta que se muestra encima del campo (ej: "USUARIO", "CONTRASEÑA")
 * @param value Valor actual del campo
 * @param isPass Si es true, oculta el texto con puntos (modo contraseña)
 * @param passVisible Si es true y isPass es true, muestra el texto en claro
 * @param onTogglePass Callback para alternar la visibilidad de la contraseña
 * @param keyboardOptions Opciones del teclado (tipo de acción IME, etc.)
 * @param keyboardActions Acciones del teclado (qué hacer al pulsar "Siguiente" o "Hecho")
 * @param onValueChange Callback cuando el usuario modifica el texto
 */
@Composable
fun CustomInputLight(
    label: String,
    value: String,
    isPass: Boolean = false,
    passVisible: Boolean = false,
    onTogglePass: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onValueChange: (String) -> Unit
) {
    Column {
        // Etiqueta superior en mayúsculas con color de acento
        Text(
            label.uppercase(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        // Campo de texto con borde sutil y fondo de superficie
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Gray.copy(0.2f), RoundedCornerShape(4.dp)),
            // Si es contraseña y no está visible, muestra puntos en lugar de texto
            visualTransformation = if (isPass && !passVisible) PasswordVisualTransformation()
            else VisualTransformation.None,
            // Icono de ojo para alternar visibilidad de la contraseña
            trailingIcon = {
                if (isPass) {
                    IconButton(onClick = { onTogglePass?.invoke() }) {
                        Icon(
                            if (passVisible) Icons.Default.Visibility
                            else Icons.Default.VisibilityOff,
                            contentDescription = null
                        )
                    }
                }
            },
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = true,
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )
    }
}

// ============================================================================
// BLOQUE DE MENÚ PRINCIPAL
// Usado en: MenuPrincipalScreen (botones de "REPONER MÁQUINA", "REGISTRAR PEDIDO", etc.)
// ============================================================================

/**
 * Bloque rectangular con icono, título y subtítulo que actúa como botón del menú principal.
 *
 * @param icon Icono Material que se muestra a la izquierda
 * @param title Título principal del bloque (ej: "REPONER MÁQUINA")
 * @param subtitle Subtítulo descriptivo (ej: "Inventario")
 * @param onClick Acción al pulsar el bloque
 */
@Composable
fun MenuBlockLight(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, Color.Gray.copy(0.1f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, color = Color.Gray, fontSize = 11.sp)
        }
    }
}

// ============================================================================
// BOTÓN INFERIOR RECTANGULAR
// Usado en: MenuPrincipalScreen (botones de "HISTORIAL" y "PERFIL" en la parte inferior)
// ============================================================================

/**
 * Botón cuadrado/rectangular con icono y texto centrados verticalmente.
 * Se usa en la barra inferior del menú principal.
 *
 * @param icon Icono Material que se muestra arriba del texto
 * @param text Texto del botón (ej: "HISTORIAL", "PERFIL")
 * @param modifier Modificador para controlar el tamaño/peso en el layout
 * @param onClick Acción al pulsar el botón
 */
@Composable
fun BottomRectButtonLight(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(65.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, Color.Gray.copy(0.1f), RoundedCornerShape(8.dp))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// ============================================================================
// FILA DE DETALLE SIMPLE
// Usado en: DetallesProductoScreen (filas de "Precio", "Coste Cliente", "Stock")
// ============================================================================

/**
 * Fila horizontal con un icono, una etiqueta descriptiva y un valor.
 * Se usa para mostrar datos tipo clave-valor en la pantalla de detalles.
 *
 * @param icon Icono Material que se muestra a la izquierda
 * @param label Etiqueta descriptiva (ej: "Precio", "Stock")
 * @param value Valor a mostrar (ej: "1.00€", "24 unidades")
 */
@Composable
fun DetailRowSimple(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AccentBlue, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, fontSize = 12.sp, color = Color.Gray)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
