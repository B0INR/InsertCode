package data.remote

import java.util.concurrent.TimeUnit
import negocio.Pedido
import negocio.FichaAcceso
import negocio.RepositorioPedidos
import negocio.Usuario
import okhttp3.OkHttpClient
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

enum class Modo(val etiqueta: String, val host: String?) {
    LOCAL("Local", null), EMULADOR("Emulador", "10.0.2.2"), USB("USB", "127.0.0.1")
}

data class CambioAcceso(val rol: String, val permisos: List<String>, val revision: Int)

data class Sesion(val usuario: Usuario, val token: String)
data class Respaldo(val codigo: String)
data class Confirmacion(val ok: Boolean)
data class Clima(val current: Lectura?)
data class Lectura(val time: String?, val temperature_2m: Double?, val precipitation: Double?, val wind_speed_10m: Double?)

interface ApiCuentas {
    @POST("sesion") fun iniciar(@Body datos: Map<String, String>): Call<Sesion>
    @POST("google") fun google(@Body datos: Map<String, String>): Call<Sesion>
    @POST("registro") fun registro(@Body datos: Map<String, String>): Call<Respaldo>
    @POST("recuperar") fun recuperar(@Body datos: Map<String, String>): Call<Respaldo>
    @GET("perfil") fun perfil(@Header("Authorization") auth: String): Call<Usuario>
    @GET("usuarios") fun usuarios(@Header("Authorization") auth: String): Call<List<FichaAcceso>>
    @PUT("usuarios/{id}/permisos")
    fun asignar(@Header("Authorization") auth: String, @Path("id") id: String,
        @Body cambio: CambioAcceso): Call<FichaAcceso>
    @PUT("perfil") fun editar(@Header("Authorization") auth: String, @Body datos: Map<String, String>): Call<Usuario>
    @DELETE("sesion") fun salir(@Header("Authorization") auth: String): Call<Confirmacion>
}

interface ApiPedidos {
    @GET("pedidos") fun listar(@Header("Authorization") auth: String): Call<List<Pedido>>
    @POST("pedidos") fun crear(@Header("Authorization") auth: String, @Body pedido: Pedido): Call<Pedido>
    @PUT("pedidos/{id}") fun actualizar(@Header("Authorization") auth: String, @Path("id") id: Int,
        @Body pedido: Pedido): Call<Pedido>
    @DELETE("pedidos/{id}") fun borrar(@Header("Authorization") auth: String, @Path("id") id: Int,
        @Query("version") version: Int): Call<Confirmacion>
}

interface ApiClima {
    @GET("v1/forecast?latitude=-33.45&longitude=-70.66&current=temperature_2m,precipitation,wind_speed_10m&timezone=America%2FSantiago")
    fun santiago(): Call<Clima>
}

class ErrorServicio(val estado: Int, mensaje: String) : Exception(mensaje)

fun <T : Any> Call<T>.obtener(): T {
    val respuesta = execute()
    if (!respuesta.isSuccessful) {
        val msg = runCatching { JSONObject(respuesta.errorBody()?.string().orEmpty()).getString("error") }
            .getOrDefault("El servicio respondió con error ${respuesta.code()}.")
        throw ErrorServicio(respuesta.code(), msg)
    }
    return checkNotNull(respuesta.body()) { "Respuesta vacía del servicio." }
}

object Servicios {
    private val cliente = OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS).retryOnConnectionFailure(false)
        .followRedirects(false).build()
    private fun retrofit(base: String) = Retrofit.Builder().baseUrl(base).client(cliente)
        .addConverterFactory(GsonConverterFactory.create()).build()
    fun cuentas(modo: Modo) = retrofit("http://${requireNotNull(modo.host)}:8071/").create(ApiCuentas::class.java)
    fun pedidos(modo: Modo) = retrofit("http://${requireNotNull(modo.host)}:8072/").create(ApiPedidos::class.java)
    val clima by lazy { retrofit("https://api.open-meteo.com/").create(ApiClima::class.java) }
}

class PedidosRemotos(private val api: ApiPedidos, private val auth: String) : RepositorioPedidos.Fuente {
    override fun listar() = api.listar(auth).obtener()
    override fun crear(nuevo: Pedido) = api.crear(auth, nuevo).obtener()
    override fun cambiar(editado: Pedido) = api.actualizar(auth, editado.id, editado).obtener()
    override fun eliminar(anterior: Pedido) {
        check(api.borrar(auth, anterior.id, anterior.version).obtener().ok)
    }
}
