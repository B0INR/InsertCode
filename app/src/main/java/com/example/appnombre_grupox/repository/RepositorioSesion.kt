package repository

import android.content.Context
import data.local.Preferencias
import data.remote.*
import negocio.*

class RepositorioSesion(context: Context, private val modo: Modo) {
    private val disco = Preferencias(context)
    private val local = CuentasLocales(disco)
    private val api = if (modo == Modo.LOCAL) null else Servicios.cuentas(modo)
    private var auth = ""
    private var esGoogle = false
    lateinit var pedidos: RepositorioPedidos
        private set

    fun registro(nombre: String, correo: String, clave: String): String {
        return api?.registro(mapOf("nombre" to nombre, "correo" to correo, "clave" to clave))?.obtener()?.codigo
            ?: local.registrar(nombre, correo, clave)
    }
    fun recuperar(correo: String, codigo: String, clave: String): String {
        return api?.recuperar(mapOf("correo" to correo, "codigo" to codigo, "clave" to clave))?.obtener()?.codigo
            ?: local.recuperar(correo, codigo, clave)
    }
    fun iniciar(correo: String, clave: String, google: IdentidadGoogle? = null): CuentasLocales.Acceso {
        esGoogle = google != null
        val acceso = if (api == null) {
            if (google == null) local.autenticar(correo, clave)
            else CuentasLocales.Acceso(local.google(google.correo, google.nombre), null)
        } else {
            val sesion = if (google == null)
                api.iniciar(mapOf("correo" to correo, "clave" to clave)).obtener()
            else api.google(mapOf("token" to google.token)).obtener()
            auth = "Bearer ${sesion.token}"
            CuentasLocales.Acceso(sesion.usuario, null)
        }
        val fuente: RepositorioPedidos.Fuente = if (api == null) PedidosLocales(disco)
            else PedidosRemotos(Servicios.pedidos(modo), auth)
        pedidos = RepositorioPedidos(fuente, acceso.usuario.rol)
        pedidos.actualizarAcceso(acceso.usuario)
        return acceso
    }
    fun editar(usuario: Usuario, nombre: String, telefono: String): Usuario {
        Reglas.perfil(nombre, telefono)
        return api?.editar(auth, mapOf("nombre" to nombre.trim(), "telefono" to telefono.trim()))?.obtener()
            ?: local.editar(usuario, esGoogle, nombre, telefono)
    }
    fun perfilActual(): Usuario? = api?.perfil(auth)?.obtener()

    fun usuarios(): List<FichaAcceso> =
        if (api == null) local.usuarios() else api.usuarios(auth).obtener()

    fun asignar(ficha: FichaAcceso, rol: String, elegidos: List<String>): FichaAcceso {
        require(!ficha.protegido) { "Esta cuenta está protegida." }
        val permisos = Permisos.configurar(rol, elegidos).acciones()
        return if (api == null) local.asignar(ficha.id, rol, permisos, ficha.revision)
        else api.asignar(auth, ficha.id, CambioAcceso(rol, permisos, ficha.revision)).obtener()
    }
    fun cerrar() {
        local.cerrar()
        if (auth.isNotEmpty()) api?.salir(auth)?.obtener()
        auth = ""
    }
}

class IdentidadGoogle(val correo: String, val nombre: String, val token: String)
