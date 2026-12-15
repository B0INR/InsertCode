package ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CameraScreen(cuenta: String, onVolver: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val ejecutor = ContextCompat.getMainExecutor(context)
    val permiso = Manifest.permission.CAMERA
    var concedido by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, permiso) == PackageManager.PERMISSION_GRANTED) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido = it }
    val archivo = remember(cuenta) {
        File(context.filesDir, "respaldo-" + java.util.UUID.nameUUIDFromBytes(cuenta.toByteArray()) + ".jpg")
    }
    var revision by remember { mutableIntStateOf(0) }
    var mensaje by remember { mutableStateOf("La última foto queda en este dispositivo y reemplaza la anterior.") }
    var ocupado by remember { mutableStateOf(false) }
    val foto by produceState<android.graphics.Bitmap?>(null, revision) {
        value = withContext(Dispatchers.IO) {
            if (archivo.isFile) BitmapFactory.decodeFile(archivo.path,
                BitmapFactory.Options().apply { inSampleSize = 8 }) else null
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Evidencia de despacho", style = MaterialTheme.typography.headlineSmall)
        Text(mensaje)
        if (!concedido) {
            Text("La cámara se usa para tomar una foto del despacho. Puedes continuar sin darle permiso.")
            Button(onClick = { pedir.launch(permiso) }) { Text("Permitir cámara") }
        } else if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Text("El dispositivo no tiene cámara.")
        } else {
            val camara = remember(context) { LifecycleCameraController(context) }
            var disponible by remember { mutableStateOf(false) }
            DisposableEffect(owner, camara) {
                var activa = true
                val inicial = camara.initializationFuture
                inicial.addListener({
                    if (activa) {
                        runCatching {
                            inicial.get()
                            if (!camara.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                                camara.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                            camara.bindToLifecycle(owner)
                            disponible = true
                        }.onFailure { mensaje = "No se pudo iniciar la cámara. Revisa los permisos y el dispositivo." }
                    }
                }, ejecutor)
                onDispose { activa = false; camara.unbind() }
            }
            AndroidView(factory = { ctx -> PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = camara
            } }, modifier = Modifier.fillMaxWidth().height(300.dp))
            Button(enabled = disponible && !ocupado, onClick = {
                ocupado = true
                val temporal = File(archivo.path + ".tmp")
                val destino = ImageCapture.OutputFileOptions.Builder(temporal).build()
                runCatching {
                    camara.takePicture(destino, ejecutor, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(resultado: ImageCapture.OutputFileResults) {
                            ocupado = false
                            if (temporal.renameTo(archivo)) {
                                revision++
                                mensaje = "Foto guardada en el almacenamiento privado de la app."
                            } else mensaje = "No se pudo guardar la foto."
                        }
                        override fun onError(ex: ImageCaptureException) {
                            ocupado = false
                            mensaje = "No se pudo capturar la imagen. Vuelve a intentarlo."
                        }
                    })
                }.onFailure { ocupado = false; mensaje = "Revisa el permiso de la cámara." }
            }) { Text(if (ocupado) "Guardando…" else "Tomar foto") }
        }
        foto?.let { bitmap ->
            Image(bitmap.asImageBitmap(), "Última foto de despacho", Modifier.fillMaxWidth().height(150.dp))
            TextButton(enabled = !ocupado, onClick = {
                if (archivo.delete()) { revision++; mensaje = "Foto eliminada." }
                else mensaje = "No se pudo eliminar la foto."
            }) { Text("Eliminar foto") }
        }
        OutlinedButton(onClick = onVolver) { Text("Volver al inicio") }
    }
}
