"""Prueba los servicios, Gradle y la aplicación. Opcionalmente prepara una entrega firmada local."""
import argparse
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import sys

RAIZ = Path(__file__).resolve().parent.parent
WIN = os.name == "nt"


def ejecutar(args, cwd=RAIZ, env=None):
    subprocess.run([str(a) for a in args], cwd=cwd, check=True, env=env)


def herramientas():
    java = shutil.which("java")
    if os.environ.get("JAVA_HOME"):
        jdk = Path(os.environ["JAVA_HOME"])
    elif WIN and (Path(os.getenv("ProgramFiles", "")) / "Android/Android Studio/jbr").is_dir():
        jdk = Path(os.environ["ProgramFiles"]) / "Android/Android Studio/jbr"
    elif java:
        jdk = Path(java).resolve().parent.parent
    else:
        raise SystemExit("Falta Java. Define JAVA_HOME o instala Android Studio.")
    os.environ["JAVA_HOME"] = str(jdk)
    os.environ["PATH"] = str(jdk / "bin") + os.pathsep + os.environ.get("PATH", "")
    return jdk / "bin" / ("keytool.exe" if WIN else "keytool")


def sdk_android():
    candidatos = [os.getenv("ANDROID_HOME"), os.getenv("ANDROID_SDK_ROOT")]
    config = RAIZ / "local.properties"
    if config.is_file():
        for linea in config.read_text(encoding="utf-8", errors="replace").splitlines():
            if linea.startswith("sdk.dir="):
                candidatos.append(linea.split("=", 1)[1].replace(chr(92) + ":", ":").replace(chr(92)*2, chr(92)))
    if WIN:
        candidatos.append(Path(os.getenv("LOCALAPPDATA", "")) / "Android/Sdk")
    else:
        candidatos.extend([Path.home() / "Android/Sdk", Path.home() / "Library/Android/sdk"])
    for candidato in candidatos:
        if candidato and (Path(candidato) / "platforms").exists():
            os.environ["ANDROID_HOME"] = str(candidato)
            return Path(candidato)
    raise SystemExit("Abre el proyecto en Android Studio e instala la plataforma Android 37.")


def preparar_firma(base, keytool):
    propiedades = base / "keystore.properties"
    almacen = base / "firma" / "insertcode-ev4.jks"
    if propiedades.is_file():
        print("Usando la configuracion de firma existente.", flush=True)
        return
    if almacen.exists():
        raise SystemExit("Ya hay una llave sin propiedades. Restaura keystore.properties antes de firmar.")
    almacen.parent.mkdir(mode=0o700, exist_ok=True)
    clave = secrets.token_hex(24)
    entorno = dict(os.environ, INSERTCODE_CLAVE=clave)
    ejecutar([keytool, "-genkeypair", "-keystore", almacen, "-storetype", "JKS",
              "-alias", "insertcode", "-keyalg", "RSA", "-keysize", "3072",
              "-validity", "10000", "-dname", "CN=InsertCode EV4, OU=Laboratorio, C=CL",
              "-storepass:env", "INSERTCODE_CLAVE", "-keypass:env", "INSERTCODE_CLAVE"],
             cwd=base, env=entorno)
    with propiedades.open("x", encoding="ascii") as archivo:
        archivo.write(f"storeFile=firma/insertcode-ev4.jks\nkeyAlias=insertcode\nstorePassword={clave}\nkeyPassword={clave}\n")
    if not WIN:
        propiedades.chmod(0o600)
        almacen.chmod(0o600)
    print("Nueva llave privada en firma/. Guarda ademas keystore.properties fuera de GitHub.", flush=True)


def ejecutar_gradle(*tareas):
    gradle = RAIZ / ("gradlew.bat" if WIN else "gradlew")
    if not WIN:
        gradle.chmod(gradle.stat().st_mode | 0o100)
    ejecutar([gradle, "--no-configuration-cache", *tareas])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--firmar", action="store_true")
    parser.add_argument("--usb", action="store_true")
    args = parser.parse_args()
    if args.usb:
        adb = sdk_android() / "platform-tools" / ("adb.exe" if WIN else "adb")
        for puerto in ("8071", "8072"):
            ejecutar([adb, "reverse", "tcp:" + puerto, "tcp:" + puerto])
        print("Tunel listo. Selecciona Servidor USB en la app.")
        return
    ejecutar([sys.executable, "-m", "unittest", "discover", "-s", "backend", "-v"])
    keytool = herramientas()
    sdk = sdk_android()
    ejecutar_gradle(":negocio:check", ":app:testDebugUnitTest", ":app:assembleDebug")
    if not args.firmar:
        print("Verificacion terminada. Revisa negocio/build/reports/jacoco/test/html/index.html")
        return
    firmadores = list((sdk / "build-tools").glob("*/apksigner.bat" if WIN else "*/apksigner"))
    if not firmadores:
        raise SystemExit("Falta apksigner. Instala Android SDK Build-Tools desde el SDK Manager.")
    preparar_firma(RAIZ, keytool)
    ejecutar_gradle(":app:assembleRelease", ":app:signingReport")
    apk = RAIZ / "app/build/outputs/apk/release/app-release.apk"
    if not apk.exists():
        raise SystemExit("No se genero el APK de release. Revisa la configuracion de firma.")
    ejecutar([sorted(firmadores)[-1], "verify", "--verbose", "--print-certs", apk])
    destino = RAIZ / "entrega/InsertCode-EV4.apk"
    destino.parent.mkdir(exist_ok=True)
    shutil.copy2(apk, destino)
    print("Firma verificada. Archivo en", destino)


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as ex:
        raise SystemExit(f"Proceso detenido. Revisa el primer error que aparece arriba. Codigo {ex.returncode}.")
