# Pruebas

## Dónde corre cada cosa

| Capa | Herramienta | Dónde |
|---|---|---|
| Contrato (schemas y fixtures) | `protocol/validate.py` | CI (ubuntu) y local |
| Lógica pura del host | xUnit v3 + Shouldly | CI (ubuntu) y local |
| Servidor | `WebApplicationFactory` + `FakeTimeProvider` | CI (ubuntu) y local |
| Adaptador de PowerPoint | xUnit v3, `Category=PowerPoint` | Local, en una PC con PowerPoint |
| Lógica de Android | JUnit 4 + Turbine + `mockwebserver3` | CI (ubuntu) y local |
| Capturas | Roborazzi sobre Robolectric | CI (ubuntu) y local |
| Interacción de UI | Compose UI Test sobre Robolectric | CI (ubuntu) y local |
| Punta a punta | Test instrumentado + DemoServer + emulador API 37 | `e2e.yml` (manual) y local |
| Manual | Checklists A, B y C | PC de Joaco, su celular, la iglesia |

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

### PowerPoint (integración)

La presentación de prueba la arma el test por COM al empezar y la cierra al terminar, así no se versiona ningún `.pptx`: 8 diapositivas 16:9, la 3 con 3 animaciones, la 5 oculta, notas con acentos, saltos de línea y emojis.

Si al empezar ya hay un PowerPoint abierto con presentaciones, los tests se saltean con un mensaje claro: nunca tocan el trabajo abierto de Joaco.

1. PowerPoint abierto sin presentaciones: `connected` y `presentation: null`.
2. Abrir la presentación: `slideCount: 8`, notas leídas, `aspectRatio` 1,7778.
3. Empezar el show: `running`, posición 1, total 7.
4. `View.Next()`: snapshot nuevo en menos de 300 ms con eventos, o de 600 ms solo con reconciliación.
5. En la 3: `clicks {0,3}`; después de `Next()`, `{1,3}`.
6. `GotoSlide(5)`: `hidden: true` y `position: null`.
7. `View.State` en negro y en blanco: `black` y `white`.
8. Última: `next: null`; con `LoopUntilStopped`, `next.index` 1.
9. Pantalla negra del final: `ended`; `Exit()`: `show: null`.
10. Exportación: PNG de 1600 px de ancho con el alto según el aspecto, sin temporales sueltos.
11. Guardar con cambios: cambia `presentation.id`.
12. Cerrar PowerPoint: `notRunning`, y `POWERPNT.EXE` termina en menos de 10 s.

La detección de capacidades por late binding se prueba con un fake de la abstracción que hace las llamadas por `IDispatch` (miembro inexistente → capacidad apagada, sin excepción).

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

### Capturas (Roborazzi)

| Eje | Valores |
|---|---|
| Estados | Conectando, Esperando PowerPoint, Esperando show, En vivo con clics pendientes, En vivo sin notas, notas largas, negro, blanco, en pausa, oculta, última, terminó, reconectando, imagen pendiente, incompatible; bienvenida, buscando, sin resultados, código, código incorrecto, demasiados intentos, permiso de red local |
| Dispositivos | Teléfono vertical 411×891 dp, teléfono horizontal 891×411 dp, tablet horizontal 1280×800 dp, tablet vertical 800×1280 dp |
| Fuente | Escala 1,0 y 1,5; además 2,0 en "En vivo" en teléfono |
| Tema | Normal; alto contraste en "En vivo" teléfono y tablet |

Las diapositivas de las capturas salen de `desktop/assets/demo/` (copiadas a los recursos de test). La comparación es exacta; si Windows y Linux renderizan distinto pese a la fuente empaquetada, se graban en CI y se documenta en el PR.

### Interacción

- Un toque muestra los controles y se ocultan a los 4 s.
- A− y A+ respetan el rango y se guardan.
- Ningún gesto cambia de diapositiva.
- El contador tiene `liveRegion` educada y se anuncia como "Diapositiva 6 de 23".
- Todos los tests de UI corren con `enableAccessibilityChecks()` (tamaño táctil, contraste, etiquetas).

### Punta a punta

- `e2e.yml`: DemoServer en segundo plano (`--pairing-code 123456 --auto-advance 2s`), emulador API 37 con KVM (`ReactiveCircus/android-emulator-runner`), `adb shell pm grant` del permiso `ACCESS_LOCAL_NETWORK`, y un test que abre `atril://pair?v=1&id=…&name=Demo&code=123456&port=47900&ip=10.0.2.2`, se empareja y ve tres cambios en menos de 10 s.
- En el emulador el descubrimiento por NSD no ve al host (la red del emulador está detrás de un NAT); el descubrimiento se prueba en dispositivos físicos.

### Modo diagnóstico de la app

En Ajustes, cinco toques sobre la versión. Muestra host, IP, red, diferencia de reloj (5 pedidos a `/v1/health`, el de menor ida y vuelta), latencia publicación → pantalla de los últimos 50 cambios (p50 y p95), reconexiones y último error, con un botón "Copiar informe".

## Checklists manuales

### A — PC de Joaco + emulador

1. `dotnet run --project desktop/tools/Atril.DemoServer -- --pairing-code 123456`.
2. Emulador API 37: emparejar por deep link o IP `10.0.2.2` y seguir los cambios con las teclas del DemoServer.
3. Emulador API 24: lo mismo, para el camino de versiones viejas.
4. Cortar el DemoServer: "Reconectando…" con la última diapositiva atenuada; volver a levantarlo: "En vivo" en menos de 5 s.

### B — PC de Joaco + Galaxy S25 Ultra en la misma Wi-Fi

1. "Buscar la notebook": aparece el selector del sistema, se elige la PC y se pide el código.
2. QR con la cámara del sistema (abre la app por el deep link) y con el escáner de la app.
3. Camino del permiso de red local: pantalla previa, diálogo del sistema; si se niega, mensaje claro y forma de reintentar.
4. Cambios desde el DemoServer (`n`, `p`, `b`, `w`, `e`) y, si hay PowerPoint, con una presentación real con animaciones y una oculta.
5. Wi-Fi apagado y prendido, modo avión, cambio de red.
6. Rotación, fuente del sistema al máximo, TalkBack.
7. App 10 minutos en segundo plano: al volver reconecta en menos de 5 s.
8. 30 minutos sin tocar: la pantalla sigue encendida.
9. Desvincular desde la app y desde la notebook.

### C — Iglesia: notebook + proyector + tablet del pastor

1. Instalar el Setup.exe (x86 si Windows es de 32 bits: Configuración → Sistema → Acerca de). Si aparece SmartScreen: "Más información" → "Ejecutar de todas formas".
2. Aceptar el aviso del firewall. Si la red figura como Pública, cambiarla a Privada.
3. Menú de la bandeja → "Diagnóstico…" y guardar el informe para el agente.
4. Abrir la presentación del domingo y esperar "24 de 24 listas".
5. Tablet: instalar el APK, "Buscar la notebook", elegirla y escribir el código.
6. F5 en la notebook con el proyector: la tablet muestra la 1.
7. Diez clics rápidos con el clicker: la tablet termina en la diapositiva correcta.
8. Diapositiva con animaciones: "Faltan N clics" correcto.
9. `B` (negro), `W` (blanco) y volver.
10. Última diapositiva: "Es la última diapositiva". `Esc`: "Terminó la presentación".
11. Wi-Fi de la tablet apagado 20 s: "Reconectando…" y vuelta en menos de 5 s.
12. Cerrar y abrir PowerPoint: "Esperando PowerPoint" y vuelta.
13. Reiniciar la notebook: Atril arranca solo y la tablet reconecta.
14. 90 minutos de show con la tablet enchufada: la pantalla no se apaga.
15. CPU y RAM de Atril durante 5 minutos de show (Administrador de tareas), anotadas en el PR.
16. Comparar la fluidez de las transiciones en el proyector con Atril abierto y cerrado.
17. Si la tablet no ve la notebook pero el diagnóstico dice que `/v1/health` local responde: revisar el firewall del antivirus o el aislamiento de clientes del Wi-Fi (probar con el hotspot de un celular).
