package negocio;

import java.util.List;

/** El panel solo necesita identidad, permisos y versión. Distingue Google de la cuenta con clave. */
public final class FichaAcceso {
    public final String id, nombre, correo, rol;
    public final boolean google, protegido;
    public final int revision;
    public final List<String> permisos;
    public FichaAcceso(String id, Usuario perfil, boolean google, boolean protegido) {
        this.id = id;
        this.nombre = perfil.nombre;
        this.correo = perfil.correo;
        this.rol = perfil.rol;
        this.google = google;
        this.protegido = protegido;
        this.revision = perfil.revision;
        this.permisos = Permisos.para(perfil).acciones();
    }
}
