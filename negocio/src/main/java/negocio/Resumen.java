package negocio;
import java.util.List;

public final class Resumen {
    public final int pendientes, enRuta, entregados;
    public final long ventas;
    public Resumen(List<Pedido> filas) {
        int p = 0, r = 0, e = 0;
        long v = 0;
        for (Pedido fila : filas) {
            switch (fila.estado) {
                case Pedido.PENDIENTE: p++; break;
                case Pedido.RUTA: r++; break;
                case Pedido.ENTREGADO: e++; v += fila.precio; break;
                default: throw new IllegalArgumentException("Estado de pedido desconocido.");
            }
        }
        pendientes = p;
        enRuta = r;
        entregados = e;
        ventas = v;
    }
}
