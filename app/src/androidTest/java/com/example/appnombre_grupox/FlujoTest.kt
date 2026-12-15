package com.example.appnombre_grupox

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class FlujoTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun pulsar(texto: String) {
        app.onNodeWithText(texto).performScrollTo().performClick()
    }

    @Test fun registroOfreceGoogleYValidaCampos() {
        pulsar("Crear una cuenta")
        app.onNodeWithText("Registrarse con Google").assertExists()
        pulsar("Guardar cuenta")
        app.onNodeWithText("Escribe un correo válido.", substring = true).assertExists()
    }

    @Test fun administradorPuedeNavegarYRevisarPedidos() {
        val campos = app.onAllNodes(hasSetTextAction())
        campos[0].performScrollTo().performTextInput("admin@pro.test")
        campos[1].performScrollTo().performTextInput("123456")
        pulsar("Ingresar al sistema")
        app.waitUntil(timeoutMillis = 15000) {
            app.onAllNodesWithText("Resumen de ventas").fetchSemanticsNodes().isNotEmpty()
        }
        app.onNodeWithText("Pedidos").performClick()
        app.onNodeWithText("+ Nuevo pedido").performClick()
        app.onNodeWithText("Guardar").performScrollTo().performClick()
        app.onNodeWithText("Ingresa de 1 a 999.999.999 CLP sin puntos.", substring = true).assertExists()
        app.onNodeWithText("Cerrar").performScrollTo().performClick()
        app.onNodeWithText("Perfil").performClick()
        app.onNodeWithText("Mi perfil").assertExists()
        app.onNodeWithText("Inicio").assertExists()
    }

    private fun abrirPerfil(correo: String) {
        val campos = app.onAllNodes(hasSetTextAction())
        campos[0].performScrollTo().performTextInput(correo)
        campos[1].performScrollTo().performTextInput("123456")
        pulsar("Ingresar al sistema")
        app.waitUntil(timeoutMillis = 15000) {
            app.onAllNodesWithText("Resumen de ventas").fetchSemanticsNodes().isNotEmpty()
        }
        app.onNodeWithText("Perfil").performClick()
    }

    @Test fun administradorAbreElPanelYCancelaSinGuardar() {
        abrirPerfil("admin@pro.test")
        pulsar("Usuarios y permisos")
        app.waitUntil(timeoutMillis = 15000) {
            app.onAllNodesWithText("Buscar nombre, correo o rol").fetchSemanticsNodes().isNotEmpty()
        }
        app.onNode(hasSetTextAction()).performTextInput("repartidor@")
        app.onNodeWithText("repartidor@insertcode.cl").performClick()
        app.onNodeWithText("Crear y cotizar pedidos").performScrollTo().performClick()
        pulsar("Guardar permisos")
        app.onNodeWithText("Revisar").performClick()
        pulsar("Cancelar")
        app.onNodeWithText("Usuarios y permisos").assertExists()
    }

    @Test fun vendedorSinAccesoAlPanel() {
        abrirPerfil("vendedor@insertcode.cl")
        app.onNodeWithText("Mi perfil").assertExists()
        app.onNodeWithText("Usuarios y permisos").assertDoesNotExist()
    }
}
