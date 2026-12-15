package negocio;

import java.util.Collection;
import java.util.List;

/** Perfil sin claves. Una lista vacía equivale a solo lectura, null conserva los valores del rol. */
public final class Usuario {
    public final String nombre, correo, rol, telefono;
    public final int revision;
    public final List<String> permisos;
    public Usuario(String nombre, String correo, String rol, String telefono) {
        this(nombre, correo, rol, telefono, null, 0);
    }
    public Usuario(String nombre, String correo, String rol, String telefono, Collection<String> permisos, int revision) {
        this.nombre = nombre;
        this.correo = correo;
        this.rol = rol;
        this.telefono = telefono;
        this.permisos = Permisos.configurar(rol, permisos).acciones();
        this.revision = revision;
    }
}
