"""Abre las dos API en procesos distintos y las detiene juntas con Ctrl+C."""
import subprocess
import sys
import time
from pathlib import Path

if __name__ == "__main__":
    procesos = []
    try:
        for nombre in ("cuentas", "pedidos"):
            procesos.append(subprocess.Popen([sys.executable, str(Path(__file__).with_name(nombre + ".py"))]))
        print("Iniciando InsertCode. Comprueba http://127.0.0.1:8071/salud y http://127.0.0.1:8072/salud")
        print("Deja abierta esta ventana mientras usas el servidor. Ctrl+C para salir.", flush=True)
        while all(p.poll() is None for p in procesos):
            time.sleep(0.4)
        raise SystemExit("Un servicio se detuvo. Revisa los puertos 8071 y 8072.")
    except KeyboardInterrupt:
        pass
    finally:
        for p in procesos:
            if p.poll() is None:
                p.terminate()
            p.wait()
