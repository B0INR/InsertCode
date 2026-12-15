"""Infraestructura HTTP de los dos servicios de laboratorio (solo loopback)."""
import json
import re
import sqlite3
from contextlib import contextmanager, closing
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit, parse_qs


class Error(Exception):
    def __init__(self, estado, detalle):
        self.estado, self.detalle = estado, detalle
        super().__init__(detalle)


def validar(condicion, detalle, estado=400):
    if not condicion:
        raise Error(estado, detalle)


def campo(datos, nombre, minimo=1, maximo=128, opcional=False):
    valor = datos.get(nombre, "" if opcional else None)
    validar(isinstance(valor, str), f"Revisa el campo {nombre}.")
    if nombre != "clave":
        valor = valor.strip()
    if opcional and not valor:
        return ""
    validar(minimo <= len(valor) <= maximo and valor.strip() and not re.search(r"[\x00-\x1f\x7f]", valor),
            f"Revisa el campo {nombre}.")
    return valor


@contextmanager
def conexion(ruta):
    with closing(sqlite3.connect(ruta, timeout=5)) as db:
        db.row_factory = sqlite3.Row
        with db:
            yield db


def servidor(servicio, puerto):
    class Manejador(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass  # No registrar rutas con parámetros ni credenciales.

        def responder(self, codigo, datos):
            salida = json.dumps(datos, ensure_ascii=False).encode()
            self.send_response(codigo)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(salida)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(salida)

        def ejecutar(self):
            try:
                uri = urlsplit(self.path)
                tam = self.headers.get("Content-Length", "0")
                validar(tam.isdigit() and len(tam) < 8 and int(tam) <= 32768, "Solicitud demasiado grande.", 413)
                datos = json.loads(self.rfile.read(int(tam))) if int(tam) else {}
                validar(isinstance(datos, dict), "Se esperaba un objeto JSON.")
                if uri.path == "/salud" and self.command == "GET":
                    with conexion(servicio.ruta) as db:
                        db.execute("SELECT 1").fetchone()
                    estado, salida = 200, {"servicio": servicio.nombre, "ok": True}
                else:
                    estado, salida = servicio.procesar(self.command, uri.path, datos,
                        self.headers.get("Authorization", ""), parse_qs(uri.query))
            except Error as ex:
                estado, salida = ex.estado, {"error": ex.detalle}
            except (ValueError, UnicodeError, RecursionError):
                estado, salida = 400, {"error": "El formato de la solicitud no es válido."}
            except sqlite3.IntegrityError:
                estado, salida = 409, {"error": "Registro duplicado o inconsistente."}
            except sqlite3.Error:
                estado, salida = 503, {"error": "Base de datos no disponible."}
            self.responder(estado, salida)

        do_GET = do_POST = do_PUT = do_DELETE = ejecutar

    return ThreadingHTTPServer(("127.0.0.1", puerto), Manejador)


DATOS = Path(__file__).resolve().parent / "datos"
