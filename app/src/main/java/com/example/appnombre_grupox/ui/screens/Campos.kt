package ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp

@Composable
fun Campo(etiqueta: String, valor: String, cambio: (String) -> Unit, error: String? = null,
          tipo: KeyboardType = KeyboardType.Text, editable: Boolean = true) {
    var visible by remember { mutableStateOf(false) }
    val secreto = tipo == KeyboardType.Password
    OutlinedTextField(
        value = valor, onValueChange = cambio, singleLine = true, readOnly = !editable,
        modifier = Modifier.fillMaxWidth(), label = { Text(etiqueta) },
        isError = error != null, keyboardOptions = KeyboardOptions(keyboardType = tipo),
        visualTransformation = if (secreto && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = {
            if (secreto) TextButton(onClick = { visible = !visible }) { Text(if (visible) "Ocultar" else "Ver") }
            else if (error != null) Text("⚠", color = MaterialTheme.colorScheme.error)
        }
    )
    AnimatedVisibility(error != null) {
        Text("⚠  ${error.orEmpty()}", color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp))
    }
}
