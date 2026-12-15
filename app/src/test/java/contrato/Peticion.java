package contrato;

import okhttp3.Request;

public final class Peticion {
    public static String metodo(Request peticion) { return peticion.method(); }
    public static String url(Request peticion) { return peticion.url().toString(); }
    public static boolean tieneCuerpo(Request peticion) { return peticion.body() != null; }
}
