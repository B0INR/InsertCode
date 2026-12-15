package ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.text.NumberFormat
import java.util.Locale
import negocio.*
import viewmodel.*

fun pesos(valor: Number) = "$" + NumberFormat.getIntegerInstance(Locale("es", "CL")).format(valor)
fun colorEstado(estado: String) = when (estado) {
    Pedido.PENDIENTE -> Color(0xFFFFC458)
    Pedido.RUTA -> Color(0xFF7CB5FF)
    else -> Color(0xFF4CDEAD)
}

@Composable
fun PedidosScreen(e: Estado, vm: ComercialViewModel, permiso: Permisos) {
    var buscar by rememberSaveable { mutableStateOf("") }
    val pedidos = e.lista.filter {
        it.cliente.contains(buscar.trim(), true) || it.producto.contains(buscar.trim(), true) ||
            it.estado.contains(buscar.trim(), true) || it.id.toString() == buscar.trim()
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Pedidos", style = MaterialTheme.typography.headlineSmall)
            Text("Toca un pedido para ver su detalle o actualizarlo.")
            Spacer(Modifier.height(12.dp))
            Campo("Cliente, producto, estado o número", buscar, { buscar = it })
            if (permiso.crear()) Button(onClick = { vm.nuevo() }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("+ Nuevo pedido")
            }
        }
        if (pedidos.isEmpty()) item {
            Text(if (buscar.isEmpty()) "Aún no hay pedidos." else "Sin resultados para esa búsqueda.")
        }
        items(pedidos, key = { it.id }) { p ->
            Card(Modifier.fillMaxWidth().clickable { vm.abrir(p) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PED-${p.id}  ·  ${p.estado}", color = colorEstado(p.estado))
                    Text(p.cliente, style = MaterialTheme.typography.titleLarge)
                    Text(p.producto)
                    if (p.direccion.isNotBlank()) Text(p.direccion, style = MaterialTheme.typography.bodySmall)
                    Text(pesos(p.precio), color = Color(0xFF4CDEAD), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun EditorPedido(p: Pedido, permiso: Permisos, e: Estado, vm: ComercialViewModel) {
    val nuevo = p.id == 0
    val editable = if (nuevo) permiso.crear() else permiso.editar(p)
    var cliente by rememberSaveable { mutableStateOf(p.cliente) }
    var producto by rememberSaveable { mutableStateOf(p.producto) }
    var direccion by rememberSaveable { mutableStateOf(p.direccion) }
    var precio by rememberSaveable { mutableStateOf(if (p.precio == 0) "" else p.precio.toString()) }
    var estado by rememberSaveable { mutableStateOf(p.estado) }
    var revisar by rememberSaveable { mutableStateOf(false) }
    var eliminar by rememberSaveable { mutableStateOf(false) }
    val errores = listOf(Reglas.corto(cliente, 2, 80), Reglas.corto(producto, 2, 120),
        Reglas.precio(precio), if (direccion.isBlank()) null else Reglas.corto(direccion, 4, 180))
    val estados = Reglas.estados.filter { if (nuevo) it == Pedido.PENDIENTE else permiso.cambiar(p.estado, it) }
    val cambioExterno = !nuevo && e.lista.none { it.id == p.id && it.version == p.version }
    Dialog(onDismissRequest = vm::cancelar) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (nuevo) "Nuevo pedido" else "Pedido #${p.id}", style = MaterialTheme.typography.titleLarge)
                if (cambioExterno) Text("Otro usuario cambió este pedido. Cierra la ficha y ábrela de nuevo.",
                    color = MaterialTheme.colorScheme.error)
                Campo("Cliente", cliente, { cliente = it }, if (revisar) errores[0] else null, editable = editable)
                Campo("Producto", producto, { producto = it }, if (revisar) errores[1] else null, editable = editable)
                Campo("Precio en CLP", precio, { precio = it }, if (revisar) errores[2] else null,
                    KeyboardType.Number, editable)
                Campo("Dirección de entrega (opcional)", direccion, { direccion = it },
                    if (revisar) errores[3] else null, editable = editable)
                Text("Estado", style = MaterialTheme.typography.titleMedium)
                estados.forEach { opcion ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).selectable(
                        selected = opcion == estado, role = Role.RadioButton, onClick = { estado = opcion }),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = opcion == estado, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(opcion, color = colorEstado(opcion))
                    }
                }
                e.aviso?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (editable || estados.size > 1) {
                    Button(onClick = {
                        revisar = true
                        if (errores.all { it == null }) vm.guardar(Pedido(p.id, cliente, producto,
                            precio.toInt(), estado, direccion, p.version))
                    }, enabled = !e.ocupado && !cambioExterno && (editable || estado != p.estado),
                        modifier = Modifier.fillMaxWidth()) { Text(if (e.ocupado) "Guardando…" else "Guardar") }
                } else Text("Solo puedes consultar los datos de esta ficha.")
                if (!nuevo && permiso.eliminar()) TextButton(onClick = { eliminar = true },
                    enabled = !e.ocupado && !cambioExterno) {
                    Text("Eliminar pedido", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = vm::cancelar, enabled = !e.ocupado) { Text("Cerrar") }
            }
        }
    }
    if (eliminar) AlertDialog(
        onDismissRequest = { eliminar = false }, title = { Text("¿Eliminar pedido #${p.id}?") },
        text = { Text("Se quitará el pedido de ${p.cliente} y sus indicadores. Esta acción es definitiva.") },
        confirmButton = { TextButton(onClick = { eliminar = false; vm.eliminar(p) }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { eliminar = false }) { Text("Cancelar") } }
    )
}
