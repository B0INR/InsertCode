package ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import negocio.Resumen
import negocio.Pedido
import viewmodel.*

@Composable
fun GpsScreen(e: Estado, vm: ComercialViewModel) {
    val context = LocalContext.current
    val gps = remember(context) { LocationServices.getFusedLocationProviderClient(context) }
    var ubicacion by remember { mutableStateOf<String?>(null) }
    var mensaje by remember { mutableStateOf("Consulta tu ubicación solo cuando la necesites.") }
    var solicitud by remember { mutableStateOf<CancellationTokenSource?>(null) }
    val permisos = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    fun permitido(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    fun mapa(destino: String, ruta: Boolean) {
        val consulta = Uri.encode(destino)
        val url = if (ruta) "https://www.google.com/maps/dir/?api=1&destination=$consulta"
            else "https://www.google.com/maps/search/?api=1&query=$consulta"
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { vm.aviso("Instala una app de mapas o un navegador para abrir la ruta.") }
    }

    @SuppressLint("MissingPermission")
    fun localizar() {
        if (!permisos.any(::permitido)) {
            mensaje = "Permiso de ubicación denegado. Puedes seguir consultando los pedidos."
            ubicacion = null
            return
        }
        val token = CancellationTokenSource()
        solicitud = token
        ubicacion = null
        mensaje = "Buscando ubicación…"
        val prioridad = if (permitido(permisos.first())) Priority.PRIORITY_HIGH_ACCURACY
            else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        try {
            gps.getCurrentLocation(prioridad, token.token).addOnCompleteListener { tarea ->
                if (token.token.isCancellationRequested) return@addOnCompleteListener
                solicitud = null
                val punto = if (tarea.isSuccessful) tarea.result else null
                ubicacion = punto?.let { "${it.latitude},${it.longitude}" }
                mensaje = if (punto == null) "Sin señal. Activa la ubicación o simula un punto en el emulador."
                    else "Ubicación obtenida · precisión aproximada de ${punto.accuracy.toInt()} m"
            }
        } catch (_: SecurityException) {
            solicitud = null
            mensaje = "Revisa el permiso de ubicación en Ajustes."
        }
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { localizar() }
    DisposableEffect(Unit) { onDispose { solicitud?.cancel() } }
    LaunchedEffect(Unit) { if (e.pronostico.isEmpty()) vm.consultarClima() }
    val r = Resumen(e.lista)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Ruta de despacho", style = MaterialTheme.typography.headlineSmall)
            Text("En ruta ${r.enRuta}   ·   Pendientes ${r.pendientes}   ·   Entregados ${r.entregados}")
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mi ubicación", style = MaterialTheme.typography.titleMedium)
                    Text(mensaje)
                    Button(onClick = { if (permisos.any(::permitido)) localizar() else pedir.launch(permisos) },
                        enabled = solicitud == null) { Text("Obtener ubicación GPS") }
                    ubicacion?.let { punto ->
                        Text(punto)
                        OutlinedButton(onClick = { mapa(punto, false) }) { Text("Ver en el mapa") }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Clima en Santiago", style = MaterialTheme.typography.titleMedium)
                    Text(if (e.cargandoClima) "Consultando…" else e.pronostico)
                    Text("Datos de Open-Meteo · referencia para despachos", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::consultarClima, enabled = !e.cargandoClima) { Text("Actualizar clima") }
                }
            }
        }
        item { Text("Secuencia de entregas", style = MaterialTheme.typography.titleLarge) }
        if (e.lista.isEmpty()) item { Text("Aún no hay entregas.") }
        items(e.lista.sortedWith(compareBy<Pedido>({ when (it.estado) {
            "EN RUTA" -> 0
            "PENDIENTE" -> 1
            else -> 2
        } }, { it.id })), key = { it.id }) { p ->
            Card(Modifier.fillMaxWidth().clickable { vm.abrir(p) }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PED-${p.id}  ·  ${p.estado}", color = colorEstado(p.estado))
                    Text(p.cliente, style = MaterialTheme.typography.titleMedium)
                    Text(p.producto)
                    Text(p.direccion.ifBlank { "Sin dirección registrada" })
                    if (p.direccion.isNotBlank()) OutlinedButton(onClick = { mapa(p.direccion, true) }) {
                        Text("Abrir ruta en Google Maps")
                    }
                    TextButton(onClick = { vm.abrir(p) }) { Text("Gestionar entrega") }
                }
            }
        }
    }
}
