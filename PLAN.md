# Plan de Atril v1

## Objetivo

Que quien predica vea en una tablet Android apoyada en el atril, sin darse vuelta, la diapositiva que PowerPoint está proyectando, la que sigue y sus notas. El host es una notebook vieja con Windows 10 y la proyección no se puede ver afectada.

## MVP (v0.1.0)

El 29/11/2026 Joaco decidió sacar el MVP en el día. Esta sección manda sobre el resto de este documento, `AGENTS.md`, `CLAUDE.md` y `docs/agent/PROMPT.md`.

- **Una rama y un PR.** Todo va en `feature/mvp`, con un único PR en draft contra `main` desde que existe el CI, así cada push lo corre. Los hitos de abajo son etapas dentro de esa rama. Al final: `/review`, CI verde, merge, tag `v0.1.0` y release.
- **Sin emulador.** La PC de Joaco no tiene la virtualización habilitada en el firmware y no se puede reiniciar. Android se prueba con tests JVM, Robolectric en varias API, Roborazzi y el Galaxy S25 Ultra por depuración inalámbrica (`docs/testing.md`).
- **Sin PowerPoint en la PC de Joaco.** El adaptador se prueba con tests marcados y con `Atril.exe --self-test`, que Joaco corre en la notebook de la iglesia.
- **Release local.** `tools/release.ps1` arma y publica v0.1.0 desde la PC de Joaco. El release por CI queda para después.

### Alcance, en orden de prioridad

Si el día se acorta, se corta desde abajo.

1. **Host:** Core, Server con todo `docs/protocol.md`, adaptador de PowerPoint completo con `--self-test`, y DemoServer.
2. **Android:** emparejar por QR (escáner y deep link) o por código + IP; vista En vivo adaptable con todos los estados de `docs/ux.md`, A− y A+, pantalla encendida, modo inmersivo y reconexión.
3. **Bandeja:** "Conectar un dispositivo", primer arranque (firewall), autoarranque, logs, `--diagnose` y `--demo`. Instalador Velopack x64 y x86.
4. **Buscar la notebook:** DNS-SD en el host, selector en Android 17 y NSD en las versiones anteriores.
5. **Ajustes mínimos** (tamaño de notas, mostrar siguiente y notas, desvincular), ícono y pulido con `/impeccable` (`shape` antes de la UI; `critique` y `polish` al final).

### Hitos

El agente actualiza esta tabla a medida que avanza.

| Hito | Contenido | Estado |
|---|---|---|
| 0 | Entorno, skills y revisión del diseño | hecho |
| 1 | Esqueleto, contrato y CI | hecho |
| 2 | Host: núcleo, servidor y DemoServer | hecho |
| 3 | Adaptador de PowerPoint y `--self-test` | hecho (falta correrlo con PowerPoint real en la notebook) |
| 4 | Android: emparejamiento y En vivo | hecho y probado en el S25 |
| 5 | Bandeja, diagnóstico e instalador | hecho y probado en la PC de Joaco (instalar, autoarranque, desinstalar) |
| 6 | Buscar la notebook | hecho; selector de Android 17 probado en el S25 |
| 7 | Ajustes, ícono y pulido | hecho |
| 8 | Release v0.1.0 | hecho: merge, tag y release desde el último commit de `feature/mvp` |

## v0.1.1 — Vista en vivo

Pedido de Joaco después de probar con PowerPoint real: ver lado a lado lo que se proyecta (paso a paso) y la diapositiva completa (ADR-0011). Rama `feature/pantalla-real`, un PR.

| Paso | Estado |
|---|---|
| Contrato (`show.current.screen`, `/v1/live`) y host (captura, eventos en STA propio, autoprueba) | hecho |
| App: "EN PANTALLA" y "COMPLETA" lado a lado, siguiente y notas abajo | hecho |
| Celular por adb (APK firmado, vertical, horizontal y host 0.1.0) | hecho |
| Desvincular visible: en la app ("Conectando…" y "No encuentro…") y en la ventana de Windows | hecho |
| Merge y release v0.1.1 (prerelease) | hecho |
| Autoprueba en la ThinkPad y `/review` | no se corrieron: Joaco pidió cerrar sin más pruebas; quedan para la próxima versión |

## v0.2.0 — iPad y escáner de Android

La tablet del pastor es un iPad: cliente web servido por el host (ADR-0012), más el arreglo del cierre al escanear en Android. Rama `feature/cliente-web`, un PR. Sin pruebas en dispositivos ni equipo Apple: solo automáticas (testing.md).

| Paso | Estado |
|---|---|
| Android: R8 conserva los registrars de ML Kit (causa del cierre); escáner detrás de `QrScanner` con `ModuleInstallClient` y un mensaje para cada resultado; registro de cierres con "Copiar informe" | hecho |
| Contrato: `platform: "web"`, `forbidden-origin` y fixtures | hecho |
| Host: cliente web embebido, cookie, chequeo de `Origin`, CORS en health, selector "iPad o navegador" / "App de Android" y QR `http://` | hecho |
| Cliente web (`web/`): Vitest, Playwright WebKit en iPad horizontal y vertical, lint de compatibilidad con Safari 12 | hecho |
| CI (job `web` y R8 de release) y `release.ps1` con el build web | hecho |
| `/review` (19 hallazgos, ninguno crítico ni alto) y arreglos de lo que correspondía; el resto queda en el PR | hecho |
| Merge y release v0.2.0 (prerelease) | hecho |
| Primera vez en el iPad del pastor (checklist D de testing.md) | Joaco |

## v0.3.0 — Modos de vista

Pedido del pastor, que lee desde COMPLETA y con el 50/50 tenía que hacer zoom. Cada panel tiene su selector con 50/50, 70/30 y Ampliar (ux.md, "Modos de vista"). Además, el iPad se actualiza solo al reconectar. Rama `feature/modos-de-vista`, un PR. Sin pruebas en dispositivos.

| Paso | Estado |
|---|---|
| Web: reductor y recarga por versión (Vitest), selectores, 70/30 animado, ampliado con "Salir", guardado en `localStorage` y etiquetas de accesibilidad | hecho |
| Web: Playwright WebKit con capturas de cada modo en el iPad horizontal y vertical, "Salir" y recarga por versión; arreglo del punto de estado ovalado | hecho |
| Android: reductor (JUnit), DataStore, ViewModel, selectores, ampliado y Roborazzi de cada modo en teléfono y tablet | hecho |
| `release.ps1`: los programas que escriben en stderr ya no cortan el script | hecho |
| `/review` (16 hallazgos: 2 medios en Android, 14 bajos) y arreglos de lo que correspondía; el resto queda en el PR | hecho |
| Merge y release v0.3.0 (prerelease) | hecho |

## v0.4.0 — Layout y zoom

Correcciones desde el iPad real (10,2", 4:3, iPadOS 26): en 70/30 la pantalla se cortaba, la captura llegaba con barras negras y A−/A+ ocupaban lugar. Layout calculado que entra sin scroll, marcos con la proporción de la presentación, zoom con botones y recorte de la captura (ux.md y ADR-0013). Primero web, después Android. Rama `feature/layout-y-zoom`, un PR. Sin pruebas en dispositivos.

| Paso | Estado |
|---|---|
| Host: recorte de la captura a la diapositiva (`FitSlide`, TDD) y su paso en `--self-test`; DemoServer con `--demo` y mazo 4:3 | hecho |
| Web: Safari 16.4, reductor del zoom y cálculo del layout (Vitest), pantalla nueva sin A−/A+, zoom en el ampliado | hecho |
| Web: Playwright en cinco tamaños de iPad, 4:3 y 16:9, cada modo, notas cortas y largas, con y sin zoom, con capturas | hecho |
| Android: zoom y layout de tablet (JUnit), tablet sin scroll, teléfono con scroll, sin "Letra −" ni "Letra +", Roborazzi de los modos en teléfono y tablet | hecho |
| `/review` (13 hallazgos: 4 medios y 9 bajos) y arreglos de lo que correspondía; el resto queda en el PR | hecho |
| Merge y release v0.4.0 (prerelease) | hecho |

## Alcance de v1

**Incluye**
- Host de Windows en la bandeja: enganche a PowerPoint, estado del show, imágenes, servidor en la red local, descubrimiento, emparejamiento, instalador, autoarranque y diagnóstico.
- App de Android: conexión (selector del sistema, lista, QR, IP), vista En vivo adaptable a teléfono y tablet, ajustes y reconexión.
- Releases por tag con instaladores de Windows (x64 y x86), portable y APK firmado.

**Queda afuera de v1**
- Controlar la presentación desde la tablet.
- Ver animaciones paso a paso o videos.
- TLS (ADR-0008), otros programas de presentación (Keynote, Google Slides, Impress, FreeShow). El iPad entró en v0.2.0 (ADR-0012).
- Play Store, firma de código en Windows, telemetría.

## Restricciones

- **Notebook de la iglesia:** Lenovo ThinkPad viejo, Windows 10, Intel HD Graphics, proyector como pantalla 2 extendida (1280×720, a la derecha de la pantalla principal de 1366 px). Windows 10 está fuera de soporte desde octubre de 2025; la versión exacta de Windows y de PowerPoint se confirma con `Atril.exe --diagnose`.
- **PC de Joaco:** Windows 11, sin PowerPoint y sin virtualización en el firmware (no hay emulador de Android).
- **Red:** el Wi-Fi de la iglesia puede no tener internet y puede aislar clientes.
- **Dispositivos:** la tablet del pastor tiene una versión de Android desconocida (`minSdk 24`, ADR-0010). Celular de prueba: Galaxy S25 Ultra con Android 17.
- **Costo:** nada pago.
- **Prioridad:** ante cualquier conflicto, gana la proyección (ver el resumen de `docs/architecture.md`).

## Presupuestos

Se miden, no se suponen. Cómo medir cada uno: `docs/testing.md`. Los que dependen de PowerPoint o de la notebook se miden en la iglesia.

| Métrica | Objetivo |
|---|---|
| Retardo clic → proyector con Atril abierto | El mismo que con Atril cerrado (± 1 cuadro a 240 fps) |
| CPU del host sin show | < 0,5 % promedio en 60 s |
| CPU del host con show (un cambio cada 5 s) | < 2 % promedio, sin picos > 15 % |
| RAM del host | < 90 MB de working set privado |
| Latencia clic → tablet, misma red | < 300 ms p95 |
| Primera generación de 30 diapositivas en la notebook | < 60 s |
| Arranque en frío de la app hasta la última diapositiva vista | < 2 s |
| Reconexión tras volver el host o el Wi-Fi | < 5 s |
| Tamaño del APK | < 12 MB |

## Hitos en detalle

Cada hito termina con su DoD cumplido, commits pusheados y la fila de la tabla actualizada.

### Hito 0 — Entorno y revisión del diseño

- Informe de entorno en el cuerpo del PR; se instaló lo que faltaba (.NET SDK 10, JDK 21, `jsonschema`, Android SDK) y las skills de android/skills y Roborazzi.
- Revisión con `/plan-eng-review` y `/plan-design-review`. Lo de severidad alta que afecta al MVP se aplicó a los docs; el resto está en "Después del MVP".

### Hito 1 — Esqueleto, contrato y CI

- `desktop/`: `Atril.slnx`, `Directory.Build.props`, `Directory.Packages.props`, proyectos y tests con las referencias de `docs/architecture.md` y `EnableWindowsTargeting` para compilar todo en Linux; test de arquitectura. `global.json` en la raíz del repo (el SDK lo busca desde el directorio actual).
- DTOs del protocolo en Core y test de contrato: cada fixture se deserializa, se vuelve a serializar y queda igual (`JsonNode.DeepEquals`).
- `android/`: wrapper de Gradle, version catalog, `build-logic` con convention plugins, módulos, Spotless. `:core:model` con los modelos y el mismo test de contrato, que usa `protocol/v1/fixtures` como recursos de test sin copiarlos.
- `.github/workflows/ci.yml` en `pull_request` y `workflow_dispatch`, sin correr para cambios solo de docs, con `concurrency` que cancela corridas viejas y caché de NuGet y Gradle:
  - `protocol` (ubuntu): `python protocol/validate.py`;
  - `desktop` (ubuntu): build de toda la solución + tests sin la categoría PowerPoint;
  - `android` (ubuntu): `spotlessCheck`, `lintDebug`, `testDebugUnitTest`, `verifyRoborazziDebug`, `assembleDebug`.
- **DoD:** PR draft abierto con el CI verde; `dotnet test` y `gradlew testDebugUnitTest` verdes en local.

### Hito 2 — Host: núcleo, servidor y DemoServer

- Core: `StateStore` (revisiones, agrupado de 30 ms), `ShowSequence`, `PairingCode`, `PairingAttemptLimiter`, tokens, ids, `QrPayload`, filtro de red, registro de dispositivos en JSON con escritura atómica.
- Server: todo `docs/protocol.md` (endpoints, SSE con `state` y `ping`, auth, filtro de red, ProblemDetails, imágenes con ETag, `304` e `immutable`).
- Fakes: `DemoPresentationSource` sobre `desktop/assets/demo/demo.json`.
- `tools/Atril.DemoServer`: imprime IPs, código y un QR en texto (`AsciiQRCode`), acepta `--pairing-code` y `--auto-advance`, y con teclas en la consola pasa de diapositiva (`n`, `p`), pone negro o blanco (`b`, `w`), termina (`e`) y sale (`q`).
- **DoD:** escenarios de servidor de `docs/testing.md` verdes; `curl.exe -N` contra el DemoServer muestra `state` y `ping`.

### Hito 3 — Adaptador de PowerPoint y `--self-test`

- Actor STA con su loop, `IMessageFilter`, enganche, reconciliación a 250 ms sin eventos (ADR-0009), metadatos y notas, exportación con prioridad (nada más que actual y siguiente durante el show), `ComScope`, late binding, `busy`, desenganche y liberación cuando PowerPoint queda invisible.
- Tests de integración que arman su propia presentación por COM (`Category=PowerPoint`), escritos y marcados: en la PC de Joaco se saltean.
- `Atril.exe --self-test` (`docs/testing.md`), con una `Atril.App` mínima (Generic Host, servidor, `--demo`, bandeja con "Salir") que se completa en el hito 5.
- **DoD:** lógica pura del adaptador verde; sin PowerPoint, `--self-test` informa que no está instalado y sale con código 2.

### Hito 4 — Android: emparejamiento y En vivo

- `/impeccable shape` sobre `docs/ux.md` antes de la UI.
- `:core:model`, `:core:network`, `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:connect` (bienvenida, QR, código + IP) y `:feature:live`, con deep link `atril://pair` y el escáner de Google.
- Permiso `ACCESS_LOCAL_NETWORK` con su pantalla previa y el caso "denegado": en Android 17 el QR y la IP manual no pasan por el selector.
- En vivo adaptable con todos los estados de `docs/ux.md`, A− y A+, pantalla encendida, modo inmersivo, edge-to-edge y reconexión.
- Tests: JVM (`mockwebserver3`, Turbine, contrato), Robolectric en varias API y Roborazzi de los estados principales en teléfono y tablet.
- **DoD:** tests verdes; en el celular de Joaco la app se empareja con el DemoServer por QR y por código + IP, sigue `n`, `p`, `b`, `w`, `e`, y reconecta al cortar y levantar el DemoServer.

### Hito 5 — Bandeja, diagnóstico e instalador

- Bandeja con íconos por estado y menú; ventana "Conectar un dispositivo" (QR con `PngByteQRCode`, código con vencimiento y "Renovar", red, progreso de imágenes, dispositivos vinculados con "Desvincular"); primer arranque (firewall); instancia única; autoarranque; logs; `--diagnose` y `--demo`.
- Velopack: hooks y `desktop/tools/pack.ps1` (Setup.exe y portable, `win-x64` y `win-x86`).
- **DoD:** en la PC de Joaco: instalar con el Setup.exe, arrancar, emparejar con `curl.exe`, verificar la clave de autoarranque y lanzar ese mismo comando a mano, desinstalar y comprobar que se borró `AtrilData`; CPU y RAM medidas en modo demo.

### Hito 6 — Buscar la notebook

- Host: DNS-SD con `DnsServiceRegister` y re-registro ante cambios de red.
- Android: selector del sistema en Android 17, `registerServiceInfoCallback` en 14 a 16, `discoverServices` + `resolveService` en 6 a 13 (con `MulticastLock` cuando corresponde).
- **DoD:** con `Atril.App --demo` corriendo, "Buscar la notebook" en el celular encuentra la PC de Joaco y se empareja con el código.

### Hito 7 — Ajustes, ícono y pulido

- Ajustes: tamaño de notas, mostrar siguiente y notas, desvincular, acerca de.
- Ícono: SVG fuente en `design/icon/atril.svg`; ícono adaptable y monocromo de Android, splash, `.ico` y variantes de la bandeja.
- `/impeccable critique` y `polish` sobre las capturas de Roborazzi y el código Compose.
- **DoD:** capturas actualizadas a propósito y revisadas; lo que salga de la crítica aplicado o justificado en el PR.

### Hito 8 — Release v0.1.0

- `tools/release.ps1`: versión por parámetro; APK firmado con la keystore de `%USERPROFILE%\.atril\` (se crea la primera vez); Setup.exe y portable `win-x64` y `win-x86`; `SHA256SUMS.txt`; `gh release create` con notas.
- `/review` y `/cso` sobre el diff de la rama (subagentes), arreglos, CI verde, merge, tag `v0.1.0` y release.
- README con las instrucciones de instalación.
- El release sale como prerelease: el adaptador nunca corrió contra PowerPoint real. Joaco lo promueve (`gh release edit v0.1.0 --prerelease=false`) cuando `--self-test` da 0 en la notebook.
- **DoD:** release publicado con todos los assets; el APK del release instalado en el celular y el Setup.exe x64 en la PC de Joaco.

## Después del MVP

- Emulador y e2e en CI (`e2e.yml`) y checklist A.
- Release por CI (`release.yml`) con los secretos de la keystore.
- Matriz completa de Roborazzi de `docs/testing.md`.
- Modo diagnóstico de la app (latencia p50/p95, reloj, reconexiones).
- Alto contraste.
- Baseline profile.
- TLS (ADR-0008, opción B).
- Volver a encontrar el host por DNS-SD si cambia su IP (en Android 17, con `FLAG_USER_APPROVED_ONLY` y `checkPermissionForService`).
- De la prueba en el S25 y en la PC de Joaco:
  - conservar la pila de navegación si Android recrea la actividad en segundo plano (hoy vuelve al inicio);
  - borrar la regla `AtrilTablet` al desinstalar (pide UAC; hoy queda apuntando a un programa que ya no existe).
- De las revisiones de cierre (`/review` y `/cso`), lo que no se arregló en el MVP:
  - la regla del firewall verificada por programa y puerto, y aviso si la red es de dominio;
  - imágenes exportadas seguidas en memoria en lugar de `File.Exists` en cada pasada;
  - DemoServer solo en loopback salvo con `--lan`;
  - `AllowedHosts` con las IP propias y tope de streams por dispositivo e IP;
  - lockfiles de NuGet, verificación de dependencias de Gradle, hashes en `pip` y firma de código del instalador;
  - la contraseña de la keystore fuera del portapapeles (por ejemplo, un diálogo que solo ve Joaco).
- De la revisión de ingeniería (severidad media y baja):
  - fixtures de `busy`, `paused`, `white` y "PowerPoint sin presentación", y el `UiState` de `busy` en `docs/ux.md`;
  - reloj del host sin el primer `state` de cada conexión, o medido con `/v1/health`;
  - aviso a los 20 s sin bytes, antes de cortar a los 35 s;
  - valores de enum desconocidos en el cliente y su regla en `docs/protocol.md`;
  - `validate.py` con chequeo real de `date-time`;
  - filtros por ruta en cada job del CI;
  - DNS-SD con instancia estable en ASCII y el nombre en el TXT; v1 solo IPv4 en `docs/protocol.md`; un interruptor de depuración para forzar cada estrategia de descubrimiento en el S25;
  - plan B si la cuenta de la notebook no es administradora, y reglas de firewall leídas con `INetFwPolicy2` (incluidas las de bloqueo);
  - aviso si Windows es anterior a 1607 y la matriz de soporte de .NET 10 en Riesgos;
  - latencia medida en la app, `reportFullyDrawn()` y el último snapshot guardado para el arranque en frío;
  - `startedAt` guardado por presentación, para que el cronómetro no vuelva a cero si Atril se reinicia;
  - exportaciones fallidas con backoff y abandono; IPs del QR probadas en paralelo;
  - schemas con partes comunes (`host`, versión, `slide`); `WWW-Authenticate` en 401 y `Upgrade` en 426;
  - tope global de intentos por código, IPv6 agrupada por /64 y conexiones por IP;
  - confirmación "¿Conectar con {notebook}?" al abrir un deep link (sin TLS no hay integridad del host);
  - puerto ocupado o cambiado en ajustes;
  - antivirus que pone en cuarentena el instalador sin firma, en Riesgos y en la checklist C;
  - `--host-id` en el DemoServer para el e2e; `/review` por hito sobre su rango de commits; fuentes de los hechos de `docs/research.md` sin link.
- De la revisión de diseño (severidad media y baja):
  - layout por alto además de ancho (teléfono horizontal, tablet vertical), sin nada bajo el recorte de la cámara;
  - números siempre como posición en el show (`position` en `show.next`), "Sigue: 7 de 23";
  - textos de clics, pantalla negra o blanca ("en el proyector"), combinaciones de estados y prioridades;
  - mostrar y ocultar siguiente y notas como dos opciones guardadas, con sus cuatro layouts;
  - contador más grande que el reloj y cronómetro definido (formato, ícono, se frena al terminar);
  - pantalla encendida también en Conectando, Reconectando y Terminó; último snapshot al abrir en frío;
  - rotación: seguir al sistema (Android 16 ignora la orientación fija en tablets) y sacar "fijar en ajustes";
  - ventana "Conectar un dispositivo": nombre de la notebook, código que se renueva solo, estados de PowerPoint y de red, alto según el contenido para 125 % de escala, alto contraste de Windows;
  - dispositivos vinculados contra conectados, lista con confirmación al desvincular;
  - íconos de bandeja por forma y según el tema de la barra; menú con Ajustes, nombre visible y confirmación al salir; Regenerar deshabilitado durante el show;
  - primer arranque con el caso "rechazó el permiso" y el aviso del firewall de Windows;
  - TalkBack (anuncios por estado y etiquetas), textos de "Incompatible" con las versiones, diseño de Ajustes, brillo de las diapositivas, borde de diapositiva visible (`#5E5E64`), alto contraste completo, notas en Medium, contraste de los tokens contra `surface`, chip de batería baja y preparación de la tablet (No molestar, Fijar app) en la checklist C.

## Riesgos

| Riesgo | Prob. | Impacto | Mitigación |
|---|---|---|---|
| El adaptador llega a la iglesia sin haber corrido contra PowerPoint real | Alta | Alto | Release como prerelease hasta que `--self-test` dé 0; reconciliación como fuente de verdad; logs detallados; lo que salga va a v0.1.1 |
| Atril demora a PowerPoint (eventos sincrónicos o exportar durante el show) | Media | Alto | Sin eventos (ADR-0009); durante el show solo se exportan actual y siguiente y solo si exportar tarda menos de 250 ms |
| Versiones reales de la tablet y la notebook desconocidas hasta la iglesia | Alta | Alto | Joaco pasa antes los datos de "Acerca de" de la tablet (Android y Google Play Services) y de la notebook (`winver`, 32 o 64 bits, versión de PowerPoint) |
| PowerPoint de la notebook viejo o sin algunos miembros | Media | Bajo | Late binding y capacidades por sesión |
| Windows de la notebook anterior a 1903 | Baja | Bajo | Sin DNS-SD; QR o IP |
| Windows de 32 bits en la notebook | Media | Alto | Build `win-x86` en cada release |
| Exportar diapositivas traba la proyección | Media | Alto | Prioridad baja, nada en los 700 ms posteriores a un cambio, pre-generación al abrir |
| Antivirus con firewall propio | Media | Alto | `--diagnose` y checklist C. La red Pública ya no afecta: la regla vale en todos los perfiles para la subred local (ADR-0008) |
| Wi-Fi con aislamiento de clientes | Baja | Alto | Diagnóstico lo detecta; usar otra red (hotspot de un celular) |
| Selector de Android 17 con fallas en Samsung | Media | Medio | Camino del permiso `ACCESS_LOCAL_NETWORK` |
| Escáner de QR sin descargar y sin internet en la iglesia | Media | Bajo | Descarga anticipada del módulo; código manual |
| Sin emulador: la tablet vieja solo se prueba en Robolectric | Media | Medio | Robolectric en 24 (`minSdk`, ADR-0010), 26, 30, 34 y 37, y la tablet real en la checklist C |
| La tablet tiene Android 6 y no puede instalar la app (`minSdk 24`) | Baja | Alto | Joaco confirma la versión antes; si es Android 6, build aparte con Compose viejo (ADR-0010) |
| Capturas de Roborazzi distintas entre Windows y Linux | Media | Bajo | Fuente propia empaquetada; si persiste, grabarlas en CI |
| SmartScreen al instalar sin firma | Alta | Bajo | Pasos en el README |
| Pérdida de la keystore | Baja | Alto | Queda solo en la PC de Joaco, sin copia externa (su decisión): si se pierde, se reinstala la app y se vuelve a emparejar |
| Minutos de CI del plan gratuito | Media | Medio | Todo en ubuntu; sin CI para docs; corridas viejas canceladas |

## Lo que solo puede hacer Joaco

- Aceptar los pedidos de UAC y los avisos del firewall de Windows en su PC y en la notebook.
- Emparejar el celular por depuración inalámbrica (Opciones de desarrollador → Depuración inalámbrica → "Vincular dispositivo con código de sincronización") y pasarle al agente IP, puerto y código para `adb pair`.
- Iniciar sesión en `gh` (`gh auth login --web`) si el keyring no tiene la cuenta JoaquimColacilli.
- Guardar en su gestor de contraseñas la keystore y su contraseña.
- Pasar antes de la iglesia la versión de Android y de Google Play Services de la tablet, y de la notebook `winver`, si Windows es de 32 o 64 bits y la versión de PowerPoint.
- Promover el release a definitivo cuando `--self-test` dé 0 en la notebook.
- En la iglesia: correr `Atril.exe --self-test`, la checklist C con el proyector y la tablet de su papá, instalar el APK en la tablet (permitir apps de origen desconocido) y pasarle al agente los informes de `--self-test` y `--diagnose`.
