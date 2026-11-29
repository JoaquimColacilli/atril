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
3. **Bandeja:** "Conectar un dispositivo", primer arranque (firewall y red pública), autoarranque, logs, `--diagnose` y `--demo`. Instalador Velopack x64 y x86.
4. **Buscar la notebook:** DNS-SD en el host, selector en Android 17 y NSD en las versiones anteriores.
5. **Ajustes mínimos** (tamaño de notas, mostrar siguiente y notas, desvincular), ícono y pulido con `/impeccable` (`shape` antes de la UI; `critique` y `polish` al final).

### Hitos

El agente actualiza esta tabla a medida que avanza.

| Hito | Contenido | Estado |
|---|---|---|
| 0 | Entorno, skills y revisión del diseño | hecho |
| 1 | Esqueleto, contrato y CI | pendiente |
| 2 | Host: núcleo, servidor y DemoServer | pendiente |
| 3 | Adaptador de PowerPoint y `--self-test` | pendiente |
| 4 | Android: emparejamiento y En vivo | pendiente |
| 5 | Bandeja, diagnóstico e instalador | pendiente |
| 6 | Buscar la notebook | pendiente |
| 7 | Ajustes, ícono y pulido | pendiente |
| 8 | Release v0.1.0 | pendiente |

## Alcance de v1

**Incluye**
- Host de Windows en la bandeja: enganche a PowerPoint, estado del show, imágenes, servidor en la red local, descubrimiento, emparejamiento, instalador, autoarranque y diagnóstico.
- App de Android: conexión (selector del sistema, lista, QR, IP), vista En vivo adaptable a teléfono y tablet, ajustes y reconexión.
- Releases por tag con instaladores de Windows (x64 y x86), portable y APK firmado.

**Queda afuera de v1**
- Controlar la presentación desde la tablet.
- Ver animaciones paso a paso o videos.
- TLS (ADR-0008), iPad o web, otros programas de presentación (Keynote, Google Slides, Impress, FreeShow).
- Play Store, firma de código en Windows, telemetría.

## Restricciones

- **Notebook de la iglesia:** Lenovo ThinkPad viejo, Windows 10, Intel HD Graphics, proyector como pantalla 2 extendida (1280×720, a la derecha de la pantalla principal de 1366 px). Windows 10 está fuera de soporte desde octubre de 2025; la versión exacta de Windows y de PowerPoint se confirma con `Atril.exe --diagnose`.
- **PC de Joaco:** Windows 11, sin PowerPoint y sin virtualización en el firmware (no hay emulador de Android).
- **Red:** el Wi-Fi de la iglesia puede no tener internet y puede aislar clientes.
- **Dispositivos:** la tablet del pastor tiene una versión de Android desconocida (por eso `minSdk 23`). Celular de prueba: Galaxy S25 Ultra con Android 17.
- **Costo:** nada pago.
- **Prioridad:** ante cualquier conflicto, gana la proyección (ver el resumen de `docs/architecture.md`).

## Presupuestos

Se miden, no se suponen. Cómo medir cada uno: `docs/testing.md`. Los que dependen de PowerPoint o de la notebook se miden en la iglesia.

| Métrica | Objetivo |
|---|---|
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

- Actor STA con su loop, `IMessageFilter`, enganche, eventos con sink propio (ADR-0009), reconciliación, metadatos y notas, exportación con prioridad, `ComScope`, late binding, `busy` y desenganche.
- Tests de integración que arman su propia presentación por COM (`Category=PowerPoint`), escritos y marcados: en la PC de Joaco se saltean.
- `Atril.exe --self-test` (`docs/testing.md`), con una `Atril.App` mínima (Generic Host, servidor, `--demo`, bandeja con "Salir") que se completa en el hito 5.
- **DoD:** lógica pura del adaptador verde; sin PowerPoint, `--self-test` informa que no está instalado y sale con código 2.

### Hito 4 — Android: emparejamiento y En vivo

- `/impeccable shape` sobre `docs/ux.md` antes de la UI.
- `:core:model`, `:core:network`, `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:connect` (bienvenida, QR, código + IP) y `:feature:live`, con deep link `atril://pair` y el escáner de Google.
- En vivo adaptable con todos los estados de `docs/ux.md`, A− y A+, pantalla encendida, modo inmersivo, edge-to-edge y reconexión.
- Tests: JVM (`mockwebserver3`, Turbine, contrato), Robolectric en varias API y Roborazzi de los estados principales en teléfono y tablet.
- **DoD:** tests verdes; en el celular de Joaco la app se empareja con el DemoServer por QR y por código + IP, sigue `n`, `p`, `b`, `w`, `e`, y reconecta al cortar y levantar el DemoServer.

### Hito 5 — Bandeja, diagnóstico e instalador

- Bandeja con íconos por estado y menú; ventana "Conectar un dispositivo" (QR con `PngByteQRCode`, código con vencimiento y "Renovar", red, progreso de imágenes, dispositivos vinculados con "Desvincular"); primer arranque (firewall y red pública); instancia única; autoarranque; logs; `--diagnose` y `--demo`.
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
- **DoD:** release publicado con todos los assets; el APK del release instalado en el celular y el Setup.exe x64 en la PC de Joaco.

## Después del MVP

- Emulador y e2e en CI (`e2e.yml`) y checklist A.
- Release por CI (`release.yml`) con los secretos de la keystore.
- Matriz completa de Roborazzi de `docs/testing.md`.
- Modo diagnóstico de la app (latencia p50/p95, reloj, reconexiones).
- Alto contraste.
- Baseline profile.
- TLS (ADR-0008, opción B).

## Riesgos

| Riesgo | Prob. | Impacto | Mitigación |
|---|---|---|---|
| El adaptador llega a la iglesia sin haber corrido contra PowerPoint real | Alta | Alto | `--self-test` antes del culto, reconciliación como fuente de verdad, logs detallados; lo que salga va a v0.1.1 |
| Los eventos COM no llegan en .NET 10 | Media | Medio | Sink propio (ADR-0009); reconciliación a 250 ms durante el show si no llegan; `--self-test` lo mide |
| PowerPoint de la notebook viejo o sin algunos miembros | Media | Bajo | Late binding y capacidades por sesión |
| Windows de la notebook anterior a 1903 | Baja | Bajo | Sin DNS-SD; QR o IP |
| Windows de 32 bits en la notebook | Media | Alto | Build `win-x86` en cada release |
| Exportar diapositivas traba la proyección | Media | Alto | Prioridad baja, nada en los 700 ms posteriores a un cambio, pre-generación al abrir |
| Red marcada como Pública o antivirus con firewall propio | Media | Alto | Aviso en el primer arranque y diagnóstico |
| Wi-Fi con aislamiento de clientes | Baja | Alto | Diagnóstico lo detecta; usar otra red (hotspot de un celular) |
| Selector de Android 17 con fallas en Samsung | Media | Medio | Camino del permiso `ACCESS_LOCAL_NETWORK` |
| Escáner de QR sin descargar y sin internet en la iglesia | Media | Bajo | Descarga anticipada del módulo; código manual |
| Sin emulador, y Robolectric empieza en la API 24: la 23 no tiene tests automáticos | Media | Medio | Lint `NewApi` contra `minSdk 23`, Robolectric en 24, 26, 30, 34 y 37, y la tablet real en la checklist C |
| Capturas de Roborazzi distintas entre Windows y Linux | Media | Bajo | Fuente propia empaquetada; si persiste, grabarlas en CI |
| SmartScreen al instalar sin firma | Alta | Bajo | Pasos en el README |
| Pérdida de la keystore | Baja | Alto | Backup que hace Joaco |
| Minutos de CI del plan gratuito | Media | Medio | Todo en ubuntu; sin CI para docs; corridas viejas canceladas |

## Lo que solo puede hacer Joaco

- Aceptar los pedidos de UAC y los avisos del firewall de Windows en su PC y en la notebook.
- Emparejar el celular por depuración inalámbrica (Opciones de desarrollador → Depuración inalámbrica → "Vincular dispositivo con código de sincronización") y pasarle al agente IP, puerto y código para `adb pair`.
- Iniciar sesión en `gh` (`gh auth login --web`) si el keyring no tiene la cuenta JoaquimColacilli.
- Guardar en su gestor de contraseñas la keystore y su contraseña.
- En la iglesia: correr `Atril.exe --self-test`, la checklist C con el proyector y la tablet de su papá, instalar el APK en la tablet (permitir apps de origen desconocido) y pasarle al agente los informes de `--self-test` y `--diagnose`.
