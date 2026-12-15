package negocio;

import java.util.*;
import static negocio.Pedido.*;

/** Casos compartidos entre JUnit y el ejecutor sin dependencias para el laboratorio. */
public final class Casos {
    private static final String EMAIL = "ana@ejemplo.cl";
    private static final Pedido NUEVO = new Pedido(0, " Cliente ", " Terminal ", 1000, PENDIENTE, " Santiago ", 1);

    static final class Memoria implements PedidosLocales.Disco, CuentasLocales.Disco {
        private List<Pedido> filas = new ArrayList<>();
        private final Map<String, CuentasLocales.Cuenta> cuentas = new HashMap<>();
        private int numero;
        boolean error;
        public int ultimoId() { return numero; }
        public List<Pedido> leer() { return filas; }
        public void escribir(List<Pedido> nuevos, int ultimo) {
            if (error) throw new IllegalStateException("Sin espacio");
            filas = nuevos;
            numero = ultimo;
        }
        public Set<String> identificadores() { return cuentas.keySet(); }
        public CuentasLocales.Cuenta buscar(String id) { return cuentas.get(id); }
        public void guardar(String id, CuentasLocales.Cuenta cuenta) { cuentas.put(id, cuenta); }
    }
    static void comprobar(boolean ok) {
        if (!ok) throw new AssertionError("No se cumple el resultado esperado.");
    }
    static void rechazar(Runnable accion) {
        try { accion.run(); }
        catch (IllegalStateException | IllegalArgumentException esperado) { return; }
        throw new AssertionError("La operación se aceptó indebidamente.");
    }
    static void formularios() {
        comprobar(Reglas.corto("X", 2, 60) != null && Reglas.corto("Ana", 2, 60) == null);
        comprobar(Reglas.correo(" ANa@Ejemplo.CL ") == null && Reglas.correo("ana@") != null);
        comprobar(Reglas.clave("   ") != null && Reglas.clave("      ") != null && Reglas.clave("prueba1") == null);
        comprobar(Reglas.repetir("a","b") != null && Reglas.repetir("a","a") == null);
        comprobar(Reglas.telefono("") == null && Reglas.telefono("+56 987654321") == null);
        comprobar(Reglas.telefono("123A") != null && Reglas.codigo("abc") != null);
        for (String valor : Arrays.asList("0", "-1", "1.20", "9999999999", "", "a")) comprobar(Reglas.precio(valor) != null);
        comprobar(Reglas.precio("999999999") == null && Reglas.precio("1") == null);
        rechazar(() -> Reglas.pedido(NUEVO.conEstado("PAGADO")));
        rechazar(() -> Reglas.pedido(new Pedido(0, "A", "POS", 1, RUTA, "", 1)));
        rechazar(() -> Reglas.pedido(new Pedido(0, "Ana", "POS", 1, RUTA, "X", 1)));
        rechazar(() -> Reglas.perfil("Ana", "ABC"));
    }
    static void indicadores() {
        Pedido grande = new Pedido(3, "Victoria", "Software", 999999999, ENTREGADO, null, 0);
        comprobar(grande.getDireccion().isEmpty() && grande.getVersion() == 1);
        Resumen r = new Resumen(Arrays.asList(NUEVO, NUEVO.conEstado(RUTA), grande, grande, grande));
        comprobar(r.ventas == 2999999997L && r.entregados == 3 && r.enRuta == 1 && r.pendientes == 1);
        comprobar(new Resumen(Collections.emptyList()).ventas == 0);
        rechazar(() -> new Resumen(Collections.singletonList(NUEVO.conEstado("DESCONOCIDO"))));
    }
    static void roles() {
        Permisos admin = Permisos.para("ADMIN"), supervisor = Permisos.para("SUPERVISOR");
        comprobar(admin.eliminar() && !supervisor.eliminar() && supervisor.crear() && supervisor.editar(NUEVO));
        comprobar(supervisor.cambiar(ENTREGADO, PENDIENTE) && !supervisor.cambiar(RUTA, "??"));
        Permisos ventas = Permisos.para("VENDEDOR"), ruta = Permisos.para("REPARTIDOR"), op = Permisos.para("OPERADOR");
        comprobar(ventas.crear() && ventas.editar(NUEVO) && !ventas.editar(NUEVO.conEstado(RUTA)));
        comprobar(!ventas.cambiar(PENDIENTE, RUTA) && ventas.cambiar(PENDIENTE, PENDIENTE));
        comprobar(!ruta.crear() && !ruta.editar(NUEVO) && !ruta.eliminar() && op.crear());
        comprobar(ruta.cambiar(PENDIENTE, RUTA) && ruta.cambiar(RUTA, ENTREGADO));
        comprobar(!op.cambiar(PENDIENTE, ENTREGADO) && !ruta.cambiar(RUTA, PENDIENTE));
        rechazar(() -> Permisos.para("OTRO"));
    }
    static void cicloPedido() {
        Memoria d = new Memoria();
        RepositorioPedidos repo = new RepositorioPedidos(new PedidosLocales(d), "ADMIN");
        comprobar(repo.cargar().isEmpty());
        Pedido uno = repo.guardar(NUEVO).get(0);
        comprobar(uno.id == 1 && uno.cliente.equals("Cliente") && uno.getDireccion().equals("Santiago"));
        Pedido dos = repo.guardar(NUEVO).get(0);
        comprobar(dos.id == 2 && repo.actuales().size() == 2);
        Pedido entrega = repo.guardar(dos.conEstado(ENTREGADO)).get(0);
        comprobar(entrega.getVersion() == 2 && new Resumen(repo.cargar()).ventas == 1000);
        rechazar(() -> repo.eliminar(dos));
        comprobar(repo.eliminar(entrega).size() == 1);
        comprobar(repo.guardar(NUEVO).get(0).id == 3);
        d.error = true;
        rechazar(() -> repo.guardar(NUEVO));
        comprobar(repo.actuales().size() == 2);
        rechazar(() -> repo.guardar(NUEVO.conEstado(RUTA)));
    }
    static void concurrencia() {
        Memoria d = new Memoria();
        PedidosLocales fuente = new PedidosLocales(d);
        RepositorioPedidos v = new RepositorioPedidos(fuente, "VENDEDOR");
        RepositorioPedidos r = new RepositorioPedidos(fuente, "REPARTIDOR");
        Pedido p = v.guardar(NUEVO).get(0);
        rechazar(() -> v.eliminar(p));
        rechazar(() -> v.guardar(p.conEstado(RUTA)));
        rechazar(() -> r.guardar(NUEVO));
        r.cargar();
        rechazar(() -> r.guardar(new Pedido(p.id, p.cliente, p.producto, 500, RUTA, p.getDireccion(), p.getVersion())));
        Pedido etapa = r.guardar(p.conEstado(RUTA)).get(0);
        rechazar(() -> v.guardar(p));
        comprobar(v.cargar().get(0).estado.equals(RUTA));
        rechazar(() -> v.guardar(p));
        comprobar(r.guardar(etapa.conEstado(ENTREGADO)).get(0).getVersion() == 3);
        rechazar(() -> fuente.eliminar(etapa));
    }
    static void cuentas() {
        Memoria d = new Memoria();
        CuentasLocales c = new CuentasLocales(d);
        String respaldo = c.registrar(" Ana ", " Ana@ejemplo.cl ", "abc123");
        comprobar(respaldo.length() == 16 && !d.buscar(EMAIL).hash.equals("abc123"));
        rechazar(() -> c.registrar("Ana", EMAIL, "abc123"));
        rechazar(() -> c.registrar("Ana", "ADMIN@pro.test", "abc123"));
        rechazar(() -> c.autenticar(EMAIL, "abc124"));
        Usuario ana = c.autenticar(EMAIL, "abc123").usuario;
        comprobar(ana.rol.equals("VENDEDOR") && ana.nombre.equals("Ana"));
        c.editar(ana, false, "Anita", "+56 987654321");
        comprobar(c.autenticar(EMAIL, "abc123").usuario.nombre.equals("Anita"));
        String otro = c.recuperar(EMAIL, respaldo, "nueva123");
        comprobar(!otro.equals(respaldo));
        rechazar(() -> c.recuperar(EMAIL, respaldo, "otraclave"));
        rechazar(() -> c.autenticar(EMAIL, "abc123"));
        comprobar(c.autenticar(EMAIL, "nueva123").usuario.telefono.equals("+56 987654321"));
        rechazar(() -> c.recuperar("admin@pro.test", otro, "nueva123"));
    }
    static void identidades() {
        Memoria d = new Memoria();
        CuentasLocales c = new CuentasLocales(d);
        String admin = "admin@pro.test";
        Usuario a = c.autenticar(admin, "123456").usuario;
        comprobar(a.rol.equals("ADMIN"));
        rechazar(() -> c.autenticar(admin, "errada"));
        c.editar(a, false, "Directora", "");
        Usuario g = c.google(admin, "Google");
        comprobar(g.rol.equals("VENDEDOR"));
        c.editar(g, true, "Otra persona", "");
        comprobar(c.google(admin, "Google").nombre.equals("Otra persona"));
        comprobar(c.autenticar(admin, "123456").usuario.nombre.equals("Directora"));
        comprobar(c.autenticar("operador@insertcode.cl", "123456").usuario.rol.equals("OPERADOR"));
    }
    static void migracion() {
        Memoria d = new Memoria();
        Usuario perfil = new Usuario("Ana", EMAIL, "VENDEDOR", "");
        d.guardar(EMAIL, new CuentasLocales.Cuenta(perfil, "sal", "84d82733941478412ee87733258f910467cd5991c254907214fcb4b3067a4c38", "", true));
        CuentasLocales c = new CuentasLocales(d);
        CuentasLocales.Acceso primera = c.autenticar(EMAIL, "abc123");
        comprobar(primera.codigo.length() == 16 && !d.buscar(EMAIL).anterior);
        comprobar(c.autenticar(EMAIL, "abc123").codigo == null);
    }
    static FichaAcceso ficha(CuentasLocales c, String id) {
        return c.usuarios().stream().filter(f -> f.id.equals(id)).findFirst().orElseThrow(AssertionError::new);
    }
    static void gestionLocal() {
        Memoria d = new Memoria();
        CuentasLocales c = new CuentasLocales(d);
        String root = "admin@pro.test";
        String clave = "abc123";
        String codigo = c.registrar("Prueba", EMAIL, clave);
        rechazar(c::usuarios);
        c.autenticar(EMAIL, clave);
        rechazar(c::usuarios);
        rechazar(() -> c.asignar(EMAIL, "ADMIN", Permisos.ACCIONES, 0));
        c.google(EMAIL, "Google");
        c.autenticar(root, "123456");
        comprobar(c.usuarios().size() == 7 && ficha(c, root).protegido);
        rechazar(() -> c.asignar(root, "VENDEDOR", Collections.emptyList(), 0));
        rechazar(() -> c.asignar("ausente", "VENDEDOR", Collections.emptyList(), 0));
        rechazar(() -> c.asignar(EMAIL, "OPERADOR", null, 0));
        rechazar(() -> c.asignar(EMAIL, "ADMIN", Collections.emptyList(), 0));
        rechazar(() -> c.asignar(EMAIL, "OPERADOR", Arrays.asList("AVANZAR", "AVANZAR"), 0));
        rechazar(() -> c.asignar(EMAIL, "OPERADOR", Collections.singletonList("CORREGIR"), 0));
        rechazar(() -> c.asignar(EMAIL, "OTRO", Collections.emptyList(), 0));
        rechazar(() -> c.asignar(EMAIL, "OPERADOR", Collections.singletonList("ESCOGER_ROL"), 0));
        FichaAcceso resultado = c.asignar(EMAIL, "REPARTIDOR", Arrays.asList("AVANZAR", "CREAR"), 0);
        comprobar(resultado.revision == 1 && resultado.permisos.contains("CREAR") && !resultado.google);
        rechazar(() -> c.asignar(EMAIL, "VENDEDOR", Collections.emptyList(), 0));
        comprobar(ficha(c, "google:" + EMAIL).rol.equals("VENDEDOR"));
        c.asignar("google:" + EMAIL, "SUPERVISOR", Collections.emptyList(), 0);
        Usuario google = c.google(EMAIL, "Google");
        comprobar(google.rol.equals("SUPERVISOR") && Permisos.para(google).acciones().isEmpty());
        rechazar(() -> c.editar(google, false, "Suplantación", ""));
        Usuario activa = c.autenticar(EMAIL, clave).usuario;
        comprobar(activa.rol.equals("REPARTIDOR") && Permisos.para(activa).crear());
        Usuario editada = c.editar(new Usuario("Mal", EMAIL, "ADMIN", ""), false, "Editada", "");
        comprobar(!Permisos.para(editada).administrar() && editada.revision == 1);
        c.recuperar(EMAIL, codigo, "nueva123");
        Usuario recuperada = new CuentasLocales(d).autenticar(EMAIL, "nueva123").usuario;
        comprobar(recuperada.permisos.equals(resultado.permisos) && recuperada.rol.equals("REPARTIDOR"));
        c.cerrar();
        rechazar(c::usuarios);
    }

    static void delegacion() {
        Memoria d = new Memoria();
        String principal = "admin@pro.test", otra = "repartidor@insertcode.cl";
        CuentasLocales a = new CuentasLocales(d), b = new CuentasLocales(d);
        a.autenticar(principal, "123456");
        b.autenticar(otra, "123456");
        rechazar(b::usuarios);
        a.asignar(otra, "ADMIN", Permisos.ACCIONES, 0);
        comprobar(ficha(b, otra).protegido && ficha(b, principal).protegido);
        rechazar(() -> b.asignar(principal, "VENDEDOR", Collections.emptyList(), 0));
        rechazar(() -> b.asignar(otra, "VENDEDOR", Collections.emptyList(), 1));
        a.asignar(otra, "REPARTIDOR", Collections.emptyList(), 1);
        rechazar(b::usuarios);
        comprobar(!Permisos.para(b.autenticar(otra, "123456").usuario).administrar());
    }

    static void autorizacionIndividual() {
        Memoria d = new Memoria();
        RepositorioPedidos repo = new RepositorioPedidos(new PedidosLocales(d), "ADMIN");
        Pedido p = repo.guardar(NUEVO).get(0);
        Usuario sin = new Usuario("Ana", EMAIL, "SUPERVISOR", "", Collections.emptyList(), 1);
        repo.actualizarAcceso(sin);
        rechazar(() -> repo.guardar(NUEVO));
        rechazar(() -> repo.guardar(p));
        rechazar(() -> repo.guardar(p.conEstado(RUTA)));
        rechazar(() -> repo.eliminar(p));
        Usuario con = new Usuario("Ana", EMAIL, "VENDEDOR", "", Arrays.asList("AVANZAR", "ELIMINAR"), 2);
        repo.actualizarAcceso(con);
        Pedido enRuta = repo.guardar(p.conEstado(RUTA)).get(0);
        comprobar(!Permisos.para(con).administrar());
        comprobar(repo.eliminar(enRuta).isEmpty());
        comprobar(!Permisos.para("ADMIN").cambiar("estado inválido", RUTA));
    }

    public static void main(String[] args) {
        formularios(); indicadores(); roles(); cicloPedido();
        concurrencia(); cuentas(); identidades(); migracion();
        gestionLocal(); delegacion(); autorizacionIndividual();
        System.out.println("11 grupos de pruebas de negocio correctos");
    }
}
