package negocio;

import java.util.*;
import static negocio.Pedido.*;

/** El rol propone una plantilla. Los permisos de pedido no conceden administración de cuentas. */
public class Permisos {
    public static final String CREAR = "CREAR", PENDIENTES = "EDITAR_PENDIENTES",
        OTROS = "EDITAR_OTROS", AVANZAR = "AVANZAR", CORREGIR = "CORREGIR", ELIMINAR = "ELIMINAR";
    public static final List<String> ACCIONES = Collections.unmodifiableList(
        Arrays.asList(CREAR, PENDIENTES, OTROS, AVANZAR, CORREGIR, ELIMINAR));
    public static final List<String> ROLES = Collections.unmodifiableList(
        Arrays.asList("VENDEDOR", "REPARTIDOR", "OPERADOR", "SUPERVISOR", "ADMIN"));

    private final List<String> acciones;
    private Permisos(Collection<String> valores) {
        List<String> copia = new ArrayList<>(ACCIONES);
        copia.retainAll(valores);
        if (copia.size() != valores.size() || (copia.contains(CORREGIR) && !copia.contains(AVANZAR)))
            throw new IllegalArgumentException("Combinación de permisos inválida.");
        acciones = Collections.unmodifiableList(copia);
    }
    public List<String> acciones() { return acciones; }
    public boolean crear() { return acciones.contains(CREAR); }
    public boolean editar(Pedido pedido) {
        return acciones.contains(PENDIENTE.equals(pedido.estado) ? PENDIENTES : OTROS);
    }
    public boolean eliminar() { return acciones.contains(ELIMINAR); }
    public boolean administrar() { return false; }
    public boolean cambiar(String actual, String destino) {
        int desde = Reglas.estados.indexOf(actual), hasta = Reglas.estados.indexOf(destino);
        return desde >= 0 && hasta >= 0 && (desde == hasta || acciones.contains(CORREGIR)
            || (acciones.contains(AVANZAR) && hasta == desde + 1));
    }
    private static class Supervisor extends Permisos {
        Supervisor() { this(Arrays.asList(CREAR, PENDIENTES, OTROS, AVANZAR, CORREGIR)); }
        Supervisor(Collection<String> acciones) { super(acciones); }
    }
    private static final class Administrador extends Supervisor {
        Administrador() { super(ACCIONES); }
        @Override public boolean administrar() { return true; }
    }
    public static Permisos para(String rol) {
        switch (rol) {
            case "ADMIN": return new Administrador();
            case "SUPERVISOR": return new Supervisor();
            case "VENDEDOR": return new Permisos(Arrays.asList(CREAR, PENDIENTES));
            case "OPERADOR": return new Permisos(Arrays.asList(CREAR, AVANZAR));
            case "REPARTIDOR": return new Permisos(Collections.singletonList(AVANZAR));
            default: throw new IllegalArgumentException("Perfil sin autorización.");
        }
    }
    public static Permisos configurar(String rol, Collection<String> valores) {
        Permisos base = para(rol);
        if (valores == null) return base; // Compatibilidad con perfiles existentes.
        Permisos individual = new Permisos(valores);
        if (base.administrar() && !individual.acciones.equals(ACCIONES))
            throw new IllegalArgumentException("El administrador necesita todos los permisos.");
        return base.administrar() ? base : individual;
    }
    public static Permisos para(Usuario usuario) {
        return configurar(usuario.rol, usuario.permisos);
    }
}
