package negocio;

public final class Pedido {
    public static final String PENDIENTE = "PENDIENTE", RUTA = "EN RUTA", ENTREGADO = "ENTREGADO";
    public final int id, precio;
    public final String cliente, producto, estado;
    private final String direccion;
    private final int version;

    public Pedido(int id, String cliente, String producto, int precio, String estado, String direccion, int version) {
        this.id = id;
        this.cliente = cliente;
        this.producto = producto;
        this.precio = precio;
        this.estado = estado;
        this.direccion = direccion;
        this.version = version;
    }

    // Un pedido guardado por la versión anterior no tenía destino ni versión.
    public String getDireccion() { return direccion == null ? "" : direccion; }
    public int getVersion() { return Math.max(version, 1); }
    public Pedido conEstado(String nuevo) {
        return new Pedido(id, cliente, producto, precio, nuevo, getDireccion(), getVersion());
    }
    public Pedido guardarComo(int numero, int revision) {
        return new Pedido(numero, cliente.trim(), producto.trim(), precio, estado, getDireccion().trim(), revision);
    }
    public boolean mismoDetalle(Pedido otro) {
        return precio == otro.precio && cliente.equals(otro.cliente) &&
                producto.equals(otro.producto) && getDireccion().equals(otro.getDireccion());
    }
}
