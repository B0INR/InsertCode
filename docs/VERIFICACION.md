# Estado de la verificación

Se comprobaron los componentes independientes de Android con datos temporales. La primera ejecución en Android Studio sigue siendo necesaria.

| Comprobación | Resultado observado |
|---|---|
| Servicios HTTP independientes | Ambos procesos respondieron en /salud en 8071 y 8072. El arranque conjunto se detuvo con Ctrl+C. |
| Pruebas HTTP y SQLite | 11 de 11 correctas. Se verificaron la migración de la base anterior, los permisos individuales en una sesión activa, su revocación y la protección del administrador. Se probaron roles, CRUD, concurrencia, persistencia, validaciones, recuperación de contraseña, cierre y caducidad. La identidad de Firebase se simuló en el caso de Google. |
| Lógica móvil en el módulo negocio | Los once grupos de casos se ejecutaron directamente con el JDK. Incluyen migración de cuenta local, restauración, perfil, separación de Google, límites de precio, ventas, permisos, conflictos y fallos de almacenamiento. |
| Cobertura auxiliar | 284 de 287 líneas ejecutables en negocio, 98,95 %, medidas por JDI con JDK 21. La prueba exige cargar todas las clases de producción del módulo. |
| Configuración de firma | Creación y lectura de un JKS temporal con keytool correctas. Se verificó que un segundo intento conserva la configuración. La llave temporal se descartó. |
| Gradle, JUnit y JaCoCo | No se completó la descarga de la distribución de Gradle en el entorno de preparación. Falta ejecutar 2-Verificar.bat en el equipo con SDK de Android. |
| App y APK | Pendientes compilación Kotlin, pruebas de interfaz en Android, Google real, cámara, GPS, respuesta real de Open-Meteo, APK release firmado e instalación. |

## Repetir las comprobaciones

Desde la carpeta del proyecto con Python 3 y un JDK completo disponible en PATH.

~~~powershell
py -3 -m unittest discover -s backend -v
py -3 scripts\medir.py
~~~

El segundo comando compila los mismos once grupos invocados por JUnit y cuenta las líneas de producción recorridas a través de la interfaz de depuración de Java. Solo mide el módulo negocio. La cifra puede variar con el compilador. No incluye vistas Compose ni adaptadores de Android o microservicios. El control de entrega de Gradle es independiente y genera su propio informe con JaCoCo.

~~~powershell
.\gradlew.bat --no-configuration-cache :negocio:check :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
~~~

El segundo comando requiere un dispositivo conectado o un emulador activo. Para la entrega conserva el informe JaCoCo real, la salida de las pruebas y la comprobación de firma del APK. Cambia este registro solo cuando hayas realizado las verificaciones adicionales.

## Comprobación adicional desde GitHub

La carpeta .github/workflows incluye una verificación manual. Cuando esté en la rama principal puedes abrir **Actions → Verificar InsertCode → Run workflow**. La tarea ejecuta las pruebas HTTP, el control de cobertura y la compilación debug sin acceso a la llave privada. Si termina correctamente conserva los informes y un APK debug. La entrega firmada de evaluación se prepara en tu PC con 3-Firmar-APK.bat. Esta tarea de GitHub no se ha ejecutado durante la preparación de la copia.
