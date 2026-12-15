package com.example.appnombre_grupox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appnombre_grupox.ui.theme.InsertCodeTheme
import data.remote.Modo
import negocio.Permisos
import ui.screens.*
import viewmodel.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { InsertCodeTheme { InsertCode() } }
    }
}

@Composable
private fun InsertCode(vm: ComercialViewModel = viewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val u = e.usuario
    val ciclo = LocalLifecycleOwner.current
    val mensajes = remember { SnackbarHostState() }
    LaunchedEffect(ciclo, u?.correo, e.modo) {
        if (u != null && e.modo != Modo.LOCAL) {
            ciclo.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.sondear() }
        }
    }
    LaunchedEffect(e.aviso, e.editor) {
        val texto = e.aviso
        if (texto != null && e.editor == null) {
            mensajes.showSnackbar(texto, actionLabel = "OK", duration = SnackbarDuration.Short)
            if (vm.estado.value.aviso == texto) vm.aviso(null)
        }
    }
    BackHandler(enabled = e.acceso != Acceso.ENTRAR || e.pantalla != "Dashboard" || e.ocupado) {
        when {
            e.ocupado -> Unit
            u == null -> vm.acceso(Acceso.ENTRAR)
            e.ficha != null -> vm.seleccionar(null)
            e.editarPerfil -> vm.editarPerfil(false)
            else -> vm.navegar("Dashboard")
        }
    }
    Scaffold(
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(mensajes) },
        bottomBar = { if (u != null) BarraNavegacion(e.pantalla, vm::navegar) }
    ) { margen ->
        Column(Modifier.fillMaxSize().padding(margen).consumeWindowInsets(margen)) {
            if (e.ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (u == null) {
                Crossfade(targetState = e.acceso, label = "Acceso") { paso -> LoginScreen(paso, e, vm) }
            } else {
                val permiso = Permisos.para(u)
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val fuente = when {
                        e.desconectado -> "Sin actualizar"
                        e.modo == Modo.LOCAL -> "Local"
                        else -> "Servidor · ${e.modo.etiqueta}"
                    }
                    Text("${u.rol}  ·  $fuente", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (e.desconectado) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    if (e.ficha == null) TextButton(onClick = vm::actualizar, enabled = !e.ocupado) { Text("Actualizar") }
                }
                Crossfade(targetState = e.pantalla, modifier = Modifier.weight(1f), label = "Navegación") { destino ->
                    when (destino) {
                        "Pedidos" -> PedidosScreen(e, vm, permiso)
                        "Catalogo" -> CatalogoScreen(
                            onVolver = { vm.navegar("Dashboard") },
                            onCotizar = if (permiso.crear()) ({ producto: Producto ->
                                vm.nuevo(producto.nombre, producto.precio)
                            }) else null
                        )
                        "Gps" -> GpsScreen(e, vm)
                        "Perfil" -> ProfileScreen(e, vm)
                        "Usuarios" -> UsuariosScreen(e, vm)
                        "Camara" -> CameraScreen("${e.modo}:${e.usaGoogle}:${u.correo}") { vm.navegar("Dashboard") }
                        else -> PostScreen(
                            pedidos = e.lista,
                            onCerrarSesion = vm::cerrar,
                            onAbrirCamara = { vm.navegar("Camara") },
                            onAbrirPerfil = { vm.navegar("Perfil") },
                            onAdministrar = if (permiso.administrar()) vm::administrar else null,
                            onAbrirGps = { vm.navegar("Gps") },
                            onAbrirCatalogo = { vm.navegar("Catalogo") },
                            onAbrirPedidos = { vm.navegar("Pedidos") },
                            onNuevo = if (permiso.crear()) ({ vm.nuevo() }) else null,
                            onSeleccionarPedido = { id -> e.lista.find { it.id == id }?.let(vm::abrir) }
                        )
                    }
                }
                e.editor?.let { pedido -> key(pedido.id) { EditorPedido(pedido, permiso, e, vm) } }
            }
        }
    }
    e.codigo?.let { codigo ->
        AlertDialog(onDismissRequest = {}, title = { Text("Guarda tu código de recuperación") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("La cuenta se actualizó en modo ${e.modo.etiqueta}. Este código se muestra una sola vez. Guárdalo en un lugar privado.")
                    SelectionContainer { Text(codigo, style = MaterialTheme.typography.titleLarge) }
                    Text("Se usa junto con tu correo en «Olvidé mi contraseña». Si recuperaste tu cuenta, el código anterior ya no sirve.")
                }
            },
            confirmButton = { TextButton(onClick = vm::cerrarCodigo) { Text("Ya lo guardé") } })
    }
}
