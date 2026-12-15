package data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import negocio.CuentasLocales
import negocio.Pedido
import negocio.PedidosLocales
import negocio.Usuario
import org.json.JSONArray

class Preferencias(context: Context) : CuentasLocales.Disco, PedidosLocales.Disco {
    private val cuentas = context.getSharedPreferences("insertcode_cuentas_locales", Context.MODE_PRIVATE)
    private val pedidos = context.getSharedPreferences("insertcode_pedidos", Context.MODE_PRIVATE)
    private val gson = Gson()

    override fun identificadores(): Set<String> {
        val ids = cuentas.all.keys.filter { it.startsWith("cuenta/") }
            .mapTo(mutableSetOf()) { it.removePrefix("cuenta/") }
        val anteriores = JSONArray(cuentas.getString("cuentas", "[]") ?: "[]")
        for (i in 0 until anteriores.length()) {
            val correo = anteriores.getJSONObject(i).optString("correo").trim().lowercase()
            if (correo.isNotEmpty()) ids.add(correo)
        }
        return ids
    }

    override fun buscar(id: String): CuentasLocales.Cuenta? {
        cuentas.getString("cuenta/$id", null)?.let {
            return gson.fromJson(it, CuentasLocales.Cuenta::class.java)
        }
        val anteriores = JSONArray(cuentas.getString("cuentas", "[]") ?: "[]")
        for (i in 0 until anteriores.length()) {
            val u = anteriores.getJSONObject(i)
            if (u.optString("correo").equals(id, true)) {
                return CuentasLocales.Cuenta(
                    Usuario(u.getString("nombre"), id, "VENDEDOR", ""),
                    u.getString("sal"), u.getString("hash"), "", true
                )
            }
        }
        return null
    }

    override fun guardar(id: String, cuenta: CuentasLocales.Cuenta) {
        val anteriores = JSONArray(cuentas.getString("cuentas", "[]") ?: "[]")
        for (i in anteriores.length() - 1 downTo 0) {
            if (anteriores.getJSONObject(i).optString("correo").equals(id, true)) anteriores.remove(i)
        }
        check(cuentas.edit().putString("cuenta/$id", gson.toJson(cuenta))
            .putString("cuentas", anteriores.toString()).commit()) { "No se pudo guardar el perfil." }
    }

    override fun leer(): List<Pedido> {
        val datos = pedidos.getString("lista", null) ?: return listOf(
            Pedido(1, "Empresa Tech Chile Ltd", "Licencia Dashboard Web Sales", 450000,
                Pedido.PENDIENTE, "Plaza de Armas, Santiago", 1),
            Pedido(2, "Comercial Central", "Terminal POS Móvil Android", 180000,
                Pedido.RUTA, "Metro Tobalaba, Santiago", 1),
            Pedido(3, "Cliente InsertCode", "Módulo IoT Rastreador GPS", 120000,
                Pedido.ENTREGADO, "Metro Los Dominicos, Santiago", 1)
        )
        val tipo = object : TypeToken<List<Pedido>>() {}.type
        return checkNotNull(gson.fromJson<List<Pedido>>(datos, tipo)) { "Revisa los datos guardados." }
    }

    override fun ultimoId() = pedidos.getInt("ultimo", 0)

    override fun escribir(datos: List<Pedido>, ultimo: Int) {
        check(pedidos.edit().putString("lista", gson.toJson(datos)).putInt("ultimo", ultimo).commit()) {
            "No se pudo guardar el pedido."
        }
    }
}
