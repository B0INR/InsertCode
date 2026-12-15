package viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import auth.GoogleLogin
import data.remote.*
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import negocio.*
import repository.IdentidadGoogle
import repository.RepositorioSesion

enum class Acceso { ENTRAR, REGISTRO, RECUPERAR }

data class Estado(
    val modo: Modo = Modo.LOCAL,
    val acceso: Acceso = Acceso.ENTRAR,
    val usuario: Usuario? = null,
    val usaGoogle: Boolean = false,
    val pantalla: String = "Dashboard",
    val lista: List<Pedido> = emptyList(),
    val editor: Pedido? = null,
    val usuarios: List<FichaAcceso> = emptyList(),
    val ficha: FichaAcceso? = null,
    val ocupado: Boolean = false,
    val aviso: String? = null,
    val codigo: String? = null,
    val editarPerfil: Boolean = false,
    val desconectado: Boolean = false,
    val pronostico: String = "",
    val cargandoClima: Boolean = false
)

class ComercialViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _estado = MutableStateFlow(Estado())
    val estado = _estado.asStateFlow()
    private val e get() = _estado.value
    private var sesion = RepositorioSesion(app, Modo.LOCAL)
    private var clima: Job? = null

    fun elegir(modo: Modo) {
        if (e.usuario != null || e.ocupado) return
        sesion = RepositorioSesion(app, modo)
        _estado.value = e.copy(modo = modo, aviso = null)
    }
    fun acceso(destino: Acceso) {
        if (!e.ocupado) _estado.value = e.copy(acceso = destino, aviso = null)
    }
    fun navegar(destino: String) {
        if (destino == "Usuarios") {
            administrar()
            return
        }
        if (!e.ocupado) _estado.value = e.copy(pantalla = destino, editor = null, editarPerfil = false,
            ficha = null, usuarios = emptyList(), aviso = null)
    }
    fun aviso(mensaje: String?) { _estado.value = e.copy(aviso = mensaje) }
    fun cerrarCodigo() { _estado.value = e.copy(codigo = null) }

    // Serializa acciones de usuario. La actualización automática usa el mismo bloqueo.
    private var consultando = false
    private fun ejecutar(accion: suspend () -> Unit) {
        if (e.ocupado) return
        val actual = sesion
        _estado.value = e.copy(ocupado = true, aviso = null)
        viewModelScope.launch {
            try {
                while (consultando) delay(40)
                if (actual === sesion) accion()
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (ex: ErrorServicio) {
                if (ex.estado == 401 && e.usuario != null) salirPorExpiracion()
                else {
                    if (ex.estado == 403) runCatching { sincronizarPerfil() }
                    if (ex.estado in listOf(409, 404) && e.ficha != null) {
                        _estado.value = e.copy(ficha = null, usuarios = emptyList())
                        runCatching { leerUsuarios() }
                    }
                    if (ex.estado in listOf(409, 404) && e.editor != null) {
                        _estado.value = e.copy(editor = null)
                        runCatching { cargar() }
                    }
                    aviso(ex.message)
                }
            } catch (_: IOException) {
                aviso("No hay conexión. Abre los servicios del PC y revisa el modo elegido. Actualiza antes de reintentar.")
            } catch (ex: IllegalArgumentException) {
                aviso(ex.message ?: "Revisa los campos.")
            } catch (ex: IllegalStateException) {
                aviso(ex.message ?: "No se completó la operación.")
            } catch (_: Exception) {
                aviso("No se pudo completar la acción. Para Google revisa Play Services, Firebase y la firma SHA-1.")
            } finally {
                _estado.value = e.copy(ocupado = false)
            }
        }
    }

    fun enviar(nombre: String, correo: String, clave: String, codigo: String) = ejecutar {
        when (e.acceso) {
            Acceso.ENTRAR -> entrar(correo, clave, null)
            else -> {
                val respaldo = withContext(Dispatchers.IO) {
                    if (e.acceso == Acceso.REGISTRO) sesion.registro(nombre, correo, clave)
                    else sesion.recuperar(correo, codigo, clave)
                }
                _estado.value = e.copy(acceso = Acceso.ENTRAR, codigo = respaldo)
            }
        }
    }
    fun google(identificar: suspend () -> IdentidadGoogle) = ejecutar {
        entrar("", "", identificar())
    }
    private suspend fun entrar(correo: String, clave: String, google: IdentidadGoogle?) {
        val resultado = withContext(Dispatchers.IO) { sesion.iniciar(correo, clave, google) }
        _estado.value = e.copy(usuario = resultado.usuario, usaGoogle = (google != null), codigo = resultado.codigo,
            acceso = Acceso.ENTRAR, pantalla = "Dashboard", desconectado = true)
        cargar()
    }
    private suspend fun sincronizarPerfil() {
        val anterior = e.usuario ?: return
        val actual = withContext(Dispatchers.IO) { sesion.perfilActual() } ?: return
        val cambio = anterior.revision != actual.revision || anterior.rol != actual.rol ||
            Permisos.para(anterior).acciones() != Permisos.para(actual).acciones()
        sesion.pedidos.actualizarAcceso(actual)
        if (cambio) {
            _estado.value = e.copy(usuario = actual, pantalla = "Dashboard", editor = null, ficha = null,
                usuarios = emptyList(), editarPerfil = false, aviso = "Tus permisos cambiaron. Revísalos en Perfil.")
        } else if (actual.nombre != anterior.nombre || actual.telefono != anterior.telefono) {
            _estado.value = e.copy(usuario = actual)
        }
    }

    private fun esAdmin() = e.usuario?.let { Permisos.para(it).administrar() } == true

    private suspend fun leerUsuarios() {
        check(esAdmin()) { "Solo un administrador puede gestionar permisos." }
        val fichas = withContext(Dispatchers.IO) { sesion.usuarios() }
        _estado.value = e.copy(usuarios = fichas, ficha = null)
    }

    fun administrar() = ejecutar {
        sincronizarPerfil()
        if (esAdmin()) {
            _estado.value = e.copy(pantalla = "Usuarios", ficha = null, editor = null,
                usuarios = emptyList(), editarPerfil = false)
            leerUsuarios()
        }
    }

    fun seleccionar(ficha: FichaAcceso?) {
        if (e.ocupado || !esAdmin() || ficha?.protegido == true) return
        _estado.value = e.copy(ficha = ficha, aviso = null)
    }

    fun asignar(rol: String, permisos: List<String>) = ejecutar {
        val ficha = e.ficha ?: return@ejecutar
        check(esAdmin()) { "Esta acción requiere un administrador." }
        val actualizada = withContext(Dispatchers.IO) { sesion.asignar(ficha, rol, permisos) }
        _estado.value = e.copy(ficha = null,
            usuarios = e.usuarios.map { if (it.id == actualizada.id) actualizada else it },
            aviso = "Permisos guardados para ${actualizada.nombre}.")
    }

    private suspend fun cargar() {
        if (e.modo != Modo.LOCAL) sincronizarPerfil()
        val filas = withContext(Dispatchers.IO) { sesion.pedidos.cargar() }
        _estado.value = e.copy(lista = filas, desconectado = false)
    }
    fun actualizar() = ejecutar {
        if (e.pantalla == "Usuarios") {
            sincronizarPerfil()
            if (esAdmin()) leerUsuarios()
        } else cargar()
    }

    // Se invoca solo mientras la actividad está visible. No sustituye el borrador del editor.
    suspend fun sondear() {
        while (currentCoroutineContext().isActive) {
            delay(5000)
            if (e.modo == Modo.LOCAL || e.ocupado || e.usuario == null || consultando) continue
            consultando = true
            try {
                cargar()
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (ex: ErrorServicio) {
                if (ex.estado == 401) salirPorExpiracion()
                else _estado.value = e.copy(desconectado = true)
            } catch (_: Exception) {
                _estado.value = e.copy(desconectado = true)
            } finally {
                consultando = false
            }
        }
    }
    fun abrir(pedido: Pedido) {
        if (!e.ocupado) _estado.value = e.copy(editor = pedido, aviso = null)
    }
    fun nuevo(producto: String = "", precio: Int = 0) {
        val usuario = e.usuario ?: return
        if (!Permisos.para(usuario).crear()) return
        abrir(Pedido(0, "", producto, precio, Pedido.PENDIENTE, "", 1))
    }
    fun cancelar() {
        if (!e.ocupado) _estado.value = e.copy(editor = null, aviso = null)
    }
    fun guardar(p: Pedido) = ejecutar {
        val lista = withContext(Dispatchers.IO) { sesion.pedidos.guardar(p) }
        _estado.value = e.copy(lista = lista, editor = null, aviso = "Pedido guardado.")
    }
    fun eliminar(p: Pedido) = ejecutar {
        val lista = withContext(Dispatchers.IO) { sesion.pedidos.eliminar(p) }
        _estado.value = e.copy(lista = lista, editor = null, aviso = "Pedido eliminado.")
    }
    fun editarPerfil(valor: Boolean) {
        if (!e.ocupado) _estado.value = e.copy(editarPerfil = valor, aviso = null)
    }
    fun guardarPerfil(nombre: String, telefono: String) = ejecutar {
        val usuario = requireNotNull(e.usuario)
        val nuevo = withContext(Dispatchers.IO) { sesion.editar(usuario, nombre, telefono) }
        sesion.pedidos.actualizarAcceso(nuevo)
        _estado.value = e.copy(usuario = nuevo, editarPerfil = false, aviso = "Perfil actualizado.")
    }

    fun consultarClima() {
        if (e.cargandoClima) return
        _estado.value = e.copy(cargandoClima = true)
        clima = viewModelScope.launch {
            val texto = try {
                val c = withContext(Dispatchers.IO) { checkNotNull(Servicios.clima.santiago().obtener().current) }
                val hora = checkNotNull(c.time).replace('T', ' ')
                "${checkNotNull(c.temperature_2m)} °C  ·  ${checkNotNull(c.precipitation)} mm de lluvia\n" +
                    "Viento ${checkNotNull(c.wind_speed_10m)} km/h  ·  $hora"
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                "Clima no disponible. Puedes continuar con los despachos."
            }
            _estado.value = e.copy(pronostico = texto, cargandoClima = false)
        }
    }

    private fun salirPorExpiracion() {
        val modo = e.modo
        clima?.cancel()
        sesion = RepositorioSesion(app, modo)
        _estado.value = Estado(modo = modo, aviso = "La sesión venció. Ingresa de nuevo.")
        viewModelScope.launch { GoogleLogin.cerrar(app) }
    }
    fun cerrar() = ejecutar {
        clima?.cancel()
        val modo = e.modo
        val cerrado = runCatching { withContext(Dispatchers.IO) { sesion.cerrar() } }.isSuccess
        GoogleLogin.cerrar(app)
        sesion = RepositorioSesion(app, modo)
        _estado.value = Estado(modo = modo, aviso = if (cerrado) null
            else "Sesión cerrada en el dispositivo. El servidor no confirmó la revocación.")
    }
}
