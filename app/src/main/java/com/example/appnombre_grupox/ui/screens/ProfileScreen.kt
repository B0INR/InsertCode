package ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.appnombre_grupox.R
import negocio.*
import viewmodel.*

@Composable
fun ProfileScreen(e: Estado, vm: ComercialViewModel) {
    val usuario = e.usuario ?: return
    val permiso = Permisos.para(usuario)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Mi perfil", style = MaterialTheme.typography.headlineSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.marca), null, Modifier.size(58.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(usuario.nombre, style = MaterialTheme.typography.titleLarge)
                Text(usuario.correo)
                Text(usuario.rol, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (e.editarPerfil) {
            var nombre by rememberSaveable { mutableStateOf(usuario.nombre.orEmpty()) }
            var telefono by rememberSaveable { mutableStateOf(usuario.telefono.orEmpty()) }
            val en = Reglas.corto(nombre, 2, 60)
            val et = Reglas.telefono(telefono)
            Campo("Nombre", nombre, { nombre = it }, en)
            Campo("Teléfono opcional", telefono, { telefono = it }, et, KeyboardType.Phone)
            Button(onClick = { vm.guardarPerfil(nombre, telefono) },
                enabled = !e.ocupado && en == null && et == null, modifier = Modifier.fillMaxWidth()) {
                Text("Guardar cambios")
            }
            TextButton(onClick = { vm.editarPerfil(false) }) { Text("Cancelar edición") }
        } else {
            Text(usuario.telefono.ifBlank { "Sin teléfono registrado" })
            Button(onClick = { vm.editarPerfil(true) }) { Text("Editar perfil") }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Acciones permitidas", style = MaterialTheme.typography.titleMedium)
                Text("• Consultar pedidos y rutas")
                permiso.acciones().forEach { Text("• " + tituloAccion(it)) }
                if (permiso.administrar()) Text("• Administrar roles y permisos")
            }
        }
        if (permiso.administrar() && !e.editarPerfil) {
            Button(onClick = vm::administrar, enabled = !e.ocupado, modifier = Modifier.fillMaxWidth()) {
                Text("Usuarios y permisos")
            }
        }
        OutlinedButton(onClick = { vm.navegar("Dashboard") }) { Text("Volver al inicio") }
        TextButton(onClick = { vm.cerrar() }, enabled = !e.ocupado) {
            Text("Cerrar sesión", color = MaterialTheme.colorScheme.error)
        }
    }
}
