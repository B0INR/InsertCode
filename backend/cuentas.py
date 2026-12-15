"""Servicio de identidad y perfil. HTTP local, sesiones opacas y códigos de un solo uso."""
import hashlib
import hmac
import json
import os
import re
import secrets
import time
import urllib.request
import urllib.error
from permisos import efectivos, ficha, normalizar
from comun import DATOS, Error, campo, conexion, servidor, validar

DEMO = [
    ("admin@pro.test", "Administrador", "ADMIN"),
    ("supervisor@insertcode.cl", "Supervisor", "SUPERVISOR"),
    ("vendedor@insertcode.cl", "Vendedor Terreno", "VENDEDOR"),
    ("operador@insertcode.cl", "Operador", "OPERADOR"),
    ("repartidor@insertcode.cl", "Repartidor", "REPARTIDOR"),
]


def hash_texto(texto):
    return hashlib.sha256(texto.encode()).hexdigest()


def clave_hash(clave, sal):
    return hashlib.pbkdf2_hmac("sha256", clave.encode(), sal.encode(), 600000).hex()


def credenciales(clave):
    sal, codigo = secrets.token_hex(16), secrets.token_hex(8)
    return (sal, clave_hash(clave, sal), hash_texto(sal + codigo)), codigo


def correo(datos):
    email = campo(datos, "correo", 5, 150).lower()
    validar(re.fullmatch(r"[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,}", email), "Correo inválido.")
    return email


def verificar_firebase(token):
    llave = os.getenv("FIREBASE_API_KEY")
    if not llave:
        try:
            ruta = DATOS.parent.parent / "app" / "google-services.json"
            llave = json.loads(ruta.read_text(encoding="utf-8"))["client"][0]["api_key"][0]["current_key"]
        except (OSError, ValueError, IndexError, KeyError, TypeError):
            raise Error(503, "Configura Firebase en el servidor o ingresa por correo.")
    solicitud = urllib.request.Request(
        "https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=" + llave,
        json.dumps({"idToken": token}).encode(), {"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(solicitud, timeout=7) as respuesta:
            u = json.load(respuesta)["users"][0]
    except urllib.error.HTTPError as ex:
        raise Error(401 if ex.code == 400 else 503, "No se pudo validar la cuenta con Firebase.")
    except (OSError, ValueError, KeyError, IndexError):
        raise Error(503, "Firebase no disponible. Reintenta más tarde.")
    validar(u.get("emailVerified") and not u.get("disabled") and u.get("localId") and
            any(x.get("providerId") == "google.com" for x in u.get("providerUserInfo", [])),
            "Se necesita una cuenta verificada de Google.", 401)
    return u["localId"], correo({"correo": u.get("email")}), (u.get("displayName") or "Usuario Google")[:60]


def perfil(fila):
    return dict(nombre=fila["nombre"], correo=fila["correo"], rol=fila["rol"], telefono=fila["telefono"],
                permisos=efectivos(fila), revision=fila["revision"])


class Cuentas:
    nombre = "cuentas"

    def __init__(self, carpeta=DATOS):
        carpeta.mkdir(exist_ok=True, parents=True)
        self.ruta = carpeta / "cuentas.sqlite"
        with conexion(self.ruta) as db:
            db.executescript("""
            CREATE TABLE IF NOT EXISTS usuarios(
                id INTEGER PRIMARY KEY, correo TEXT NOT NULL, nombre TEXT NOT NULL,
                rol TEXT NOT NULL, telefono TEXT NOT NULL DEFAULT '',
                sal TEXT, hash TEXT, respaldo TEXT, google TEXT UNIQUE);
            CREATE UNIQUE INDEX IF NOT EXISTS correo_local ON usuarios(correo) WHERE google IS NULL;
            CREATE TABLE IF NOT EXISTS sesiones(
                hash TEXT PRIMARY KEY, usuario INTEGER NOT NULL REFERENCES usuarios(id), vence INTEGER);
            """)
            columnas = {fila["name"] for fila in db.execute("PRAGMA table_info(usuarios)")}
            if "permisos" not in columnas:
                db.execute("ALTER TABLE usuarios ADD COLUMN permisos TEXT")
            if "revision" not in columnas:
                db.execute("ALTER TABLE usuarios ADD COLUMN revision INTEGER NOT NULL DEFAULT 0")
            for email, nombre, rol in DEMO:
                if not db.execute("SELECT id FROM usuarios WHERE correo=? AND google IS NULL", (email,)).fetchone():
                    sal = secrets.token_hex(16)
                    db.execute("INSERT INTO usuarios(correo,nombre,rol,sal,hash) VALUES(?,?,?,?,?)",
                               (email, nombre, rol, sal, clave_hash("123456", sal)))

    def sesion(self, db, u):
        token = secrets.token_urlsafe(32)
        db.execute("DELETE FROM sesiones WHERE vence<=?", (time.time(),))
        db.execute("INSERT INTO sesiones VALUES(?,?,?)", (hash_texto(token), u["id"], int(time.time()) + 28800))
        return 200, {"token": token, "usuario": perfil(u)}

    def procesar(self, metodo, ruta, datos, auth, query):
        with conexion(self.ruta) as db:
            if metodo == "POST" and ruta == "/google":
                uid, email, nombre = verificar_firebase(campo(datos, "token", 20, 16000))
                # Identidades Google y de contraseña nunca heredan roles por coincidencia de correo.
                db.execute("""INSERT INTO usuarios(correo,nombre,rol,google) VALUES(?,?,'VENDEDOR',?)
                              ON CONFLICT(google) DO UPDATE SET correo=excluded.correo""", (email, nombre, uid))
                return self.sesion(db, db.execute("SELECT * FROM usuarios WHERE google=?", (uid,)).fetchone())

            if metodo == "POST" and ruta in ("/registro", "/sesion", "/recuperar"):
                email, clave = correo(datos), campo(datos, "clave", 6, 128)
                if ruta == "/recuperar":
                    db.execute("BEGIN IMMEDIATE")
                u = db.execute("SELECT * FROM usuarios WHERE correo=? AND google IS NULL", (email,)).fetchone()
                if ruta == "/registro":
                    validar(not u, "El correo ya está registrado.", 409)
                    nombre = campo(datos, "nombre", 2, 60)
                    valores, codigo = credenciales(clave)
                    db.execute("""INSERT INTO usuarios(correo,nombre,rol,sal,hash,respaldo)
                                  VALUES(?,?,'VENDEDOR',?,?,?)""", (email, nombre, *valores))
                    return 201, {"codigo": codigo}
                if ruta == "/recuperar":
                    anterior = campo(datos, "codigo", 16, 16).lower()
                    validar(u and u["respaldo"] and hmac.compare_digest(u["respaldo"], hash_texto(u["sal"] + anterior)),
                            "El correo o el código no coinciden.", 403)
                    valores, codigo = credenciales(clave)
                    db.execute("UPDATE usuarios SET sal=?,hash=?,respaldo=? WHERE id=?", (*valores, u["id"]))
                    db.execute("DELETE FROM sesiones WHERE usuario=?", (u["id"],))
                    return 200, {"codigo": codigo}
                validar(u and hmac.compare_digest(u["hash"], clave_hash(clave, u["sal"])),
                        "Revisa las credenciales y el modo de acceso.", 401)
                return self.sesion(db, u)

            validar(auth.startswith("Bearer "), "Inicia sesión.", 401)
            # Autorizar y escribir dentro de la misma transacción evita usar un rol desactualizado.
            if metodo == "PUT":
                db.execute("BEGIN IMMEDIATE")
            huella = hash_texto(auth[7:])
            u = db.execute("""SELECT u.* FROM usuarios u JOIN sesiones s ON u.id=s.usuario
                              WHERE s.hash=? AND s.vence>?""", (huella, time.time())).fetchone()
            validar(u, "Sesión vencida. Vuelve a iniciar sesión.", 401)
            if ruta == "/usuarios" or ruta.startswith("/usuarios/"):
                validar(u["rol"] == "ADMIN", "Solo un administrador puede gestionar usuarios.", 403)
                if metodo == "GET" and ruta == "/usuarios":
                    filas = db.execute("SELECT * FROM usuarios ORDER BY nombre COLLATE NOCASE, id")
                    return 200, [ficha(f, u["id"]) for f in filas]
                patron = re.fullmatch(r"/usuarios/([1-9][0-9]{0,14})/permisos", ruta)
                validar(metodo == "PUT" and patron, "Ruta desconocida.", 404)
                numero = int(patron[1])
                destino = db.execute("SELECT * FROM usuarios WHERE id=?", (numero,)).fetchone()
                validar(destino, "La cuenta ya no existe.", 404)
                validar(not ficha(destino, u["id"])["protegido"], "Esta cuenta está protegida.", 403)
                validar(set(datos) == {"rol", "permisos", "revision"}, "Revisa los datos de permisos.")
                validar(type(datos["revision"]) is int and datos["revision"] == destino["revision"],
                        "Otro administrador cambió los permisos. Actualiza la lista.", 409)
                permisos = normalizar(datos["rol"], datos["permisos"])
                db.execute("UPDATE usuarios SET rol=?, permisos=?, revision=revision+1 WHERE id=?",
                           (datos["rol"], json.dumps(permisos), numero))
                return 200, ficha(db.execute("SELECT * FROM usuarios WHERE id=?", (numero,)).fetchone(), u["id"])

            if metodo == "GET" and ruta == "/perfil":
                return 200, perfil(u)
            if metodo == "PUT" and ruta == "/perfil":
                nombre, tel = campo(datos, "nombre", 2, 60), campo(datos, "telefono", 8, 32, True)
                validar(not tel or re.fullmatch(r"\+?[0-9]{8,15}", tel.replace(" ", "")), "Teléfono inválido.")
                db.execute("UPDATE usuarios SET nombre=?,telefono=? WHERE id=?", (nombre, tel, u["id"]))
                return 200, dict(perfil(u), nombre=nombre, telefono=tel)
            if metodo == "DELETE" and ruta == "/sesion":
                db.execute("DELETE FROM sesiones WHERE hash=?", (huella,))
                return 200, {"ok": True}
            raise Error(404, "Ruta desconocida.")


if __name__ == "__main__":
    servidor(Cuentas(), 8071).serve_forever()
