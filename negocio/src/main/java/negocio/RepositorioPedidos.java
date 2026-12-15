package negocio;
import java.util.*;

/** Envía cambios solo tras verificar el rol y la revisión del formulario. */
public final class RepositorioPedidos {
    public interface Fuente {
        List<Pedido> listar();
        Pedido crear(Pedido nuevo);
        Pedido cambiar(Pedido editado);
        void eliminar(Pedido anterior);
    }
    private final Fuente fuente;
    private Permisos permiso;
    private List<Pedido> filas = Collections.emptyList();

    public RepositorioPedidos(Fuente fuente, String rol) {
        this.fuente = fuente;
        this.permiso = Permisos.para(rol);
    }
    public void actualizarAcceso(Usuario usuario) {
        permiso = Permisos.para(usuario);
    }
    private void publicar(List<Pedido> lista) {
        ArrayList<Pedido> copia = new ArrayList<>(lista);
        Collections.sort(copia, (a, b) -> Integer.compare(b.id, a.id));
        filas = Collections.unmodifiableList(copia);
    }
    public List<Pedido> cargar() {
        publicar(fuente.listar());
        return filas;
    }
    public List<Pedido> actuales() { return filas; }
    private Pedido vigente(Pedido edicion) {
        for (Pedido p : filas) {
            if (p.id == edicion.id && p.getVersion() == edicion.getVersion()) return p;
        }
        throw new IllegalStateException("El pedido cambió. Cierra la edición y vuelve a abrirlo.");
    }
    private void permitir(boolean permitido) {
        if (!permitido) throw new IllegalArgumentException("No tienes permiso para esta operación.");
    }
    public List<Pedido> guardar(Pedido dato) {
        Reglas.pedido(dato);
        Pedido normal = dato.guardarComo(dato.id, dato.getVersion());
        List<Pedido> salida = new ArrayList<>(filas);
        if (dato.id == 0) {
            permitir(permiso.crear() && Pedido.PENDIENTE.equals(dato.estado));
            salida.add(fuente.crear(normal));
        } else {
            Pedido previo = vigente(dato);
            permitir(permiso.editar(previo) || previo.mismoDetalle(normal));
            permitir(permiso.cambiar(previo.estado, normal.estado));
            permitir(permiso.editar(previo) || !previo.estado.equals(normal.estado));
            salida.set(salida.indexOf(previo), fuente.cambiar(normal));
        }
        publicar(salida);
        return filas;
    }
    public List<Pedido> eliminar(Pedido dato) {
        permitir(permiso.eliminar());
        Pedido previo = vigente(dato);
        fuente.eliminar(previo);
        List<Pedido> salida = new ArrayList<>(filas);
        salida.remove(previo);
        publicar(salida);
        return filas;
    }
}
