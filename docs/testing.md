# Pruebas

## Dónde corre cada cosa

| Capa | Herramienta | Dónde |
|---|---|---|
| Contrato (schemas y fixtures) | `protocol/validate.py` | CI (ubuntu) y local |
| Lógica pura del host | xUnit v3 + Shouldly | CI (ubuntu) y local |
| Servidor | `WebApplicationFactory` + `FakeTimeProvider` | CI (ubuntu) y local |
| Adaptador de PowerPoint | xUnit v3, `Category=PowerPoint` | Local, en una PC con PowerPoint |
| Lógica de Android | JUnit 4 + Turbine + `mockwebserver3` | CI (ubuntu) y local |
| Flujos clave en varias API | Robolectric en SDK 24, 26, 30, 34 y 37 | CI (ubuntu) y local |
| Capturas | Roborazzi sobre Robolectric | CI (ubuntu) y local |
| Interacción de UI | Compose UI Test sobre Robolectric | CI (ubuntu) y local |
| Release de Android con R8 | `:app:minifyReleaseWithR8` y el constructor de los registrars de ML Kit en `seeds.txt` | CI (ubuntu) y local |
| Lógica del cliente web | Vitest | CI (ubuntu) y local |
| Cliente web en el iPad | Playwright con WebKit (iPad gen 7 horizontal y vertical, y el layout en cinco tamaños) contra el DemoServer | CI (ubuntu) y local |
| Compatibilidad con Safari 16.4 | `eslint-plugin-compat`, TypeScript con `lib` ES2022 y `build.target safari16.4` | CI (ubuntu) y local |
| Celular | `adb` por depuración inalámbrica (`screencap`, `uiautomator dump`, `input tap`) | Galaxy S25 Ultra de Joaco, hasta v0.1.1 |
| Autoprueba de PowerPoint | `Atril.exe --self-test` | Notebook de la iglesia |
| Punta a punta | Test instrumentado + DemoServer + emulador API 37 | Después del MVP (`e2e.yml`) |
| Manual | Checklists C y D (A después del MVP) | La iglesia, el iPad del pastor |

El MVP no tiene emulador (la PC de Joaco no tiene virtualización en el firmware). Robolectric 4.18 empieza en la API 24, que es el `minSdk` (ADR-0010).

Desde v0.2.0 no se prueba a mano en el celular ni en ningún otro dispositivo (Joaco, 29/11/2026), y no hay equipo Apple: todo lo que se pueda se cubre con tests automáticos, y el iPad se prueba por primera vez con la checklist D.

## Host

### Contrato

- Cada fixture se deserializa, se vuelve a serializar y queda igual (`JsonNode.DeepEquals`), fechas incluidas (`yyyy-MM-ddTHH:mm:ss.fffZ`).
- Para cada fixture `state-*.json`, el `StateStore` arma ese mismo escenario desde el dominio y el JSON resultante es igual al fixture.

### Lógica pura (TDD)

- `ShowSequence`: show completo; rango 3 a 10; show personalizado; ocultas al principio, al medio y al final; actual oculta (`position: null`, la siguiente es la próxima visible); loop (después de la última viene la primera visible); una sola diapositiva; todas ocultas menos una.
- `StateStore`: la revisión crece de a uno por snapshot publicado; un snapshot igual al vigente no se publica; 10 cambios en 10 ms publican como mucho 2 snapshots y el último es el vigente.
- `PairingCode`: 6 dígitos con ceros a la izquierda; vence a los 10 minutos; un solo uso; renovarlo invalida el anterior.
- `PairingAttemptLimiter`: 5 fallos en 5 minutos por IP bloquean; la ventana se libera sola; IPs independientes.
- Tokens: formato `atk_` + 43 caracteres; hash estable; comparación en tiempo constante.
- Ids: `h_` y `p_` + 16 hex; el de presentación cambia si cambia cualquiera de sus entradas.
- `QrPayload`: arma y parsea, escapa el nombre, admite varias `ip`.
- Filtro de red: cada rango permitido, IPv4 mapeada en IPv6 y una pública rechazada.
- `ScreenTarget.FitSlide`: 4:3 en una ventana 16:9 recorta los costados; 16:9 en 4:3 recorta arriba y abajo; en un segundo monitor con coordenadas negativas; con la misma proporción no cambia; barras de menos de 5 px (1366×768, 1360×768, 1920×1082) no se recortan; con un resto impar el píxel de más queda abajo; con una proporción inválida (0, negativa, NaN, infinito) no cambia.
- Test de arquitectura: referencias permitidas entre proyectos.

### Servidor

1. `GET /v1/hello` y `GET /v1/health` sin token: 200.
2. `POST /v1/pair` con el código correcto: 200 con un token válido que sirve en `/v1/state`; el mismo código otra vez: 401 `invalid-code`.
3. Código vencido (`FakeTimeProvider` + 10 min): 401.
4. Cinco fallos: el sexto da 429 con `Retry-After` y `retryAfterSeconds`; pasados 5 minutos vuelve a aceptar.
5. Sin token, token mal formado o revocado: 401 `unauthorized`.
6. IP pública simulada: 403 `forbidden-network` en todos los endpoints.
7. `X-Atril-Protocol: 2`: 426 `incompatible-protocol`.
8. `/v1/events`: el primer evento llega enseguida con el snapshot vigente y `retry: 2000`; un cambio produce `state` con `revision + 1`; 15 s sin cambios producen `ping`; un cliente que no lee no frena a otro.
9. Imágenes: 404 antes de generarse; 200 con `ETag` e `immutable`; 304 con `If-None-Match`; id inválido o índice 0: 404; pedir una faltante le sube la prioridad (el fake del actor lo registra).
10. `DELETE /v1/devices/self`: 204 y después 401.
11. Todo error sale como `application/problem+json` con un `type` de la lista del schema.
12. Cliente web: `/` sin token y con `no-cache`; `/assets/…` con `immutable` por un año; desde una IP pública, 403 como todo lo demás.
13. `GET /v1/health` con `Access-Control-Allow-Origin: *`.
14. `POST /v1/pair` con `platform: "web"` pone la cookie `atril_token` (`HttpOnly`, `SameSite=Strict`, `Path=/`, 400 días); con Android no hay cookie.
15. La cookie autentica `/v1/state`; sin cookie ni token, o con la de un dispositivo revocado: 401. `DELETE /v1/devices/self` la borra.
16. `POST /v1/pair` y `DELETE /v1/devices/self` con `Origin` de otro host: 403 `forbidden-origin`.
17. Los estáticos llevan `X-Content-Type-Options: nosniff` y `X-Frame-Options: DENY`.

### PowerPoint (integración)

La presentación de prueba la arma el test por COM al empezar y la cierra al terminar, así no se versiona ningún `.pptx`: 8 diapositivas 16:9, la 3 con 3 animaciones, la 5 oculta, notas con acentos, saltos de línea y emojis.

Si al empezar ya hay un PowerPoint abierto con presentaciones, los tests se saltean con un mensaje claro: nunca tocan el trabajo abierto de Joaco.

1. PowerPoint abierto sin presentaciones: `connected` y `presentation: null`.
2. Abrir la presentación: `slideCount: 8`, notas leídas, `aspectRatio` 1,7778.
3. Empezar el show: `running`, posición 1, total 7.
4. `View.Next()`: snapshot nuevo en menos de 350 ms (reconciliación a 250 ms, ADR-0009).
5. En la 3: `clicks {0,3}`; después de `Next()`, `{1,3}`.
6. `GotoSlide(5)`: `hidden: true` y `position: null`.
7. `View.State` en negro y en blanco: `black` y `white`.
8. Última: `next: null`; con `LoopUntilStopped`, `next.index` 1.
9. Pantalla negra del final: `ended`; `Exit()`: `show: null`.
10. Exportación: PNG de 1600 px de ancho con el alto según el aspecto, sin temporales sueltos.
11. Guardar con cambios: cambia `presentation.id`.
12. Cerrar PowerPoint: `notRunning`, y `POWERPNT.EXE` termina en menos de 10 s.

La detección de capacidades por late binding se prueba con un fake de la abstracción que hace las llamadas por `IDispatch` (miembro inexistente → capacidad apagada, sin excepción).

### Autoprueba en la notebook (`--self-test`)

La PC de Joaco no tiene PowerPoint, así que el adaptador se prueba de verdad en la notebook con `Atril.exe --self-test`:

- Si ya hay presentaciones abiertas, no toca nada: lo avisa y sale con código 3.
- Si PowerPoint no está instalado, lo informa y sale con código 2.
- Si Atril ya está corriendo en la bandeja, pide salir de Atril primero y sale con código 4 (dos actores sobre el mismo PowerPoint falsean la prueba).
- Si PowerPoint no está abierto, lo abre solo para la prueba y lo cierra al final. Si está abierto sin presentaciones (lo abrió una persona), se engancha por la ROT como en el culto y al final pide cerrarlo con la X para verificar que `POWERPNT.EXE` termina en menos de 10 s.
- Arma por COM una presentación temporal (6 diapositivas 16:9, la 3 con 3 animaciones, la 5 oculta, notas con acentos, saltos de línea y emojis), corre el show con el mismo actor del host y prueba: enganche, metadatos y notas, inicio, avanzar, clics, oculta, negro, blanco, última, fin, salida, exportación de las 6 imágenes, eventos recibidos (ADR-0009), cierre y que `POWERPNT.EXE` termine.
- Mide la latencia `View.Next()` → snapshot con y sin una exportación en curso, y la duración de cada exportación.
- Vista en vivo (ADR-0011): captura la ventana del show (tamaño, posición, milisegundos de captura y de JPEG, y si salió negra, que es la señal para sumar Desktop Duplication); verifica el recorte a la diapositiva (las barras que quedan afuera son negras, sin mirar los 2 px junto a la diapositiva, y la diapositiva no; sin proporción, FALLA); mide, después de un clic, cuándo llega la primera captura y cuándo se queda quieta; y hace 4 rondas de clics (una de calentamiento) midiendo la CPU de Atril y de PowerPoint. Falla si Atril pasa del 2 % de media o del 15 % de pico.
- Escribe `logs\selftest-<fecha>.txt` con OK o FALLA por paso, sus milisegundos, la versión y bitness de PowerPoint y cuántos eventos llegaron, y lo muestra en una ventana al terminar. Sale con 0 si todo dio OK y con 1 si algo falló.

### Rendimiento del host

```powershell
$cores = (Get-CimInstance Win32_ComputerSystem).NumberOfLogicalProcessors
$cpu = (Get-Counter '\Process(Atril)\% Processor Time' -SampleInterval 1 -MaxSamples 60).CounterSamples.CookedValue
($cpu | Measure-Object -Average).Average / $cores
(Get-Counter '\Process(Atril)\Working Set - Private').CounterSamples.CookedValue / 1MB
```

El log del host registra, por cambio de diapositiva, los milisegundos entre el evento de PowerPoint y la publicación del snapshot, y por exportación, la duración de cada diapositiva y el total.

## Android

### JVM

- Contrato: cada fixture se decodifica y se vuelve a codificar a un JSON equivalente.
- `StateStream`: parsea `state`; ignora `ping` y eventos desconocidos; 35 s sin bytes reconecta; backoff 0,5 / 1 / 2 / 4 / 5 s con jitter acotado; 401 termina en `Unauthorized` sin reintentos; 426 en `Incompatible`.
- QR y deep link: válidos, con datos faltantes, puerto inválido, varias IP, nombre con espacios y acentos.
- `SessionRepository`: transiciones de la máquina de estados; revisión menor del mismo host reemplaza; repetida se ignora; si en esa IP responde otro `host.id`, se descarta y se vuelve a resolver.
- Reloj del host: mediana del offset y cronómetro correctos con diferencias positivas y negativas.
- ViewModels: cada fixture `state-*.json` produce el `UiState` esperado.
- Robolectric en SDK 24, 26, 30, 34 y 37: emparejar por deep link y por código + IP contra un `MockWebServer`, ver un cambio de diapositiva, perder el stream y volver ("Reconectando…" y vuelta a "En vivo"), y desvincular.
- Escáner (`ScanFlowTest`, Robolectric con un `QrScanner` falso en `QrScanners.factory`): un QR de Atril empareja; cancelar deja la bienvenida sin mensajes; módulo no disponible abre el ingreso manual con su mensaje; un error y una excepción muestran el suyo; un QR ajeno, "Este código QR no es de Atril."; un segundo toque con el escáner abierto no abre otro.
- `CrashLog`: un error no atrapado se guarda y sigue al handler anterior; el arranque siguiente ofrece el informe y después lo olvida.
- `ZoomStateTest`: los mismos casos que `zoom.ts`. `SlideLayoutTest`: en cinco tablets, 4:3 y 16:9, y los tres modos, todo entra (SIGUE de 120, lugar para las notas, marcos con la proporción y dentro de su columna) y las diapositivas quedan lo más grandes posible; 50/50 iguales; encabezado en dos líneas; SIGUE y zoom al costado solo si entran; SIGUE o NOTAS ocultos le dan su lugar a las diapositivas; y cuándo no entra (se usa el diseño del teléfono).
- `ViewModesTest`: 50/50 marcado en COMPLETA por defecto; 70/30 agranda el panel tocado; la marca sigue al último selector; "Salir" vuelve al modo anterior; 50/50 y 70/30 salen directo del ampliado; abajo del ampliado queda el modo anterior; qué se guarda y cómo se lee. `SettingsStoreTest`: el panel y el tamaño se guardan en DataStore y se leen igual.

### Capturas (Roborazzi)

| Eje | Valores |
|---|---|
| Estados | Conectando, Esperando PowerPoint, Esperando show, En vivo con clics pendientes, En vivo sin notas, notas largas, negro, blanco, en pausa, oculta, última, terminó, reconectando, imagen pendiente, incompatible; bienvenida, buscando, sin resultados, código, código incorrecto, demasiados intentos, permiso de red local |
| Modos de vista | 50/50 (el de los estados de arriba), 70/30 desde EN PANTALLA y desde COMPLETA, ampliado de cada panel, en teléfono vertical y tablet horizontal; ampliado reconectando en tablet; 70/30 y ampliado con letra a 2,0 en teléfono; tablet vertical en 50/50, 70/30 y ampliado; 70/30 en teléfono horizontal |
| Proporción y notas | Mazo 4:3 (`desktop/assets/demo-4x3`) en 50/50, 70/30 desde cada panel y ampliado; notas largas con "Siguen más notas ↓" |
| Zoom | 2× movido en 70/30 (tablet), 1,5× en teléfono, 2× en el ampliado (tablet) y 3× sobre "Terminó la presentación" (el aviso no se agranda); NOTAS oculta en teléfono |
| Dispositivos | Teléfono vertical 411×891 dp, teléfono horizontal 891×411 dp, tablet horizontal 1280×800 dp, tablet vertical 800×1280 dp |
| Fuente | Escala 1,0 y 1,5; además 2,0 en "En vivo" en teléfono |
| Tema | Normal; alto contraste en "En vivo" teléfono y tablet |

Las diapositivas de las capturas salen de `desktop/assets/demo/` y `desktop/assets/demo-4x3/` (`DemoSlides`). En las capturas con zoom los botones se activan con la acción de accesibilidad, sin toque, para que el ripple no cambie la imagen entre corridas. La comparación es exacta; si Windows y Linux renderizan distinto pese a la fuente empaquetada, se graban en CI y se documenta en el PR.

En el MVP: los estados de "En vivo" (con clics pendientes, negro, oculta, última, terminó, reconectando, imagen pendiente), Esperando PowerPoint, Bienvenida y Código, en teléfono vertical y tablet horizontal con escala de fuente 1,0. El resto de la matriz queda para después.

### Interacción

- Una pulsación larga muestra los controles y se ocultan a los 4 s sin uso; un toque no hace nada.
- Zoom (Robolectric): en 1× no hay flechas y "Alejar" está apagado; "Acercar" sube de a un nivel hasta 3× y ahí se apaga; "Restablecer zoom" vuelve a 1×; mantener "Mover abajo" sigue moviendo hasta el borde, donde se apaga, sin mostrar la barra de controles; el ampliado tiene sus propios controles y ahí "Acercar" no se mueve al aparecer las flechas; un mantener que se sale del botón no se traga el toque siguiente. La barra de controles ya no tiene "Letra −" ni "Letra +".
- Modos de vista (Robolectric): solo el selector tocado último queda seleccionado; cada selector elige para su panel; en el ampliado, "Salir de la vista ampliada" se ve y sale; la pulsación larga muestra los controles fuera del ampliado y no dentro.
- Ningún gesto cambia de diapositiva.
- El contador tiene `liveRegion` educada y se anuncia como "Diapositiva 6 de 23".
- `enableAccessibilityChecks()` necesita API 34 en un dispositivo y no funciona en Robolectric. Sin emulador, los tests de UI verifican con aserciones propias que cada control mida al menos 48 dp y tenga etiqueta, y un test JVM verifica el contraste de los tokens.

### Punta a punta (después del MVP)

- `e2e.yml`: DemoServer en segundo plano (`--pairing-code 123456 --auto-advance 2s`), emulador API 37 con KVM (`ReactiveCircus/android-emulator-runner`), `adb shell pm grant` del permiso `ACCESS_LOCAL_NETWORK`, y un test que abre `atril://pair?v=1&id=…&name=Demo&code=123456&port=47900&ip=10.0.2.2`, se empareja y ve tres cambios en menos de 10 s.
- En el emulador el descubrimiento por NSD no ve al host (la red del emulador está detrás de un NAT); el descubrimiento se prueba en dispositivos físicos.

### Modo diagnóstico de la app (después del MVP)

En Ajustes, cinco toques sobre la versión. Muestra host, IP, red, diferencia de reloj (5 pedidos a `/v1/health`, el de menor ida y vuelta), latencia publicación → pantalla de los últimos 50 cambios (p50 y p95), reconexiones y último error, con un botón "Copiar informe".

## Cliente web

Desde `web/`: `npm run lint`, `npm test`, `npm run build` y `npm run e2e` (necesita `npx playwright install webkit` una vez y el SDK de .NET).

### Vitest

- `LiveReducer`: show con captura, contador, clics y siguiente; sin captura y host anterior sin `screen`; negro y blanco; fin del show; PowerPoint cerrado u ocupado durante el show; esperando PowerPoint y show; oculta y última; conectando antes del primer snapshot.
- Avisos de reconexión a los 3 s y a los 60 s; formato del cronómetro.
- `LiveStream`: primer `state`, backoff del protocolo con espera entre la mitad y el total del paso, muerto a los 35 s, `ping` como señal de vida, 401 en la prueba frena para siempre, reconexión inmediata al volver a primer plano, cuál es el primer estado de cada conexión, y una prueba vieja no corta la conexión nueva.
- `HostClock`: sin muestras vale 0; ignora el primer snapshot de cada conexión y las horas ilegibles; mediana de las últimas 10.
- Emparejamiento: sin respuesta, "offline" a los 10 s.
- `isIpad`: iPad por user agent, iPadOS en modo escritorio por el toque, y ni Mac ni PC.
- Modos de vista (`view.ts`): los mismos casos que `ViewModesTest` de Android.
- Zoom (`zoom.ts`): niveles de 1× a 3×; alejar recentra; cada flecha mueve un 20 % de lo visible; tope en los bordes; en 1× no se mueve; al cambiar de nivel la vista queda adentro; restablecer; cambio de diapositiva arriba al centro; la transformación CSS.
- Layout (`layout.ts`): en 1080×810, 810×1080, 1180×820, 1024×768 y 1366×1024, con 4:3 y 16:9 y los tres modos, todo entra y las diapositivas quedan lo más grandes posible; además los mismos casos sueltos que `SlideLayoutTest`. `fitLayout` deja igual los cinco tamaños y, en ventanas bajas (844×390, 700×500 y 1024×400), calcula un alto mayor para que las diapositivas no bajen de 80.
- Recarga por versión (`update.ts`): recarga si el host tiene otra versión, no si coincide, una sola vez por versión, nada sin versión; lectura de `host.version` de `/v1/hello`.
- QR: código de 6 dígitos y solo nombres `.local`; salto al nombre si `/v1/health` responde, quedarse en la IP si no o si tarda más de 2,5 s, y no saltar si ya está ahí.

### Playwright (WebKit, iPad gen 7 horizontal y vertical)

`playwright.config.ts` levanta el DemoServer (`--web dist`, código `123456`, puerto 47911; control en 47912). Un recorrido: "Seguir en Safari igual", código, Bloqueo automático, En vivo, clics pendientes, negro, blanco, una captura que no baja ("Sin vista en vivo" y vuelve sola), reconexión (tecla `d` y `/v1/events` abortado), fin del show, desvincular; y otro con un código incorrecto. Los modos de vista tienen su propio recorrido:
- 50/50 marcado en COMPLETA;
- 70/30 desde cada panel, comprobando que crece el panel tocado y que se mueve la marca;
- el ampliado de cada panel tapa la pantalla y muestra "Salir" visible y de al menos 44×44;
- "Salir" vuelve al modo anterior y "50/50" sale directo;
- ningún cambio de modo pide de nuevo una imagen;
- al recargar queda el modo guardado y nunca el ampliado.

El zoom tiene otro: acercar dos veces aplica 2× solo al panel marcado, aparecen las flechas, "Mover abajo" mueve, la diapositiva siguiente mantiene el nivel y vuelve arriba, "Restablecer" vuelve a 1×, el ampliado tiene sus controles y al recargar arranca en 1×.

`layout.spec.ts` levanta un segundo DemoServer con el mazo 4:3 (`--demo ../desktop/assets/demo-4x3`, puerto 47913) y recorre 1080×810, 810×1080, 1180×820, 1024×768 y 1366×1024, con 4:3 y 16:9, notas cortas y largas, en 50/50, 70/30 desde cada panel y ampliado, con y sin zoom. En cada caso comprueba que la página no scrollea, que el contador, SIGUE (de al menos 120 de alto) y NOTAS entran enteros, que ninguna diapositiva pisa el contador, SIGUE o NOTAS, y que los controles de zoom entran y no tapan ninguna diapositiva. Guarda una captura de cada caso en `web/test-results/layout/`; las de 1080×810 y 810×1080 se versionan en `web/e2e/screenshots/layout/`. Las diapositivas y el contador, SIGUE y NOTAS se miden contra la caja `.slides` (que recorta), y el zoom contra su columna. Otro test abre una ventana de 844×390: la página no scrollea, las diapositivas no bajan de 80 y la vista scrollea adentro.

Otro test simula que la notebook tiene otra versión y comprueba que, al cortar el stream, la página se recarga sola, y que no se recarga de nuevo por la misma versión. Las pruebas que reconectan devuelven en `/v1/hello` la versión del build, para que no recarguen. Las capturas de cada corrida van a `web/test-results/screenshots/` (en CI, el artifact `web-screenshots`). Las versionadas de `web/e2e/screenshots/` se actualizan a propósito con `$env:ATRIL_RECORD = '1'; npm run e2e` y se revisan a ojo; no se comparan píxel a píxel.

## Checklists manuales

### A — PC de Joaco + emulador (después del MVP)

1. `dotnet run --project desktop/tools/Atril.DemoServer -- --pairing-code 123456`.
2. Emulador API 37: emparejar por deep link o IP `10.0.2.2` y seguir los cambios con las teclas del DemoServer.
3. Emulador API 24: lo mismo, para el camino de versiones viejas.
4. Cortar el DemoServer: "Reconectando…" con la última diapositiva atenuada; volver a levantarlo: "En vivo" en menos de 5 s.

### B — PC de Joaco + Galaxy S25 Ultra en la misma Wi-Fi

El agente maneja el celular por `adb` (instalar, abrir, `input tap` sobre coordenadas de `uiautomator dump`, `screencap`); lo físico lo hace Joaco. Nunca se apaga el Wi-Fi del celular: se corta el `adb` inalámbrico.

1. "Buscar la notebook": aparece el selector del sistema, se elige la PC y se pide el código.
2. QR con la cámara del sistema (abre la app por el deep link) y con el escáner de la app; deep link por `adb shell am start -d "atril://pair?..."`.
3. Camino del permiso de red local: pantalla previa, diálogo del sistema; si se niega, mensaje claro y forma de reintentar.
4. Cambios desde el DemoServer (`n`, `p`, `b`, `w`, `e`).
5. Cortar el DemoServer y volver a levantarlo: "Reconectando…" con la última diapositiva atenuada y vuelta a "En vivo" en menos de 5 s.
6. Rotación y fuente del sistema al máximo.
7. App 10 minutos en segundo plano: al volver reconecta en menos de 5 s.
8. 30 minutos sin tocar: la pantalla sigue encendida.
9. Desvincular desde la app y desde la notebook.
10. Arranque en frío con `adb shell am start -W` hasta la última diapositiva vista.

### C — Iglesia: notebook + proyector + tablet del pastor

1. Instalar el Setup.exe (x86 si Windows es de 32 bits: Configuración → Sistema → Acerca de). Si aparece SmartScreen: "Más información" → "Ejecutar de todas formas".
2. Aceptar el aviso de Atril y el pedido de permiso de Windows para el firewall.
3. Menú de la bandeja → "Diagnóstico…" y guardar el informe para el agente.
4. Autoprueba: salir de Atril desde la bandeja, abrir PowerPoint sin presentaciones, Win + R → `%LocalAppData%\Atril\current\Atril.exe --self-test`, seguir lo que pide (al final, cerrar PowerPoint con la X) y guardar `%LocalAppData%\AtrilData\logs\selftest-<fecha>.txt` para el agente. Volver a abrir Atril desde el menú Inicio.
5. Abrir la presentación del domingo y esperar "24 de 24 listas".
6. Tablet: instalar el APK, "Buscar la notebook", elegirla y escribir el código.
7. F5 en la notebook con el proyector: la tablet muestra la 1.
8. Diez clics rápidos con el clicker: la tablet termina en la diapositiva correcta.
9. Diapositiva con animaciones: "Faltan N clics" correcto. Con tres apariciones por clic, "EN PANTALLA" muestra cada paso y "COMPLETA" la diapositiva entera, sin parpadeos entre capturas y sin que la animación se trabe en el proyector. Con una transición o un video o animación en loop, la vista en vivo se actualiza y se queda quieta a los 4 s como mucho.
10. `B` (negro), `W` (blanco) y volver: "EN PANTALLA" en negro o blanco con su cartel y "COMPLETA" intacta.
11. Última diapositiva: "Es la última diapositiva". `Esc`: "Terminó la presentación".
12. Wi-Fi de la tablet apagado 20 s: "Reconectando…" y vuelta en menos de 5 s.
13. Cerrar y abrir PowerPoint: "Esperando PowerPoint" y vuelta.
14. Reiniciar la notebook: Atril arranca solo y la tablet reconecta.
15. 90 minutos de show con la tablet enchufada: la pantalla no se apaga.
16. CPU y RAM de Atril durante 5 minutos de show (Administrador de tareas), anotadas en el PR.
17. Retardo clic → proyector: filmar con el S25 a 240 fps el LED del clicker y la pantalla proyectada, diez clics con Atril abierto y diez con Atril cerrado; anotar la CPU de `POWERPNT.EXE` en los dos casos.
18. Si la tablet no ve la notebook pero el diagnóstico dice que `/v1/health` local responde: revisar el firewall del antivirus o el aislamiento de clientes del Wi-Fi (probar con el hotspot de un celular).

### D — Primera vez en el iPad del pastor

1. iPad: Ajustes → General → Información → anotar la versión. Con menos de 16.4, avisarle al agente antes de seguir.
2. iPad y notebook en la misma Wi-Fi. En la notebook: ícono de Atril → "Conectar un dispositivo" → "iPad o navegador".
3. Cámara del iPad apuntando al QR → tocar el aviso: se abre Safari con "Agregá Atril a la pantalla de inicio". Anotar si la barra de Safari dice `<nombre>.local` (el iPad encontró la notebook por su nombre) o la IP. Si la Cámara no lee el QR, escribir en Safari `http://` y la IP que muestra la ventana, con `:47900`.
4. Compartir → "Agregar a inicio" → "Agregar". Abrir Atril desde el ícono nuevo: se ve sin la barra de Safari.
5. Escribir el código de la notebook. En el paso que sigue: Ajustes → Pantalla y brillo → Bloqueo automático → Nunca, y "Listo".
6. F5 en la notebook: "EN PANTALLA" y "COMPLETA" con la 1, "Diapositiva 1 de N", SIGUE y NOTAS. Girar el iPad: se acomoda en horizontal y vertical.
7. Diapositiva con animaciones: "Faltan N clics" baja con cada clic y "EN PANTALLA" muestra cada paso.
8. Cerrar Atril en el iPad (deslizar hacia arriba) y abrirlo: no pide el código. En 70/30 con COMPLETA grande se ven enteros el contador, SIGUE, los controles de zoom y NOTAS, sin scroll. Acercar, mover con las flechas y "Restablecer".
9. Salir de Atril en la notebook desde la bandeja y abrirlo a los 20 s: el iPad muestra "Reconectando…" y vuelve solo. Bloquear el iPad un minuto y desbloquearlo: vuelve enseguida.
10. 15 minutos de show sin tocar el iPad: la pantalla no se apaga.
11. En COMPLETA, tocar "70/30": COMPLETA se agranda. Tocar "Ampliar" y después "Salir": vuelve a 70/30. Cerrar Atril y abrirlo: sigue en 70/30.
12. Actualizaciones: con Atril abierto en el iPad, instalar una versión nueva en la notebook. Cuando el iPad reconecta, se recarga solo. Desde la 0.2.0, la primera vez hay que cerrarlo y abrirlo.
13. Si algo falla, una captura del iPad (botón de encendido + subir volumen, o + inicio) y el informe de "Diagnóstico…" de la notebook para el agente.
