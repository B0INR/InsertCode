package ui.screens

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import auth.GoogleLogin
import com.example.appnombre_grupox.R
import com.example.appnombre_grupox.BuildConfig
import data.remote.Modo
import negocio.Reglas
import viewmodel.*

@Composable
private fun SeleccionModo(e: Estado, vm: ComercialViewModel) {
    val context = LocalContext.current
    val permiso = "android.permission.ACCESS_LOCAL_NETWORK"
    val solicitar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) vm.elegir(Modo.EMULADOR)
        else vm.aviso("Sin permiso de red local. Puedes usar Local o el túnel USB.")
    }
    Text("Origen de los datos", style = MaterialTheme.typography.labelLarge)
    Modo.values().forEach { modo ->
        val seleccionado = modo == e.modo
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).selectable(
            selected = seleccionado, role = Role.RadioButton, enabled = !e.ocupado,
            onClick = {
                if (modo == Modo.EMULADOR && Build.VERSION.SDK_INT >= 37 &&
                    ContextCompat.checkSelfPermission(context, permiso) != PackageManager.PERMISSION_GRANTED)
                    solicitar.launch(permiso)
                else vm.elegir(modo)
            }), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = seleccionado, onClick = null)
            Spacer(Modifier.width(10.dp))
            Text(when (modo) {
                Modo.LOCAL -> "Local · solo este dispositivo"
                Modo.EMULADOR -> "Servidor · emulador"
                Modo.USB -> "Servidor · teléfono por USB"
            })
        }
    }
    if (e.modo != Modo.LOCAL) Text("Inicia los servicios de InsertCode en el PC. Usa datos de prueba.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
fun LoginScreen(paso: Acceso, e: Estado, vm: ComercialViewModel) {
    val contexto = LocalContext.current
    var correo by rememberSaveable { mutableStateOf("") }
    var nombre by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var copia by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var revisar by remember { mutableStateOf(false) }
    val registro = paso == Acceso.REGISTRO
    val recuperar = paso == Acceso.RECUPERAR
    val entrar = paso == Acceso.ENTRAR
    val errores = listOf(
        if (registro) Reglas.corto(nombre, 2, 60) else null,
        Reglas.correo(correo), Reglas.clave(clave),
        if (!entrar) Reglas.repetir(clave, copia) else null,
        if (recuperar) Reglas.codigo(codigo) else null
    )
    fun error(i: Int) = if (revisar) errores[i] else null
    val titulo = when (paso) {
        Acceso.ENTRAR -> "Bienvenido de vuelta"
        Acceso.REGISTRO -> "Crea tu cuenta"
        Acceso.RECUPERAR -> "Recupera tu acceso"
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.marca), null, Modifier.size(48.dp))
                Spacer(Modifier.width(10.dp))
                Text("InsertCode", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Ventas y distribución", color = MaterialTheme.colorScheme.primary)
            if (entrar) SeleccionModo(e, vm)
            else Text("Modo ${e.modo.etiqueta} · usa el mismo al iniciar sesión")
            if (!recuperar) {
                OutlinedButton(onClick = { vm.google { GoogleLogin.iniciarSesion(contexto) } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = !e.ocupado) {
                    Text(if (registro) "Registrarse con Google" else "Continuar con Google")
                }
                if (!BuildConfig.CON_GOOGLE || BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
                    Text("Google requiere la configuración de Firebase. El acceso por correo sigue disponible.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
            }
            if (recuperar) Text("Usa el código que guardaste al registrarte. Si entras con Google, recupera tu cuenta en Google.")
            if (registro) Campo("Nombre", nombre, { nombre = it }, error(0))
            Campo("Correo electrónico", correo, { correo = it }, error(1), KeyboardType.Email)
            if (recuperar) Campo("Código de recuperación", codigo, { codigo = it }, error(4))
            Campo(if (recuperar) "Nueva contraseña" else "Contraseña", clave, { clave = it }, error(2), KeyboardType.Password)
            if (!entrar) Campo("Repite la contraseña", copia, { copia = it }, error(3), KeyboardType.Password)
            Button(onClick = {
                revisar = true
                if (errores.all { it == null }) vm.enviar(nombre.trim(), Reglas.email(correo), clave, codigo.trim())
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = !e.ocupado) {
                Text(when (paso) {
                    Acceso.ENTRAR -> "Ingresar al sistema"
                    Acceso.REGISTRO -> "Guardar cuenta"
                    Acceso.RECUPERAR -> "Cambiar contraseña"
                })
            }
            if (entrar) {
                OutlinedButton(onClick = { vm.acceso(Acceso.REGISTRO) }, enabled = !e.ocupado,
                    modifier = Modifier.fillMaxWidth()) { Text("Crear una cuenta") }
                TextButton(onClick = { vm.acceso(Acceso.RECUPERAR) }, enabled = !e.ocupado,
                    modifier = Modifier.fillMaxWidth()) { Text("Olvidé mi contraseña") }
            } else TextButton(onClick = { vm.acceso(Acceso.ENTRAR) }, enabled = !e.ocupado) {
                Text("← Volver al inicio de sesión")
            }
        }
    }
}
