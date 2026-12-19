# Pizzería Il Nono

App Android para tomar y hacer seguimiento de los pedidos de una pizzería. El cliente elige sus pizzas, la pizzería confirma el pedido, lo pasa por los estados *En preparación → Listo → En camino* y el repartidor asignado lo lleva. La app está protegida con una cuenta de acceso (inicio de sesión y restablecimiento de contraseña). Es la entrega de la actividad "Implementar conceptos clave de Android y un diseño de UI con Jetpack Compose y Material Theme 3", con las funcionalidades de autenticación, gestión de entidades, registro de actividades, notificaciones y acceso a datos añadidas después.

## Tecnología

| | |
|---|---|
| Lenguaje | Kotlin 2.2 |
| UI | Jetpack Compose + Material Design 3 (tema claro propio) |
| Arquitectura | `ViewModel` (`PizzeriaViewModel`, `AuthViewModel`) + estado de Compose; dominio sin dependencias de Android (`Pedido`, `Inventario`, `Promociones`, `ServicioAuth`, `ReglasAlertas`…) |
| SDK | `minSdk 26`, `targetSdk`/`compileSdk 37` |
| Build | Gradle (AGP 9.4), JDK 17+ |
| Pruebas | JUnit 4, Compose UI Test, Espresso-Intents |

## Qué hace la app

1. **Acceso:** sin sesión iniciada no se ve ninguna otra pantalla (ver [Autenticación](#autenticación)).
2. **Hacer un pedido:** datos del cliente (validados), menú con control de stock, resumen con descuentos (promoción, 10 % desde la 5ª pizza) e IVA 19 %.
3. **Pedidos del día:** estados, totales, stock, llamar al cliente, verlo en el mapa y exportar la lista. Con búsqueda, filtro por estado y ordenamiento.
4. **Repartidores:** pantalla aparte con cada repartidor, sus comunas y los pedidos que lleva.
5. **Gestión de clientes y productos:** crear, editar y eliminar, con búsqueda, filtros y ordenamiento (ver [Gestión de entidades](#gestión-de-entidades)).
6. **Registro de actividades:** bitácora de sesiones, cambios y pedidos.
7. **Alertas automáticas:** stock bajo o agotado y pedidos atrasados.
8. **Consultar mis datos:** el cliente ve sus datos y el estado de sus pedidos.

## Autenticación

| | |
|---|---|
| Primera vez | Pantalla **Crear cuenta de acceso**: usuario (mín. 3 caracteres) y contraseña (mín. 8, con letras y números). **No hay credenciales por defecto.** |
| Código de recuperación | Al crear la cuenta se muestra una sola vez un código `XXXX-XXXX-XXXX-XXXX` (80 bits). Hay que guardarlo. |
| Inicio de sesión | Usuario y contraseña. El mensaje de error es el mismo si falla el usuario o la clave. |
| Restablecer contraseña | **¿Olvidaste tu contraseña?** ▸ usuario + código de recuperación + nueva contraseña. Cada código sirve una vez; al usarlo se emite uno nuevo. |
| Bloqueo | 5 intentos fallidos (inicio de sesión o restablecimiento) bloquean el acceso 5 minutos. Se conserva al reiniciar la app. |
| Cerrar sesión | Menú ▸ **Cerrar sesión** (también descarta el pedido a medias). |

- Contraseña y código se guardan solo como hash **PBKDF2-HMAC-SHA256** con sal propia (`ServicioAuth`), en `SharedPreferences` privadas. El respaldo en la nube y la transferencia a otro equipo las excluyen (`backup_rules.xml`, `data_extraction_rules.xml`).
- Hay **una sola cuenta por dispositivo**. La sesión vive en memoria: al cerrarse el proceso se vuelve a pedir la contraseña.
- Si se pierden la contraseña y el código, solo se recupera borrando los datos de la app.

## Gestión de entidades

| Entidad | Operaciones | Búsqueda, filtro y orden |
|---|---|---|
| **Clientes** | Crear, editar, eliminar. Un cliente con pedidos no se puede eliminar ni cambiarle nombre o correo. | Texto; todos / con pedidos / sin pedidos; nombre, más pedidos, mayor gasto |
| **Productos (pizzas)** | Crear, editar, eliminar. La receta se escribe como `Masa: 1, Mozzarella: 120` y se valida contra el inventario. Reabastecer ingredientes. | Texto; todas / disponibles / agotadas; nombre, precio ↑↓, más stock |
| **Pedidos** | Avanzar de estado (no se editan ni se cancelan) | Texto o `#número`; por estado; recientes, antiguos, mayor total, cliente |
| **Actividad** | Solo lectura | Texto; por tipo; solo mis acciones; recientes o antiguas |

Las reglas de filtrado y orden son funciones puras en `Consultas.kt`.

## Registro de actividades

Menú ▸ **Actividad**. Cada entrada guarda fecha, tipo, usuario y descripción. Registra inicios y cierres de sesión (también los intentos fallidos), restablecimientos de contraseña, altas, cambios y bajas de clientes y productos, reabastecimientos, pedidos confirmados y cada cambio de estado, alertas y consultas de clientes. Conserva las últimas 500 entradas (`RegistroActividad`).

## Alertas automáticas

`ReglasAlertas` evalúa condiciones predefinidas y `MotorAlertas` avisa **una sola vez por condición** (si se resuelve y reaparece, avisa de nuevo):

| Condición | Severidad |
|---|---|
| Ingrediente con menos del 20 % de su stock inicial | Advertencia |
| Ingrediente agotado | Crítica |
| Pedido que lleva más de 40 minutos sin salir a reparto | Crítica |

Se revisan al iniciar sesión, cuando cambian los datos y cada 30 segundos con la app abierta. Llegan como notificación del sistema (canal `alertas`; tocar la de un pedido abre Repartidores) y como tarjeta en la pantalla de inicio. La app pide el permiso de notificaciones al iniciar sesión (Android 13+).

## Consultar mis datos

Botón en la pantalla de inicio. El cliente ingresa el correo y el teléfono con los que pidió; si coinciden con un cliente registrado ve sus datos y el estado de sus pedidos del día. Si no coinciden, el mensaje es genérico (no revela quién está registrado). Es una vista dentro de la sesión del personal, no un acceso separado para clientes, y no limita los intentos.

## Conceptos de Android implementados

| Componente | Clase | Qué hace |
|---|---|---|
| **Activity** | `MainActivity`, `RepartidoresActivity` | Flujo de pedidos y seguimiento de repartidores. Se comunican con un Intent explícito y comparten los pedidos mediante `AlmacenPedidos`. |
| **Service** | `NotificacionPedidoService` | Servicio en primer plano (`dataSync`) que publica "Tu pedido #N va en camino" cuando el pedido pasa a *En camino*. Sigue funcionando con la app en segundo plano y se detiene solo. |
| **Content Provider** | `PedidosProvider` | Comparte los pedidos con otras apps, solo lectura. Protegido con el permiso `LEER_PEDIDOS`. |
| **Broadcast Receiver** | `ConexionWifiReceiver` | Al conectarse a una red Wi-Fi avisa y "sincroniza" los pedidos pendientes. Se registra con un `IntentFilter` en código. |

### Intents

| Tipo | Intent | Dónde |
|---|---|---|
| Explícito | `RepartidoresActivity.intent(contexto, numeroPedido?)` | Menú ▸ Repartidores; el extra `EXTRA_PEDIDO` destaca un pedido |
| Explícito (`PendingIntent`) | Tocar la notificación abre Repartidores en el pedido, con `MainActivity` como pantalla anterior | `Notificaciones.mostrar` |
| Explícito | Inicio del servicio de avisos | `AlmacenPedidos.avanzar` |
| Implícito | `ACTION_DIAL` `tel:+569…` | Botón **Llamar** |
| Implícito | `ACTION_VIEW` `geo:0,0?q=<dirección>` | Botón **Ver en mapa** |
| Implícito | `ACTION_SEND` `text/plain` con selector | **Exportar pedidos** |
| Sistema | `CONNECTIVITY_ACTION` | `ConexionWifiReceiver` |

Si ninguna app atiende un Intent implícito, se muestra un aviso en vez de cerrar la app.

### Content Provider para otras apps

```
content://com.example.pizzeriailnono.provider/pedidos        todos los pedidos
content://com.example.pizzeriailnono.provider/pedidos/<n>    el pedido número n
```

Columnas: `_id, cliente, telefono, direccion, detalle, repartidor, total, estado, fecha`.
Una app externa debe declarar `<uses-permission android:name="com.example.pizzeriailnono.permission.LEER_PEDIDOS" />` (permiso `dangerous`, porque incluye teléfono y dirección) y obtener el permiso del usuario. Insertar, modificar y borrar lanzan `UnsupportedOperationException`.

> Los pedidos viven en memoria (como en la versión de consola). Si Android cierra el proceso, el provider devuelve una lista vacía.

### UI adaptable

- Material 3 en todas las pantallas, con paleta propia y contraste verificado por pruebas.
- En pantallas anchas el contenido principal se centra con ancho máximo de 600 dp.
- Repartidores usa una grilla adaptativa (tarjetas de al menos 280 dp): 1 columna en un teléfono vertical y 2 o más en horizontal o tablet.
- Los botones de contacto bajan de línea (`FlowRow`) con pantallas angostas o letra grande.
- Soporta pantalla de borde a borde (edge-to-edge), rotación y tamaños de letra grandes.

## Resultado esperado

1. Al abrir la app por primera vez se crea la cuenta de acceso; después se inicia sesión. Tras entrar aparece un indicador de carga y luego la pantalla de bienvenida.
2. Con **Ver menú** se completa el pedido y se confirma.
3. En **Pedidos** (menú ▸ Pedidos) se avanza el estado. Al llegar a *En camino* aparece la notificación; al tocarla se abre **Repartidores** con ese pedido destacado.
4. **Llamar** abre el marcador con el número, **Ver en mapa** abre la app de mapas y **Exportar** abre el selector de apps para compartir.
5. Al conectarse a una red Wi-Fi llega el aviso de sincronización.
6. Si baja el stock o un pedido se atrasa, aparece una alerta (tarjeta y notificación).

## Evidencias

Capturas del recorrido real de la app en un emulador (las genera `CapturasTest#recorridoCompleto`, carpeta [`docs/capturas`](docs/capturas)). Se tomaron antes de agregar el acceso con cuenta y la gestión de entidades, así que no incluyen esas pantallas y la barra de filtros de algunas listas todavía no aparece.

**Flujo del pedido (UI Material 3)**

| Bienvenida | Datos del cliente | Menú de pizzas |
|---|---|---|
| ![](docs/capturas/01_bienvenida.png) | ![](docs/capturas/02_formulario_datos.png) | ![](docs/capturas/03_menu_pizzas.png) |

| Resumen | Pedido confirmado | Pedidos del día |
|---|---|---|
| ![](docs/capturas/04_resumen_pedido.png) | ![](docs/capturas/05_pedido_confirmado.png) | ![](docs/capturas/06_pedidos_en_preparacion.png) |

**Activities**

| Clientes | Productos y stock | Repartidores (2ª actividad) | Repartidores en horizontal |
|---|---|---|---|
| ![](docs/capturas/10_clientes.png) | ![](docs/capturas/11_productos.png) | ![](docs/capturas/09_activity_repartidores.png) | ![](docs/capturas/09b_repartidores_horizontal.png) |

**Service: aviso al cliente al pasar a *En camino***

| Pedido en camino | Notificación publicada por el servicio |
|---|---|
| ![](docs/capturas/07_pedido_en_camino.png) | ![](docs/capturas/08_service_notificacion.png) |

**Broadcast Receiver: el teléfono se conecta a Wi-Fi**

![](docs/capturas/13_receiver_wifi_notificacion.png)

Registro del receiver: [`13_receiver_logcat.txt`](docs/capturas/13_receiver_logcat.txt).

**Content Provider:** resultado real de consultar `content://com.example.pizzeriailnono.provider/pedidos` con un `ContentResolver`: [`12_provider_consulta.txt`](docs/capturas/12_provider_consulta.txt).

## Cómo ejecutarla

**Requisitos:** Android Studio (versión reciente con soporte de AGP 9), JDK 17+, Android SDK 37 y un emulador o teléfono con Android 8.0 (API 26) o superior.

1. Clona el repositorio y ábrelo en Android Studio (o usa la línea de comandos).
2. Ejecuta **Run ▸ app**, o por consola:
   ```bash
   ./gradlew installDebug          # Windows: gradlew.bat installDebug
   adb shell am start -n com.example.pizzeriailnono/.MainActivity
   ```
3. La primera vez la app muestra **Crear cuenta de acceso**: elige tu usuario y contraseña y **anota el código de recuperación**. No hay usuario ni contraseña predefinidos. Si la instalación ya tenía una cuenta y no la recuerdas, desinstala la app o borra sus datos.
4. En Android 13+ acepta el permiso de notificaciones cuando se pida (aparece al iniciar sesión).

### Probar cada componente a mano

```bash
# Receiver: simular que el teléfono se conecta a Wi-Fi (emulador)
adb shell svc wifi disable; sleep 5; adb shell svc wifi enable; adb logcat -d -s ConexionWifiReceiver

# Service: avanzar un pedido a "En camino" en la app y abrir la barra de notificaciones
adb shell cmd statusbar expand-notifications

# Provider: consultarlo desde otra app que tenga el permiso LEER_PEDIDOS.
# Desde el shell se puede comprobar que está registrado y protegido:
adb shell dumpsys package providers | grep -A3 pizzeriailnono
```

## Pruebas

```bash
./gradlew testDebugUnitTest            # pruebas unitarias (JVM, segundos)
./gradlew connectedDebugAndroidTest    # pruebas en emulador/teléfono conectado (varios minutos)
```

| Archivo | Qué verifica |
|---|---|
| `PedidoTest`, `ResumenesTest`, `GestorCargaTest` | Reglas de negocio: descuentos, IVA, estados, totales, progreso |
| `ServicioAuthTest` | Crear cuenta, iniciar sesión, claves débiles, restablecer con código (que rota), hash sin texto plano y bloqueo por intentos |
| `GestionTest` | Filtros y orden de clientes, productos, pedidos y actividad; parseo de recetas; eliminar del registro; alertas (una vez por condición, pedido atrasado); límite de la bitácora |
| `ContrasteTest` | Contraste de colores (accesibilidad) |
| `IntentsExternosTest` | Número a marcar, consulta de mapa, texto exportado y detector de Wi-Fi |
| `ComponentesTest` | Provider (consulta, filtro, proyección, solo lectura, permiso), Service (notificación y cierre) y Receiver (solo al conectarse a Wi-Fi) |
| `IntentsYActividadesTest` | Intent explícito y su extra, Intents implícitos (llamar, mapa, exportar), avanzar pedidos desde la segunda actividad y la grilla en horizontal |
| `AutenticacionTest` | Pantalla de acceso, credenciales incorrectas, entrar, cerrar sesión y restablecer contraseña |
| `FlujoPedidoTest`, `ProgresoInicialTest` | Flujo completo del pedido, navegación, rotación y stock |
| `CapturasTest` | Genera las capturas de `docs/capturas` (`-Pandroid.testInstrumentationRunnerArguments.class=com.example.pizzeriailnono.CapturasTest#recorridoCompleto`) |

Las pruebas con Intents interceptan los Intents hacia otras apps (no abren el marcador ni los mapas de verdad).

Las pruebas que abren `MainActivity` crean antes una cuenta de prueba (`CuentaDePruebaRule`, en `SesionDePrueba.kt`) e inician sesión por la pantalla de acceso con `iniciarSesion()`. No hay ninguna puerta trasera en el código de producción.

## Estructura

```
app/src/main/java/com/example/pizzeriailnono/
├── MainActivity.kt, RepartidoresActivity.kt      Activities
├── NotificacionPedidoService.kt, Notificaciones.kt   Service y canales de notificación
├── PedidosProvider.kt                             Content Provider
├── ConexionWifiReceiver.kt                        Broadcast Receiver y detector de Wi-Fi
├── IntentsExternos.kt, AccionesPedido.kt          Intents implícitos (llamar, mapa, exportar)
├── AlmacenPedidos.kt                              Pedidos compartidos entre componentes
├── ServicioAuth.kt, AuthViewModel.kt, PantallasAuth.kt   Autenticación (hash, bloqueo, recuperación) y su UI
├── Actividad.kt, Alertas.kt, Consultas.kt         Bitácora, alertas automáticas, filtros y ordenamiento
├── PizzeriaViewModel.kt, Pantallas*.kt, BarraSuperior.kt, ui/theme/   UI con Compose
└── Pedido.kt, Producto.kt, Inventario.tk.kt, …    Dominio (sin dependencias de Android)
```

## Limitaciones

- Solo la cuenta de acceso se guarda en disco. Clientes, productos, pedidos, stock, bitácora y sesión viven en memoria y se pierden al cerrarse el proceso.
- Una sola cuenta por dispositivo; no hay pantalla para agregar más usuarios ni roles.
- Las alertas se evalúan con la app abierta; con el proceso cerrado no llegan (haría falta WorkManager).
- Los pedidos confirmados no se pueden editar ni cancelar (habría que devolver los ingredientes al inventario).
- Los avisos "por correo" son simulados: se muestran en pantalla, no se envía ningún correo.
- El estado *En camino* es el último; no hay "Entregado".
- La sincronización con Wi-Fi es simulada (muestra una notificación).
- El evento de Wi-Fi solo se recibe mientras la app está en memoria: Android no entrega ese evento a receptores declarados en el manifiesto.
