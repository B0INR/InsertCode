# InsertCode · Ventas y distribución

Proyecto de Eloy Segura para DSY1105, Desarrollo de Aplicaciones Móviles, Duoc UC. Evaluación final transversal, diciembre de 2026.

Una empresa de tecnología necesita coordinar a ventas y reparto. El vendedor cotiza un producto, ingresa el cliente y el destino, y crea un pedido pendiente. El repartidor ve la misma orden en GPS, abre su dirección y registra la entrega. El panel solo suma el importe de pedidos entregados.

## Primera ejecución en Windows

1. Extrae el ZIP completo en una carpeta corta, por ejemplo C:\Android\InsertCode-EV4. Conserva el proyecto anterior hasta comprobar la nueva versión.
2. En Android Studio abre **la carpeta que contiene settings.gradle.kts**, no la subcarpeta app. Usa un Android Studio compatible con el proyecto original, SDK Platform 37 y Build-Tools. Deja que termine la sincronización. La primera descarga requiere Internet. El wrapper y el JDK de Gradle conservan las versiones del proyecto original.
3. Instala Python 3.10 o superior para Windows con el lanzador py o python disponible. Los servicios utilizan solo la biblioteca estándar.
4. Haz doble clic en **1-Iniciar-servidor.bat**. Mantén esa ventana abierta. Comprueba [cuentas](http://127.0.0.1:8071/salud) y [pedidos](http://127.0.0.1:8072/salud) en el navegador del PC. Ambas respuestas deben incluir "ok" en true. La preparación de las cuentas puede tardar unos segundos. Ctrl+C detiene ambos procesos.
5. En Android Studio ejecuta **app** en un emulador. En el acceso marca **Servidor · emulador**, concede el permiso de red local si Android lo solicita e ingresa con admin@pro.test y la clave de demostración 123456.
6. Prueba **Catálogo → Cotizar en un pedido**. Completa cliente y dirección. Guarda el pedido y comprueba que aparece en Inicio, Pedidos y GPS. Usa el recorrido de [defensa](docs/DEFENSA.md) para comprobar el resto.

**Si el servidor está apagado**, selecciona Local antes de iniciar sesión. Puedes trabajar en el dispositivo y entrar con las mismas cuentas de ejemplo. Para demostrar los dos microservicios en la evaluación utiliza el modo servidor.

### Teléfono real por USB

Activa depuración USB solo con un equipo de confianza, conecta el teléfono, autoriza la conexión y deja un solo dispositivo conectado. Inicia los servicios. Ejecuta **Conectar-USB.bat** y elige **Servidor · teléfono por USB**. Repite al reconectar. Este modo también sirve en un emulador conectado por ADB. No requiere abrir puertos en el router.

Comandos equivalentes desde la raíz en PowerShell, con Android SDK Platform-Tools en PATH.

~~~powershell
py -3 backend\iniciar.py
~~~

En otra terminal para USB.

~~~powershell
adb reverse tcp:8071 tcp:8071
adb reverse tcp:8072 tcp:8072
~~~

## Administrar permisos en la versión 2.1

1. Inicia sesión con admin@pro.test en el mismo modo donde está la otra cuenta. La cuenta local y la del servidor son independientes.
2. Abre **☰ → Usuarios y permisos** o entra por **Perfil → Usuarios y permisos**. Busca por correo, nombre o rol. Si el mismo correo se registró con contraseña y Google, verifica el proveedor antes de editar.
3. Toca la cuenta. Puedes mantener su rol y cambiar únicamente las acciones que necesita, o elegir otra plantilla. Por ejemplo, activa **Crear y cotizar pedidos** para un repartidor sin permitirle editar precios ni eliminar pedidos.
4. Revisa el resumen en **Guardar permisos → Confirmar**. Usa **Restablecer permisos del rol** para recuperar los valores iniciales de la plantilla seleccionada. Al apagar todos los interruptores solo se podrán consultar los pedidos.
5. El servidor comprueba los permisos en cada operación. Una sesión abierta actualiza su perfil al pulsar **Actualizar** o al realizar el siguiente sondeo de cinco segundos. Si cambian sus permisos, vuelve a Inicio. En modo Local cierra sesión y entra con la cuenta modificada para comprobar el resultado.

Solo ADMIN administra usuarios. Conceder el rol Administrador habilita todas las operaciones y permite delegar permisos a terceros. El permiso de eliminar por sí solo no concede acceso al panel. La cuenta principal y la del administrador que está realizando el cambio están protegidas. Si dos administradores editan la misma ficha, el segundo debe revisar la versión actualizada antes de guardar.

### Actualizar desde la versión anterior

Detén el servidor anterior. Si deseas conservar sus cuentas y pedidos, respalda la carpeta backend/datos y copia su contenido en la misma ubicación del nuevo proyecto antes del primer arranque. Las columnas nuevas se agregan al iniciar. Conserva tu configuración de firma previa en privado si ya generaste una llave. Para conservar los datos locales instala la nueva app sobre la anterior usando el mismo paquete y firma. Los usuarios de Google del modo Local que nunca guardaron el perfil en la versión anterior aparecerán al iniciar sesión de nuevo.

## Usuarios de laboratorio

Todos los ejemplos usan 123456 exclusivamente para esta demostración. Todos pueden consultar, buscar, ver direcciones, acceder a la cámara y modificar su nombre y teléfono. La tabla muestra los permisos iniciales. El administrador puede ajustarlos por cuenta. Estas claves son públicas y sirven únicamente para un laboratorio con datos ficticios.

| Cuenta | Crear y cotizar | Editar datos | Cambiar estado | Eliminar |
|---|---|---|---|---|
| admin@pro.test | Sí | Cualquiera | Cualquiera | Sí |
| supervisor@insertcode.cl | Sí | Cualquiera | Cualquiera | No |
| vendedor@insertcode.cl | Sí | Pendientes | No | No |
| operador@insertcode.cl | Sí | No | Avanzar una etapa | No |
| repartidor@insertcode.cl | No | No | Avanzar una etapa | No |

- Registro por correo o Google asigna VENDEDOR. La sesión conserva únicamente el perfil y, en el servidor, un token temporal de ocho horas. El cierre de sesión solicita su revocación.
- Al registrarte por correo guarda el código privado de 16 caracteres. Para recuperar el acceso usa el mismo modo, **Olvidé mi contraseña**, correo, código y nueva clave. Cada uso emite otro código e invalida el anterior. No hay envío de correo. Las cuentas de ejemplo mantienen su clave fija. Las de Google se recuperan mediante Google.
- Al entrar correctamente con una cuenta local de la versión anterior, se actualiza la protección de la clave y se entrega un código. Solo se conservan datos previos si se actualiza la misma instalación con la misma firma.
- En modo Local los datos del negocio son compartidos por los perfiles del dispositivo. En modo Servidor son compartidos por las sesiones del PC. Las dos bases de ejemplos empiezan con pedidos similares y evolucionan separadamente. Cambiar de modo no copia pedidos ni cuentas.
- El tablero muestra montos CLP, estados y últimos pedidos. **Ver todos** abre la lista. **Nuevo pedido** abre el formulario. Las acciones se validan según el rol en la interfaz, en el repositorio y en el servidor.
- Las fotos permanecen en el almacenamiento privado del teléfono. La última reemplaza la anterior para esa cuenta y modo. El GPS consulta la ubicación bajo demanda. La ruta se abre en Google Maps mediante la dirección escrita en el pedido. Open-Meteo recibe una coordenada fija de Santiago.

## Componentes y datos

| Ubicación | Responsabilidad |
|---|---|
| app/src/main/java/com/example/appnombre_grupox | Interfaz Compose, pantallas, cámara, ubicación, Credential Manager, Retrofit, repositorio de sesión y ComercialViewModel |
| negocio/src/main/java/negocio | Módulo JVM en Java 11. Reglas, autorizaciones polimórficas, cuentas locales, repositorio de pedidos, estados y ventas |
| backend/cuentas.py | Perfiles, comprobación de claves, recuperación, identidad Google y sesiones en backend/datos/cuentas.sqlite |
| backend/pedidos.py | CRUD, permisos y control de versiones en backend/datos/pedidos.sqlite |
| backend/comun.py | Utilidades HTTP, operaciones parametrizadas de SQLite y errores |
| scripts | Comprobación, medición, firma y conexión USB |

El ViewModel publica un StateFlow que observan las pantallas. Las operaciones de disco y red se ejecutan fuera del hilo de interfaz. El repositorio usa el contrato Fuente para intercambiar PedidosLocales y PedidosRemotos. Una edición se muestra como guardada después de la respuesta del origen. Los demás clientes consultan cambios cada cinco segundos mientras la actividad está visible. **Actualizar** fuerza la lectura. Si una versión ya cambió, la ficha impide sobrescribirla. Si la red falla, consulta la lista antes de repetir un alta.

SharedPreferences conserva en el dispositivo los pedidos locales, el último identificador y las cuentas locales con sal y derivación de clave. SQLite permite que dos clientes consulten el mismo inventario de pedidos incluso después de reiniciar los servicios. El servidor de pedidos consulta la sesión al de cuentas. Las bases se crean en el primer arranque. Utiliza información ficticia. Los servicios HTTP están limitados al PC y el uso previsto es un laboratorio, sin exposición a Internet.

## Endpoints

El emulador accede al PC mediante 10.0.2.2 y el túnel USB mediante 127.0.0.1. Cada proceso escucha exclusivamente en 127.0.0.1 del PC. Las rutas protegidas reciben Authorization con el esquema Bearer.

| Puerto | Método y ruta | Función |
|---|---|---|
| 8071 y 8072 | GET /salud | Estado del proceso y conexión SQLite |
| 8071 | POST /registro | nombre, correo y clave. Genera código de recuperación |
| 8071 | POST /recuperar | correo, código y nueva clave. Reemplaza el código y revoca sesiones |
| 8071 | POST /sesion | correo y clave. Devuelve usuario y token |
| 8071 | POST /google | Intercambia el token de Firebase verificado por una sesión de la app |
| 8071 | GET /perfil · PUT /perfil | Consultar identidad y editar nombre y teléfono |
| 8071 | GET /usuarios | Lista administrativa sin contraseñas, códigos de recuperación ni tokens |
| 8071 | PUT /usuarios/{id}/permisos | Actualizar rol, lista de permisos y revisión de la cuenta como administrador |
| 8071 | DELETE /sesion | Cerrar la sesión actual |
| 8072 | GET /pedidos · GET /pedidos/{id} | Listar o consultar el detalle |
| 8072 | POST /pedidos | Crear pedido pendiente con cliente, producto, precio CLP y dirección opcional |
| 8072 | PUT /pedidos/{id} | Editar datos o estado enviando la versión leída |
| 8072 | DELETE /pedidos/{id}?version=N | Eliminar como administrador con control de versión |

Las respuestas 400 indican datos inválidos, 401 sesión o credenciales incorrectas, 403 permisos insuficientes, 404 pedido ausente, 409 conflicto y 503 servicio no disponible.

### Servicios externos

- [Open-Meteo](https://open-meteo.com/en/docs) mediante Retrofit. GET https://api.open-meteo.com/v1/forecast con latitude=-33.45, longitude=-70.66, current=temperature_2m,precipitation,wind_speed_10m y timezone=America/Santiago. GPS muestra temperatura, precipitación, viento y hora. La consulta del clima es independiente del CRUD. Datos de Open-Meteo bajo [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- [Firebase Authentication](https://firebase.google.com/docs/auth/android/google-signin) y Credential Manager para la identidad Google. En modo servidor, POST https://identitytoolkit.googleapis.com/v1/accounts:lookup comprueba el token con la configuración del proyecto.
- [Google Maps](https://developers.google.com/maps/documentation/urls/get-started) abre las rutas fuera de la app con /maps/dir/ y /maps/search/. No requiere configurar Maps SDK.

## Inicio con Google en otro computador

Abre la copia privada AndroidStudio para probar Google. Incluye app/google-services.json. Gradle toma el identificador web del cliente OAuth tipo 3 asociado al paquete de InsertCode. Ejecuta una sincronización y vuelve a instalar desde Android Studio. Cambiar entre Local y Servidor no modifica la configuración que se compiló en el APK. Un clon público sin app/google-services.json permite compilar y entrar por correo. Los botones de Google se mantienen visibles y explican cuando falta la configuración.

1. Usa un emulador con Play Store y una cuenta de prueba agregada dentro de Android. El correo escrito en el formulario sirve para el acceso con clave.
2. Abre [Firebase](https://console.firebase.google.com/) y revisa el proveedor Google de Authentication y la aplicación Android com.example.appnombre_grupox.
3. Ejecuta el comando siguiente en la terminal de Android Studio. Compara el SHA-1 de la variante que ejecutarás con las huellas de la aplicación. Agrega únicamente firmas de equipos o llaves de confianza. Conserva la firma anterior.

~~~powershell
.\gradlew.bat :app:signingReport
~~~

4. Descarga la configuración actualizada si cambiaste las huellas. Coloca google-services.json en app, al lado de build.gradle.kts del módulo, sin sufijo (1). Sincroniza y recompila. En servidor se usa la misma configuración o la variable FIREBASE_API_KEY del proyecto para la consulta de identidad. La versión release tiene otra firma que se debe habilitar para Google.
5. En un PC compartido evita introducir tu cuenta personal o copiar llaves privadas. Usa las cuentas de laboratorio para mostrar las operaciones de pedidos.

## Pruebas y APK

**2-Verificar.bat** ejecuta las pruebas de los servicios, las del módulo de negocio con la regla JaCoCo de al menos 80 % de líneas, las pruebas del contrato Retrofit y la compilación debug. Para probar la interfaz, inicia un emulador y ejecuta la última línea de este bloque.

~~~powershell
py -3 -m unittest discover -s backend -v
.\gradlew.bat --no-configuration-cache :negocio:check :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
~~~

Consulta negocio/build/reports/jacoco/test/html/index.html y [verificación](docs/VERIFICACION.md). El umbral de cobertura corresponde al módulo de negocio. Los adaptadores de Android y la interfaz se prueban por separado.

En tu **PC personal**, ejecuta **3-Firmar-APK.bat**. Tras verificar el proyecto, prepara la firma, compila release, muestra las huellas y valida el APK con apksigner antes de copiarlo a **entrega/InsertCode-EV4.apk**. La carpeta entrega comienza sin APK. Una firma distinta de la instalada impide actualizarla. Usa otro emulador para probar el APK sin perder los datos de la instalación anterior.

- Si dispones de un JKS previo para actualizar una instalación, configura antes keystore.properties con storeFile, storePassword, keyAlias y keyPassword. Escribe una propiedad por línea, con el formato nombre=valor y barras / en la ruta.
- En la primera ejecución sin esa configuración, el script genera **firma/insertcode-ev4.jks** y **keystore.properties** con una contraseña aleatoria. Respalda ambos en privado. La configuración de compilación se encuentra en app/build.gradle.kts.
- Publica únicamente las fuentes, documentación y APK verificado. La llave, las contraseñas, los datos SQLite y la configuración de Google están excluidos mediante .gitignore. Nunca subas el ZIP privado completo a un repositorio público. Si te piden entregar la llave, acuerda un medio privado con el docente.

## Entrega académica

Conserva la historia real del repositorio existente, completa los datos de los integrantes que correspondan y enlaza el tablero real de Trello. Revisa [la lista de entrega y el recorrido de defensa](docs/DEFENSA.md). Verifica que el repositorio se pueda clonar y ejecutar antes del cierre. El formulario individual de AVA es obligatorio además de la subida del proyecto.
