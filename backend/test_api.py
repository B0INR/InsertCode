import json
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path
from unittest.mock import patch

from comun import servidor, conexion
from cuentas import Cuentas
from pedidos import Pedidos


class Servicios(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory()
        cls.carpeta = Path(cls.temp.name)
        cls.c = servidor(Cuentas(cls.carpeta), 0)
        cls.cuentas = f"http://127.0.0.1:{cls.c.server_port}"
        cls.p = servidor(Pedidos(cls.carpeta, cls.cuentas), 0)
        cls.pedidos = f"http://127.0.0.1:{cls.p.server_port}"
        for servidor_http in (cls.c, cls.p):
            threading.Thread(target=servidor_http.serve_forever, daemon=True).start()

    @classmethod
    def tearDownClass(cls):
        for s in (cls.c, cls.p):
            s.shutdown()
            s.server_close()
        cls.temp.cleanup()

    def http(self, metodo, ruta, datos=None, token=None, status=200):
        url = (self.pedidos if ruta.startswith("/pedidos") else self.cuentas) + ruta
        cab = {"Content-Type": "application/json"}
        if token:
            cab["Authorization"] = "Bearer " + token
        req = urllib.request.Request(url, None if datos is None else json.dumps(datos).encode(), cab, method=metodo)
        try:
            res = urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=10)
        except urllib.error.HTTPError as fallo:
            res = fallo
        with res:
            cuerpo = json.load(res)
            self.assertEqual(status, res.status, cuerpo)
            return cuerpo

    def entrar(self, rol):
        email = rol + ("@pro.test" if rol == "admin" else "@insertcode.cl")
        return self.http("POST", "/sesion", {"correo": email, "clave": "123456"})["token"]

    def crear(self, token, status=201, **cambios):
        dato = dict(cliente="Librería A", producto="POS", precio=1000, estado="PENDIENTE", direccion="Alameda 100")
        return self.http("POST", "/pedidos", dict(dato, **cambios), token, status)

    def test_salud_y_sesion(self):
        self.assertTrue(self.http("GET", "/salud")["ok"])
        self.http("GET", "/pedidos", status=401)
        self.http("GET", "/pedidos", token="inventado", status=401)
        t = self.entrar("admin")
        self.http("DELETE", "/sesion", token=t)
        self.http("GET", "/pedidos", token=t, status=401)

    def test_registro_recuperacion_y_perfil(self):
        d = {"nombre": "Sofía", "correo": "Sofia@example.org", "clave": "prueba1", "rol": "ADMIN"}
        codigo = self.http("POST", "/registro", d, status=201)["codigo"]
        self.http("POST", "/registro", d, status=409)
        tok = self.http("POST", "/sesion", d)["token"]
        u = self.http("PUT", "/perfil", {"nombre": "Sofi", "telefono": "+56 912345678", "rol": "ADMIN"}, tok)
        self.assertEqual(u["rol"], "VENDEDOR")
        self.assertEqual(u, self.http("GET", "/perfil", token=tok))
        self.http("PUT", "/perfil", {"nombre": "OK", "telefono": "invalido"}, tok, 400)
        reset = dict(d, clave="modificada", codigo=codigo)
        self.assertNotEqual(self.http("POST", "/recuperar", reset)["codigo"], codigo)
        self.http("POST", "/recuperar", reset, status=403)
        self.http("GET", "/perfil", token=tok, status=401)
        self.http("POST", "/sesion", d, status=401)
        self.assertEqual(self.http("POST", "/sesion", reset)["usuario"], u)

    def test_crud_concurrencia_y_persistencia(self):
        t = self.entrar("admin")
        p = self.crear(t)
        url = "/pedidos/" + str(p["id"])
        self.assertIn(p, self.http("GET", "/pedidos", token=t))
        self.assertEqual(p, self.http("GET", url, token=t))
        q = self.http("PUT", url, dict(p, precio=4000), t)
        self.assertEqual(q["version"], 2)
        self.http("PUT", url, p, t, 409)
        self.http("DELETE", url + "?version=1", token=t, status=409)
        reinicio = Pedidos(self.carpeta, self.cuentas)
        self.assertEqual(reinicio.procesar("GET", url, {}, "Bearer " + t, {})[1], q)
        self.http("DELETE", url + "?version=2", token=t)
        self.http("GET", url, token=t, status=404)

    def test_roles_y_etapas(self):
        v, r, o, s = [self.entrar(k) for k in ("vendedor", "repartidor", "operador", "supervisor")]
        self.crear(r, 403)
        self.crear(o)
        p = self.crear(v)
        ruta = "/pedidos/" + str(p["id"])
        p = self.http("PUT", ruta, dict(p, precio=900), v)
        for t in (r, o):
            self.http("PUT", ruta, dict(p, precio=700, rol="ADMIN"), t, 403)
            self.http("PUT", ruta, dict(p, estado="ENTREGADO"), t, 403)
        self.http("PUT", ruta, dict(p, estado="EN RUTA"), v, 403)
        p = self.http("PUT", ruta, dict(p, estado="EN RUTA"), o)
        self.http("PUT", ruta, dict(p, precio=600), v, 403)
        p = self.http("PUT", ruta, dict(p, estado="ENTREGADO"), r)
        self.http("PUT", ruta, dict(p, estado="EN RUTA"), r, 403)
        p = self.http("PUT", ruta, dict(p, estado="PENDIENTE", cliente="Corrección"), s)
        for t in (v, r, o, s):
            self.http("DELETE", ruta + "?version=" + str(p["version"]), token=t, status=403)

    def test_formularios(self):
        t = self.entrar("admin")
        for mal in ({"precio": True}, {"precio": 0}, {"cliente": " "}, {"producto": "x"},
                    {"estado": "EDITADO"}, {"estado": "EN RUTA"}, {"direccion": "A"}):
            self.crear(t, 400, **mal)
        self.http("POST", "/registro", {"correo": "xx", "clave": "123456"}, status=400)
        self.http("POST", "/sesion", {"correo": "admin@pro.test", "clave": "abcdef"}, status=401)

    def test_sesion_caducada(self):
        t = self.entrar("admin")
        with conexion(self.carpeta / "cuentas.sqlite") as db:
            db.execute("UPDATE sesiones SET vence=0")
        self.http("GET", "/pedidos", token=t, status=401)

    @patch("cuentas.verificar_firebase", return_value=("uid-123", "admin@pro.test", "Usuario Google"))
    def test_google_aislado_del_administrador(self, simulado):
        usuario = self.http("POST", "/google", {"token": "x" * 40})["usuario"]
        self.assertEqual(usuario["rol"], "VENDEDOR")
        simulado.assert_called_once()

    def test_asignar_y_revocar_en_sesion_activa(self):
        a = self.entrar("admin")
        registro = dict(nombre="Prueba permiso", correo="permisos@example.org", clave="soloDemo")
        self.http("POST", "/registro", registro, status=201)
        otra = self.http("POST", "/sesion", registro)["token"]
        def buscar():
            return next(u for u in self.http("GET", "/usuarios", token=a) if u["correo"] == registro["correo"])
        u = buscar()
        self.assertEqual(set(u), {"id", "correo", "nombre", "rol", "permisos", "revision", "google", "protegido"})
        ruta = f"/usuarios/{u['id']}/permisos"
        d = dict(rol="REPARTIDOR", permisos=["CREAR", "AVANZAR"], revision=u["revision"])
        self.http("GET", "/usuarios", token=otra, status=403)
        self.http("PUT", ruta, d, otra, 403)
        u = self.http("PUT", ruta, d, a)
        self.assertEqual(u["revision"], 1)
        self.http("PUT", ruta, d, a, 409)
        p = self.crear(otra)
        url = f"/pedidos/{p['id']}"
        self.http("PUT", url, dict(p, precio=500), otra, 403)
        p = self.http("PUT", url, dict(p, estado="EN RUTA"), otra)
        self.http("DELETE", url+"?version=2", token=otra, status=403)
        self.http("PUT", ruta, dict(d, revision=1, permisos=["EDITAR_OTROS", "ELIMINAR"]), a)
        self.crear(otra, 403)
        self.http("PUT", url, dict(p, estado="ENTREGADO"), otra, 403)
        self.http("PUT", url, dict(p, precio=500), otra)
        self.http("DELETE", url+"?version=3", token=otra)
        self.http("PUT", ruta, dict(d, revision=2, permisos=[]), a)
        self.crear(otra, 403)
        self.http("GET", "/pedidos", token=otra)
        self.assertEqual(self.http("GET", "/perfil", token=otra)["permisos"], [])
        self.assertEqual(Cuentas(self.carpeta).procesar("GET", "/perfil", {}, "Bearer "+otra, {})[1]["permisos"], [])

    def test_admin_protegido_validacion_y_delegacion(self):
        a = self.entrar("admin")
        registro = dict(nombre="Otra jefatura", correo="segunda@example.org", clave="claveDemo")
        self.http("POST", "/registro", registro, status=201)
        otra = self.http("POST", "/sesion", registro)["token"]
        usuarios = self.http("GET", "/usuarios", token=a)
        principal = next(u for u in usuarios if u["correo"] == "admin@pro.test" and not u["google"])
        ficha = next(u for u in usuarios if u["correo"] == registro["correo"])
        ruta = f"/usuarios/{ficha['id']}/permisos"
        base = dict(rol="ADMIN", permisos=principal["permisos"], revision=0)
        for invalido in [dict(rol="DESCONOCIDO"), dict(permisos=["ELIMINAR"]), dict(permisos=None),
                         dict(rol="VENDEDOR", permisos=["AVANZAR", "AVANZAR"]),
                         dict(rol="OPERADOR", permisos=["CORREGIR"]), dict(permisos=["SUPERADMIN"]),
                         dict(telefono="12345678")]:
            self.http("PUT", ruta, dict(base, **invalido), a, 400)
        self.http("PUT", ruta, base, a)
        self.http("GET", "/usuarios", token=otra)
        reducida = dict(rol="VENDEDOR", permisos=[], revision=1)
        self.http("PUT", ruta, reducida, otra, 403)
        self.http("PUT", f"/usuarios/{principal['id']}/permisos", dict(reducida,revision=0), otra, 403)
        self.http("PUT", ruta, reducida, a)
        self.http("GET", "/usuarios", token=otra, status=403)
        perfil = self.http("PUT", "/perfil", dict(nombre="Prueba", rol="ADMIN", permisos=["CREAR"]), otra)
        self.assertEqual((perfil["rol"], perfil["permisos"]), ("VENDEDOR", []))
        self.http("GET", "/usuarios", status=401)
        self.http("PUT", "/usuarios/999999/permisos", base, a, 404)

    @patch("cuentas.verificar_firebase", return_value=("uid-roles", "dual@example.org", "Misma cuenta"))
    def test_acceso_google_independiente(self, mock):
        admin = self.entrar("admin")
        datos = dict(nombre="Mismo correo", correo="dual@example.org", clave="usuarioDemo")
        self.http("POST", "/registro", datos, status=201)
        correo = self.http("POST", "/sesion", datos)["token"]
        google = self.http("POST", "/google", {"token": "y" * 40})["token"]
        fichas = [u for u in self.http("GET", "/usuarios", token=admin) if u["correo"] == datos["correo"]]
        self.assertEqual(len(fichas), 2)
        objetivo = next(f for f in fichas if f["google"])
        self.http("PUT", f"/usuarios/{objetivo['id']}/permisos",
                  dict(rol="REPARTIDOR", permisos=["AVANZAR"], revision=0), admin)
        self.crear(google, 403)
        self.crear(correo)
        self.assertEqual(self.http("GET", "/perfil", token=google)["rol"], "REPARTIDOR")

    def test_migracion_desde_version_2_0(self):
        with tempfile.TemporaryDirectory() as base:
            carpeta = Path(base)
            with conexion(carpeta/"cuentas.sqlite") as db:
                db.execute("""CREATE TABLE usuarios(id INTEGER PRIMARY KEY, correo TEXT NOT NULL, nombre TEXT NOT NULL,
                    rol TEXT NOT NULL, telefono TEXT NOT NULL DEFAULT '', sal TEXT, hash TEXT,
                    respaldo TEXT, google TEXT UNIQUE)""")
                db.execute("""INSERT INTO usuarios(id, correo, nombre, rol, telefono)
                    VALUES(51,'conservar@example.org','Antes','VENDEDOR','912345678')""")
            servicio = Cuentas(carpeta)
            with conexion(servicio.ruta) as db:
                fila = db.execute("SELECT * FROM usuarios WHERE id=51").fetchone()
                self.assertEqual((fila["nombre"], fila["telefono"], fila["revision"]), ("Antes", "912345678", 0))
                self.assertIsNone(fila["permisos"])
                from permisos import efectivos
                self.assertEqual(efectivos(fila), ["CREAR", "EDITAR_PENDIENTES"])
