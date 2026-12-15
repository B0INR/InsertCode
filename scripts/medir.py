"""Medición adicional reproducible con un JDK completo, sin Android ni descargas."""
from pathlib import Path
import subprocess
import tempfile

raiz = Path(__file__).resolve().parent.parent
fuentes = sorted((raiz / "negocio/src/main/java/negocio").glob("*.java"))
fuentes += [raiz / "negocio/src/test/java/negocio/Casos.java", raiz / "scripts/MedirLineas.java"]
with tempfile.TemporaryDirectory() as salida:
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-g", "-encoding", "UTF-8",
                    "-d", salida, *map(str, fuentes)], check=True)
    subprocess.run(["java", "-cp", salida, "MedirLineas", salida], check=True)
