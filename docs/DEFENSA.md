# Cómo demostrar una venta completa

## Recorrido con dos sesiones

1. Arranca los servicios y entra como vendedor en modo servidor. Usa el catálogo para cotizar el terminal POS. Escribe un monto cero y pulsa Guardar. Muestra el aviso, corrígelo a 180000, completa un cliente ficticio y una dirección pública de Santiago.
2. Muestra el nuevo pedido pendiente en Inicio y Pedidos. Las ventas entregadas aún tienen el mismo total. «Ver todos» abre la lista y el buscador permite filtrar por cliente.
3. En otro emulador entra como repartidor con el mismo servidor. Si solo tienes uno, cierra sesión y cambia de cuenta. En GPS abre la ruta y cambia el pedido primero a EN RUTA y después a ENTREGADO. El rol impide modificar el precio o eliminar la orden.
4. Comprueba que el total entregado aumenta en $180.000. Los cambios en el mismo dispositivo se muestran al guardar. El otro dispositivo los obtiene al actualizar o en el siguiente sondeo.
5. Entra como supervisor y corrige el nombre del cliente. Comprueba que el pedido no tiene opción de eliminar. Entra como administrador y elimina solo el pedido ficticio que acabas de crear.
6. Cierra y reinicia los servicios. Comprueba que los datos persisten. Prueba el modo Local y explica por qué los cambios de laboratorio del servidor no se copian a esa lista.
7. Crea una cuenta ficticia por correo. Guarda el código en privado, recupera la clave y prueba el nuevo acceso. Modifica nombre y teléfono. Vuelve a iniciar sesión y verifica el perfil. Prueba también el botón de Google desde registro y acceso si configuraste Firebase.
8. Prueba cámara y GPS primero denegando permisos y luego concediéndolos. En el emulador, usa Extended controls → Location para fijar un punto. Haz una foto de prueba y elimina la evidencia cuando termines. Actualiza el clima de Santiago.
9. Repite el acceso y la creación con pantalla pequeña, en horizontal y con teclado abierto. Comprueba que se puede llegar a Guardar desplazando el formulario.

## Demostración de permisos

Desde el administrador busca al repartidor, habilita la creación de pedidos y confirma. En la otra sesión pulsa Actualizar y comprueba que aparece el botón Nuevo pedido. Vuelve con el administrador, restablece los permisos del rol y confirma. Comprueba que vuelve a desaparecer la acción de crear. Usa datos de prueba y evita conceder el rol de administrador para esta demostración.

## Qué explicar con el código abierto

| Indicador de la pauta | Lugar para mostrar | Demostración |
|---|---|---|
| POO, 10 % | Permisos.java y RepositorioPedidos.java | Administrador hereda de Supervisor y redefine administrar. Dos implementaciones de Fuente permiten elegir dónde guardar. |
| Modularidad y persistencia, 10 % | ComercialViewModel.kt, Preferencias.kt y negocio | Explica cómo se publica el estado y qué datos sobreviven al reinicio. |
| Colaboración, 10 % | Historial real de GitHub, issues y Trello | Muestra tareas, responsables y cambios que puedas explicar. |
| Recursos nativos, 15 % | CameraScreen.kt y GpsScreen.kt | Solicita permisos bajo demanda, captura y consulta ubicación. |
| Interfaz, 15 % | LoginScreen.kt, Campos.kt, PedidosScreen.kt, ProfileScreen.kt | Muestra errores, navegación, recuperación, edición y animaciones. |
| Microservicios, 20 % | backend/cuentas.py y backend/pedidos.py | Muestra las bases SQLite, un alta, una edición y una eliminación. |
| API externa, 5 % | Servicios.kt y GPS | Actualiza Open-Meteo y muestra que un fallo del clima no borra pedidos. |
| Pruebas, 10 % | PruebasNegocioTest.java, Casos.java e informe de JaCoCo | Ejecuta :negocio:check y explica una validación y una edición concurrente. |
| APK firmado, 5 % | app/build.gradle.kts, scripts/comprobar.py y entrega | Instala la versión release verificada. No muestres contraseñas. |

## Antes de cerrar la entrega

La pauta menciona cuatro días y también exige tener todo listo a más tardar el 17. Planifica terminar el **17 de diciembre** como máximo y verifica la hora de cierre que aparezca en AVA.

- [ ] Sustituye las fuentes de una copia de trabajo, conservando la carpeta .git del repositorio original. Evita mezclar archivos de dos versiones. Revisa el diff y registra únicamente tu propio progreso real.
- [ ] Completa integrantes y número de equipo en los lugares correspondientes. Añade el enlace al tablero y al repositorio real. Documenta las colaboraciones anteriores de forma fiel.
- [ ] Crea tarjetas de Trello para las pruebas pendientes con responsable y evidencia. Puedes separar permisos, CRUD entre dos sesiones, prueba en teléfono y verificación de la firma.
- [ ] Revisa el contenido que vas a publicar. No incluyas credenciales, bases, fotos ni el ZIP privado. Si algún dato ya estaba rastreado, .gitignore por sí solo no lo retira.
- [ ] Sube el APK verificado y la documentación antes de la fecha límite. Prueba desde un clon limpio. Conserva capturas sin correos personales, códigos de recuperación ni secretos.
- [ ] Sube el proyecto a AVA según indique el curso y completa el formulario individual con nombre completo, número de equipo y nombre del proyecto. La pauta advierte que omitir el formulario impide defender.
- [ ] No cambies el repositorio después del cierre. Practica una modificación en una copia aparte y explica el trabajo que realizaste y la ayuda que recibiste.
