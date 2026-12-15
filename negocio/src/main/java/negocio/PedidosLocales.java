package negocio;
import java.util.*;

public final class PedidosLocales implements RepositorioPedidos.Fuente {
    public interface Disco {
        List<Pedido> leer();
        int ultimoId();
        void escribir(List<Pedido> datos, int ultimo);
    }
    private final Disco disco;
    public PedidosLocales(Disco disco) { this.disco = disco; }
    @Override public List<Pedido> listar() { return new ArrayList<>(disco.leer()); }
    private int ultimo(List<Pedido> datos) {
        int n = disco.ultimoId();
        for (Pedido p : datos) n = Math.max(n, p.id);
        return n;
    }
    @Override public Pedido crear(Pedido nuevo) {
        List<Pedido> datos = listar();
        int n = ultimo(datos) + 1;
        Pedido resultado = nuevo.guardarComo(n, 1);
        datos.add(resultado);
        disco.escribir(datos, n);
        return resultado;
    }
    private int indice(List<Pedido> datos, Pedido actual) {
        for (int i = 0; i < datos.size(); i++) {
            Pedido p = datos.get(i);
            if (p.id == actual.id && p.getVersion() == actual.getVersion()) return i;
        }
        throw new IllegalStateException("Datos desactualizados. Actualiza la lista.");
    }
    @Override public Pedido cambiar(Pedido editado) {
        List<Pedido> datos = listar();
        Pedido siguiente = editado.guardarComo(editado.id, editado.getVersion() + 1);
        datos.set(indice(datos, editado), siguiente);
        disco.escribir(datos, ultimo(datos));
        return siguiente;
    }
    @Override public void eliminar(Pedido actual) {
        List<Pedido> datos = listar();
        int n = ultimo(datos);
        datos.remove(indice(datos, actual));
        disco.escribir(datos, n);
    }
}
