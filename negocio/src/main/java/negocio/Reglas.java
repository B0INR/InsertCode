package negocio;

import java.util.*;

public final class Reglas {
    private Reglas() {}
    public static final List<String> estados = Collections.unmodifiableList(
        Arrays.asList(Pedido.PENDIENTE, Pedido.RUTA, Pedido.ENTREGADO));
    public static String email(String correo) { return correo.trim().toLowerCase(Locale.ROOT); }
    public static String corto(String texto, int min, int max) {
        String limpio = texto.trim();
        return limpio.length() >= min && limpio.length() <= max && !limpio.matches(".*[\\p{Cntrl}].*")
            ? null : "Usa entre " + min + " y " + max + " caracteres.";
    }
    public static String correo(String valor) {
        String v = email(valor);
        return v.length() <= 150 && v.matches("[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}")
                ? null : "Escribe un correo válido.";
    }
    public static String clave(String valor) {
        return valor.length() >= 6 && valor.length() <= 128 && !valor.trim().isEmpty()
            ? null : "La contraseña debe tener de 6 a 128 caracteres.";
    }
    public static String repetir(String clave, String copia) {
        return clave.equals(copia) ? null : "Las contraseñas no coinciden.";
    }
    public static String telefono(String texto) {
        String v = texto.trim().replace(" ", "");
        return v.isEmpty() || v.matches("\\+?[0-9]{8,15}") ? null : "Usa entre 8 y 15 dígitos.";
    }
    public static String precio(String texto) {
        return texto.matches("[1-9][0-9]{0,8}") ? null : "Ingresa de 1 a 999.999.999 CLP sin puntos.";
    }
    public static String codigo(String texto) {
        return texto.trim().matches("[0-9A-Fa-f]{16}") ? null : "Ingresa los 16 caracteres del código.";
    }
    public static void exigir(String error) {
        if (error != null) throw new IllegalArgumentException(error);
    }
    public static void pedido(Pedido p) {
        exigir(corto(p.cliente, 2, 80));
        exigir(corto(p.producto, 2, 120));
        exigir(precio(Integer.toString(p.precio)));
        if (!p.getDireccion().trim().isEmpty()) exigir(corto(p.getDireccion(), 4, 180));
        if (!estados.contains(p.estado)) throw new IllegalArgumentException("Estado desconocido.");
    }
    public static void perfil(String nombre, String telefono) {
        exigir(corto(nombre, 2, 60));
        exigir(telefono(telefono));
    }
}
