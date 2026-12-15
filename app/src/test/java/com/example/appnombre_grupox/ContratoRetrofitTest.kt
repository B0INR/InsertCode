package com.example.appnombre_grupox

import com.google.gson.Gson
import contrato.Peticion
import data.remote.*
import negocio.Pedido
import org.junit.Assert.*
import org.junit.Test

class ContratoRetrofitTest {
    private val gson = Gson()

    @Test fun compatibilidadConPedidosAntiguos() {
        val p = gson.fromJson("""{"id":1,"cliente":"Demo","producto":"POS","precio":12000,"estado":"PENDIENTE"}""",
            Pedido::class.java)
        assertEquals("", p.direccion)
        assertEquals(1, p.version)
        val copia = gson.fromJson(gson.toJson(p.conEstado(Pedido.RUTA)), Pedido::class.java)
        assertEquals(1, copia.version)
        assertEquals("EN RUTA", copia.estado)
    }
    @Test fun contratoDeEdicionYEliminacion() {
        val api = Servicios.pedidos(Modo.EMULADOR)
        val auth = "Bearer prueba"
        val fila = Pedido(7, "Demo", "POS", 100, Pedido.PENDIENTE, "Centro", 3)
        assertEquals("POST", Peticion.metodo(api.crear(auth, fila).request()))
        val edicion = api.actualizar(auth, 7, fila).request()
        assertEquals("PUT", Peticion.metodo(edicion))
        assertEquals(auth, edicion.header("Authorization"))
        assertEquals("http://10.0.2.2:8072/pedidos/7", Peticion.url(edicion))
        val borrado = api.borrar(auth, 7, fila.version).request()
        assertEquals("DELETE", Peticion.metodo(borrado))
        assertEquals("http://10.0.2.2:8072/pedidos/7?version=3", Peticion.url(borrado))
    }
    @Test fun credencialesEnCuerpoYNoEnURL() {
        val req = Servicios.cuentas(Modo.USB)
            .iniciar(mapOf("correo" to "ejemplo@example.org", "clave" to "soloprueba")).request()
        assertEquals("http://127.0.0.1:8071/sesion", Peticion.url(req))
        assertTrue(Peticion.tieneCuerpo(req))
    }
    @Test fun climaNoComparteSesion() {
        val req = Servicios.clima.santiago().request()
        assertTrue(Peticion.url(req).startsWith("https://api.open-meteo.com/v1/forecast?"))
        assertNull(req.header("Authorization"))
        val resultado = gson.fromJson("""{"current":{"time":"2026-12-15T09:00","temperature_2m":20.1,"precipitation":0.4,"wind_speed_10m":9.0}}""", Clima::class.java)
        assertEquals(20.1, requireNotNull(resultado.current?.temperature_2m), 0.01)
    }

    @Test fun accesosUsanIdentidadYRevision() {
        val api = Servicios.cuentas(Modo.EMULADOR)
        val cambio = CambioAcceso("REPARTIDOR", listOf("CREAR", "AVANZAR"), 4)
        val req = api.asignar("Bearer prueba", "17", cambio).request()
        assertEquals("PUT", Peticion.metodo(req))
        assertEquals("http://10.0.2.2:8071/usuarios/17/permisos", Peticion.url(req))
        assertEquals("Bearer prueba", req.header("Authorization"))
        assertTrue(Peticion.tieneCuerpo(req))
        val datos = """{"nombre":"Ana","correo":"ana@example.org","rol":"SUPERVISOR","telefono":"","permisos":[],"revision":2}"""
        val perfil = gson.fromJson(datos, negocio.Usuario::class.java)
        assertTrue(negocio.Permisos.para(perfil).acciones().isEmpty())
        val previo = gson.fromJson("""{"nombre":"Ana","correo":"ana@example.org","rol":"SUPERVISOR","telefono":""}""",
            negocio.Usuario::class.java)
        assertTrue(negocio.Permisos.para(previo).crear())
    }
}
