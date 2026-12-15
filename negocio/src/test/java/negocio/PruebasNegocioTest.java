package negocio;

import org.junit.Test;

public class PruebasNegocioTest {
    @Test public void validacionesPorCampo() { Casos.formularios(); }
    @Test public void ventasYEstados() { Casos.indicadores(); }
    @Test public void politicasDeLosCincoRoles() { Casos.roles(); }
    @Test public void altaEdicionBajaYFalloDeDisco() { Casos.cicloPedido(); }
    @Test public void permisosYConflictosEntreSesiones() { Casos.concurrencia(); }
    @Test public void registroPerfilYRecuperacion() { Casos.cuentas(); }
    @Test public void separacionDeGoogleYCorreo() { Casos.identidades(); }
    @Test public void conservaCuentasDeLaVersionAnterior() { Casos.migracion(); }
    @Test public void gestionYConservacionDePermisos() { Casos.gestionLocal(); }
    @Test public void protegerAlAdministradorYRevocarAcceso() { Casos.delegacion(); }
    @Test public void reglasPersonalizadasEnPedidos() { Casos.autorizacionIndividual(); }
}
