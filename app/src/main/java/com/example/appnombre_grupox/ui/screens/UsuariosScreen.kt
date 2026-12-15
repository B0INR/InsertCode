package ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import data.remote.Modo
import negocio.FichaAcceso
import negocio.Permisos
import viewmodel.ComercialViewModel
import viewmodel.Estado

internal fun tituloAccion(accion: String) = when (accion) {
    Permisos.CREAR -> "Crear y cotizar pedidos"
    Permisos.PENDIENTES -> "Editar pedidos pendientes"
    Permisos.OTROS -> "Editar pedidos en ruta y entregados"
    Permisos.AVANZAR -> "Avanzar una etapa de entrega"
    Permisos.CORREGIR -> "Corregir estados o saltar etapas"
    Permisos.ELIMINAR -> "Eliminar pedidos"
    else -> accion
}

private fun rolVisible(rol: String) = if (rol == "ADMIN") "Administrador"
    else rol.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun UsuariosScreen(e: Estado, vm: ComercialViewModel) {
    val actor = e.usuario ?: return
    if (!Permisos.para(actor).administrar()) return
    var filtro by rememberSaveable { mutableStateOf("") }
    val seleccion = e.ficha
    if (seleccion != null) {
        key(seleccion.id, seleccion.revision) { EditarAcceso(seleccion, e.ocupado, vm) }
        return
    }
    val encontrados = e.usuarios.filter { u ->
        u.nombre.contains(filtro.trim(), true) || u.correo.contains(filtro.trim(), true) ||
            rolVisible(u.rol).contains(filtro.trim(), true)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Usuarios y permisos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(if (e.modo == Modo.LOCAL) "Solo aparecen las cuentas de este dispositivo."
                 else "Los cambios se aplican a las cuentas de este servidor.")
            Spacer(Modifier.height(12.dp))
            Campo("Buscar nombre, correo o rol", filtro, { filtro = it })
            Text("${encontrados.size} de ${e.usuarios.size} cuentas", Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (encontrados.isEmpty() && !e.ocupado) item {
            Text(if (filtro.isBlank()) "Pulsa Actualizar para volver a consultar las cuentas." else "No hay coincidencias.")
        }
        items(encontrados, key = { it.id }) { usuario ->
            val distinto = usuario.permisos.toSet() != Permisos.para(usuario.rol).acciones().toSet()
            Card(Modifier.fillMaxWidth().clickable(enabled = !usuario.protegido && !e.ocupado) {
                vm.seleccionar(usuario)
            }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(usuario.nombre, style = MaterialTheme.typography.titleMedium)
                    Text(usuario.correo, style = MaterialTheme.typography.bodyMedium)
                    Text((if (usuario.google) "Google" else "Correo") + " · " + rolVisible(usuario.rol) +
                        (if (distinto) " · Personalizado" else ""), color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelLarge)
                    Text(if (usuario.protegido) "Cuenta protegida" else "Editar permisos  ›",
                        color = if (usuario.protegido) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item { TextButton(onClick = { vm.navegar("Dashboard") }) { Text("Volver al inicio") } }
    }
}

@Composable
private fun EditarAcceso(ficha: FichaAcceso, ocupado: Boolean, vm: ComercialViewModel) {
    var rol by rememberSaveable { mutableStateOf(ficha.rol.toString()) }
    var permisos by rememberSaveable { mutableStateOf(ArrayList<String>(ficha.permisos)) }
    var desplegado by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    val esAdmin = rol == "ADMIN"
    val plantilla = Permisos.para(rol).acciones()
    val huboCambios = rol != ficha.rol || permisos.toSet() != ficha.permisos.toSet()
    val proveedor = if (ficha.google) "Google" else "Correo"

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = { vm.seleccionar(null) }, enabled = !ocupado) { Text("← Usuarios") }
        Text(ficha.nombre, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${ficha.correo} · $proveedor")
        Text("Rol de la cuenta", style = MaterialTheme.typography.titleMedium)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { desplegado = true }, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
                Text(rolVisible(rol) + "  ▾")
            }
            DropdownMenu(expanded = desplegado, onDismissRequest = { desplegado = false }) {
                Permisos.ROLES.forEach { opcion ->
                    DropdownMenuItem(text = { Text(rolVisible(opcion)) }, onClick = {
                        if (opcion != rol) {
                            rol = opcion
                            permisos = ArrayList(Permisos.para(opcion).acciones())
                        }
                        desplegado = false
                    })
                }
            }
        }
        if (esAdmin) {
            Text("Un administrador puede cambiar permisos de terceros y eliminar pedidos. Tiene todas las acciones activadas.",
                color = MaterialTheme.colorScheme.error)
        } else {
            Text("Cambiar de rol carga sus permisos iniciales. Puedes ajustar cada acción antes de guardar.",
                style = MaterialTheme.typography.bodyMedium)
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Permisos.ACCIONES.forEach { accion ->
                    val activo = accion in permisos
                    val habilitado = !esAdmin && !ocupado
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(
                        value = activo, enabled = habilitado, role = Role.Switch,
                        onValueChange = { conceder ->
                            val cambios = permisos.toMutableSet()
                            if (conceder) cambios.add(accion) else cambios.remove(accion)
                            if (accion == Permisos.CORREGIR && conceder) cambios.add(Permisos.AVANZAR)
                            if (accion == Permisos.AVANZAR && !conceder) cambios.remove(Permisos.CORREGIR)
                            permisos = ArrayList(Permisos.ACCIONES.filter { it in cambios })
                        }
                    ), verticalAlignment = Alignment.CenterVertically) {
                        Text(tituloAccion(accion), Modifier.weight(1f).padding(end = 10.dp))
                        Switch(checked = activo, onCheckedChange = null, enabled = habilitado)
                    }
                }
            }
        }
        if (permisos.isEmpty()) Text("Solo podrá consultar los pedidos.", color = MaterialTheme.colorScheme.secondary)
        if (!esAdmin) TextButton(onClick = { permisos = ArrayList(plantilla) },
            enabled = !ocupado && permisos.toSet() != plantilla.toSet()) {
            Text("Restablecer permisos del rol")
        }
        Button(modifier = Modifier.fillMaxWidth(), enabled = !ocupado && huboCambios,
            onClick = { confirmar = true }) { Text(if (ocupado) "Guardando…" else "Guardar permisos") }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !ocupado,
            onClick = { vm.seleccionar(null) }) { Text("Cancelar") }
    }
    if (confirmar) AlertDialog(
        onDismissRequest = { confirmar = false },
        title = { Text(if (esAdmin) "¿Dar acceso de administrador?" else "¿Guardar estos cambios?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${ficha.nombre} · $proveedor")
                Text(ficha.correo)
                Text(rolVisible(ficha.rol) + " → " + rolVisible(rol), fontWeight = FontWeight.Bold)
                if (esAdmin) Text("Esta cuenta podrá administrar a otros usuarios.", color = MaterialTheme.colorScheme.error)
                if (ficha.rol == "ADMIN" && !esAdmin) Text("Se quitará el acceso a la gestión de usuarios.")
                permisos.filterNot { it in ficha.permisos }.forEach { Text("+ " + tituloAccion(it)) }
                ficha.permisos.filterNot { it in permisos }.forEach { Text("− " + tituloAccion(it)) }
            }
        },
        confirmButton = { TextButton(enabled = !ocupado, onClick = {
            confirmar = false
            vm.asignar(rol, permisos.toList())
        }) { Text("Confirmar") } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Revisar") } }
    )
}
