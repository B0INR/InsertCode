package negocio;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import static negocio.Reglas.*;

/** Credenciales exclusivamente del espacio local de demostración. */
public final class CuentasLocales {
    public interface Disco {
        Set<String> identificadores();
        Cuenta buscar(String id);
        void guardar(String id, Cuenta cuenta);
    }
    public static final class Cuenta {
        public final Usuario perfil;
        public final String sal, hash, respaldo;
        public final boolean anterior;
        public Cuenta(Usuario perfil, String sal, String hash, String respaldo, boolean anterior) {
            this.perfil = perfil;
            this.sal = sal;
            this.hash = hash;
            this.respaldo = respaldo;
            this.anterior = anterior;
        }
    }
    public static final class Acceso {
        public final Usuario usuario;
        public final String codigo;
        public Acceso(Usuario usuario, String codigo) { this.usuario = usuario; this.codigo = codigo; }
    }
    private static final Map<String, Usuario> EJEMPLOS = new HashMap<>();
    static {
        demo("Administrador", "admin@pro.test", "ADMIN");
        demo("Supervisor", "supervisor@insertcode.cl", "SUPERVISOR");
        demo("Vendedor Terreno", "vendedor@insertcode.cl", "VENDEDOR");
        demo("Operador", "operador@insertcode.cl", "OPERADOR");
        demo("Repartidor", "repartidor@insertcode.cl", "REPARTIDOR");
    }
    private static void demo(String nombre, String correo, String rol) {
        EJEMPLOS.put(correo, new Usuario(nombre, correo, rol, ""));
    }
    private final Disco disco;
    private String activa;
    private static final String PRINCIPAL = "admin@pro.test";
    public void cerrar() { activa = null; }
    public CuentasLocales(Disco disco) { this.disco = disco; }

    private static String hex(byte[] datos) {
        char[] digitos = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder();
        for (byte b : datos) sb.append(digitos[(b & 255) >>> 4]).append(digitos[b & 15]);
        return sb.toString();
    }
    private static String aleatorio(int longitud) {
        byte[] bytes = new byte[longitud];
        new SecureRandom().nextBytes(bytes);
        return hex(bytes);
    }
    private static String digest(String texto) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) { throw new IllegalStateException(ex); }
    }
    private static String derivar(String sal, String clave) {
        // Compatible con Android 7.1. Nunca se ejecuta en el hilo de UI.
        PBEKeySpec spec = new PBEKeySpec(clave.toCharArray(), sal.getBytes(StandardCharsets.UTF_8), 210000, 256);
        try {
            return hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException ex) { throw new IllegalStateException(ex); }
        finally { spec.clearPassword(); }
    }
    private static boolean igual(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
    private String emitir(Usuario usuario, String clave) {
        String sal = aleatorio(16), codigo = aleatorio(8);
        disco.guardar(usuario.correo, new Cuenta(usuario, sal, derivar(sal, clave), digest(sal + codigo), false));
        return codigo;
    }
    public String registrar(String nombre, String correo, String clave) {
        exigir(corto(nombre, 2, 60));
        exigir(correo(correo));
        exigir(clave(clave));
        String id = email(correo);
        if (EJEMPLOS.containsKey(id) || disco.buscar(id) != null)
            throw new IllegalArgumentException("El correo ya está registrado.");
        return emitir(new Usuario(nombre.trim(), id, "VENDEDOR", ""), clave);
    }
    public Acceso autenticar(String correo, String clave) {
        String id = email(correo);
        Cuenta cuenta = disco.buscar(id);
        if (EJEMPLOS.containsKey(id)) {
            if ("123456".equals(clave)) {
                activa = id;
                return new Acceso(cuenta == null ? EJEMPLOS.get(id) : cuenta.perfil, null);
            }
        } else if (cuenta != null && !cuenta.hash.isEmpty()) {
            String valor = cuenta.anterior ? digest(cuenta.sal + ":" + clave) : derivar(cuenta.sal, clave);
            if (igual(cuenta.hash, valor)) {
                String codigo = cuenta.anterior ? emitir(cuenta.perfil, clave) : null;
                activa = id;
                return new Acceso(cuenta.perfil, codigo);
            }
        }
        throw new IllegalArgumentException("Revisa el correo, la contraseña y el modo elegido.");
    }
    public String recuperar(String correo, String codigo, String clave) {
        exigir(correo(correo));
        exigir(codigo(codigo));
        exigir(clave(clave));
        String id = email(correo);
        Cuenta cuenta = disco.buscar(id);
        if (cuenta == null || EJEMPLOS.containsKey(id) ||
            !igual(cuenta.respaldo, digest(cuenta.sal + codigo.trim().toLowerCase(Locale.ROOT))))
            throw new IllegalArgumentException("El correo o el código de recuperación no coinciden.");
        return emitir(cuenta.perfil, clave);
    }
    public Usuario google(String correo, String nombre) {
        String id = email(correo);
        exigir(correo(id));
        String llave = "google:" + id;
        Cuenta guardada = disco.buscar(llave);
        if (guardada == null) {
            guardada = new Cuenta(new Usuario(nombre, id, "VENDEDOR", ""), "", "", "", false);
            disco.guardar(llave, guardada);
        }
        activa = llave;
        return guardada.perfil;
    }
    private Cuenta obtener(String id) {
        Cuenta cuenta = disco.buscar(id);
        if (cuenta != null) return cuenta;
        Usuario ejemplo = EJEMPLOS.get(id);
        if (ejemplo != null) return new Cuenta(ejemplo, "", "", "", false);
        throw new IllegalArgumentException("La cuenta ya no está disponible.");
    }
    private void comprobarAdmin() {
        if (activa == null || !Permisos.para(obtener(activa).perfil).administrar())
            throw new IllegalArgumentException("Solo un administrador puede gestionar permisos.");
    }
    private FichaAcceso ficha(String id, Usuario u) {
        return new FichaAcceso(id, u, id.startsWith("google:"), id.equals(activa) || PRINCIPAL.equals(id));
    }
    public List<FichaAcceso> usuarios() {
        comprobarAdmin();
        Set<String> ids = new TreeSet<>(EJEMPLOS.keySet());
        ids.addAll(disco.identificadores());
        List<FichaAcceso> lista = new ArrayList<>();
        for (String id : ids) lista.add(ficha(id, obtener(id).perfil));
        lista.sort((a, b) -> a.nombre.compareToIgnoreCase(b.nombre));
        return lista;
    }
    public FichaAcceso asignar(String id, String rol, List<String> permisos, int revision) {
        comprobarAdmin();
        Cuenta c = obtener(id);
        Usuario u = c.perfil;
        if (ficha(id, u).protegido) throw new IllegalArgumentException("Esta cuenta está protegida.");
        if (u.revision != revision) throw new IllegalStateException("Se modificó la cuenta. Actualiza la lista.");
        if (permisos == null) throw new IllegalArgumentException("Selecciona los permisos.");
        Usuario nuevo = new Usuario(u.nombre, u.correo, rol, u.telefono, permisos, u.revision + 1);
        disco.guardar(id, new Cuenta(nuevo, c.sal, c.hash, c.respaldo, c.anterior));
        return ficha(id, nuevo);
    }
    public Usuario editar(Usuario actual, boolean google, String nombre, String telefono) {
        perfil(nombre, telefono);
        String id = (google ? "google:" : "") + actual.correo;
        if (!id.equals(activa)) throw new IllegalArgumentException("La sesión no corresponde a este perfil.");
        Cuenta c = obtener(id);
        Usuario u = c.perfil;
        Usuario modificado = new Usuario(nombre.trim(), u.correo, u.rol, telefono.trim(), u.permisos, u.revision);
        disco.guardar(id, new Cuenta(modificado, c.sal, c.hash, c.respaldo, c.anterior));
        return modificado;
    }
}
