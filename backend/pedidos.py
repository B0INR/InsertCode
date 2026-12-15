"""Servicio de pedidos. Comprueba la sesión con el servicio de cuentas, nunca acepta un rol del móvil."""
import json
import re
import urllib.request
import urllib.error
from permisos import autorizar_edicion, normalizar
from comun import DATOS, Error, campo, conexion, servidor, validar

ESTADOS = ("PENDIENTE", "EN RUTA", "ENTREGADO")
INICIALES = [
    ("Empresa Tech Chile Ltd", "Licencia Dashboard Web Sales", 450000, "PENDIENTE", "Plaza de Armas, Santiago"),
    ("Comercial Central", "Terminal POS Móvil Android", 180000, "EN RUTA", "Metro Tobalaba, Santiago"),
    ("Cliente InsertCode", "Módulo IoT Rastreador GPS", 120000, "ENTREGADO", "Metro Los Dominicos, Santiago"),
]


def permisos_de(auth, base):
    validar(auth.startswith("Bearer "), "Falta la sesión.", 401)
    req = urllib.request.Request(base + "/perfil", headers={"Authorization": auth})
    try:
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=4) as r:
            actual = json.load(r)
            return normalizar(actual["rol"], actual["permisos"])
    except urllib.error.HTTPError as ex:
        raise Error(ex.code, "Vuelve a iniciar sesión." if ex.code == 401 else "Cuentas no disponible.")
    except (OSError, ValueError, KeyError):
        raise Error(503, "Cuentas no disponible.")


def detalles(d):
    precio = d.get("precio")
    validar(type(precio) is int and 1 <= precio <= 999999999, "Precio inválido.")
    estado = d.get("estado")
    validar(estado in ESTADOS, "Estado inválido.")
    return (campo(d, "cliente", 2, 80), campo(d, "producto", 2, 120), precio, estado,
            campo(d, "direccion", 4, 180, True))


class Pedidos:
    nombre = "pedidos"

    def __init__(self, carpeta=DATOS, cuentas="http://127.0.0.1:8071"):
        carpeta.mkdir(exist_ok=True, parents=True)
        self.ruta = carpeta / "pedidos.sqlite"
        self.cuentas = cuentas
        with conexion(self.ruta) as db:
            db.execute("""CREATE TABLE IF NOT EXISTS pedidos(
                id INTEGER PRIMARY KEY AUTOINCREMENT, cliente TEXT NOT NULL, producto TEXT NOT NULL,
                precio INTEGER NOT NULL, estado TEXT NOT NULL, direccion TEXT NOT NULL,
                version INTEGER NOT NULL DEFAULT 1)""")
            if not db.execute("PRAGMA user_version").fetchone()[0]:
                db.executemany("INSERT INTO pedidos(cliente,producto,precio,estado,direccion) VALUES(?,?,?,?,?)", INICIALES)
                db.execute("PRAGMA user_version=1")

    def procesar(self, metodo, ruta, datos, auth, query):
        permisos = permisos_de(auth, self.cuentas)
        with conexion(self.ruta) as db:
            if ruta == "/pedidos" and metodo == "GET":
                return 200, [dict(f) for f in db.execute("SELECT * FROM pedidos ORDER BY id DESC")]
            if ruta == "/pedidos" and metodo == "POST":
                validar("CREAR" in permisos, "Sin permiso para crear.", 403)
                valores = detalles(datos)
                validar(valores[3] == ESTADOS[0], "Todo pedido comienza pendiente.")
                numero = db.execute("""INSERT INTO pedidos(cliente,producto,precio,estado,direccion)
                                       VALUES(?,?,?,?,?)""", valores).lastrowid
                return 201, dict(db.execute("SELECT * FROM pedidos WHERE id=?", (numero,)).fetchone())

            patron = re.fullmatch(r"/pedidos/([1-9][0-9]{0,9})", ruta)
            validar(patron, "Ruta desconocida.", 404)
            numero = int(patron[1])
            if metodo != "GET":
                db.execute("BEGIN IMMEDIATE")
            p = db.execute("SELECT * FROM pedidos WHERE id=?", (numero,)).fetchone()
            validar(p, "Pedido eliminado o inexistente.", 404)
            if metodo == "GET":
                return 200, dict(p)
            if metodo == "DELETE":
                validar("ELIMINAR" in permisos, "Sin permiso para eliminar.", 403)
                validar(query.get("version") == [str(p["version"])], "Pedido modificado. Actualiza la lista.", 409)
                db.execute("DELETE FROM pedidos WHERE id=?", (numero,))
                return 200, {"ok": True}
            validar(metodo == "PUT", "Método no permitido.", 405)
            validar(type(datos.get("version")) is int and datos["version"] == p["version"],
                    "Otro usuario modificó el pedido. Actualiza la lista.", 409)
            valores = detalles(datos)
            autorizar_edicion(permisos, p, valores, ESTADOS)
            db.execute("""UPDATE pedidos SET cliente=?,producto=?,precio=?,estado=?,direccion=?,version=version+1
                          WHERE id=?""", (*valores, numero))
            return 200, dict(db.execute("SELECT * FROM pedidos WHERE id=?", (numero,)).fetchone())


if __name__ == "__main__":
    servidor(Pedidos(), 8072).serve_forever()
