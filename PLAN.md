# Plan de Atril v1

## Objetivo

Que quien predica vea en una tablet Android apoyada en el atril, sin darse vuelta, la diapositiva que PowerPoint está proyectando, la que sigue y sus notas. El host es una notebook vieja con Windows 10 y la proyección no se puede ver afectada.

## Alcance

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
- **Red:** el Wi-Fi de la iglesia puede no tener internet y puede aislar clientes.
- **Dispositivos:** la tablet del pastor tiene una versión de Android desconocida (por eso `minSdk 23`). Celular de prueba: Galaxy S25 Ultra con Android 17.
- **Costo:** nada pago.
- **Prioridad:** ante cualquier conflicto, gana la proyección (ver el resumen de `docs/architecture.md`).

## Presupuestos

Se miden, no se suponen. Cómo medir cada uno: `docs/testing.md`.

| Métrica | Objetivo |
|---|---|
| CPU del host sin show | < 0,5 % promedio en 60 s |
| CPU del host con show (un cambio cada 5 s) | < 2 % promedio, sin picos > 15 % |
| RAM del host | < 90 MB de working set privado |
| Latencia clic → tablet, misma red | < 300 ms p95 |
| Primera generación de 30 diapositivas en la notebook | < 60 s |
| Arranque en frío de la app hasta la última diapositiva vista | < 2 s |
| Reconexión tras volver el Wi-Fi | < 5 s |
| Tamaño del APK | < 12 MB |

## Estado de las fases

El agente actualiza esta tabla en el PR de cada fase.

| Fase | Rama | Estado |
|---|---|---|
| 0 | `feature/fase-0-preparacion` | pendiente |
| 1 | `feature/fase-1-esqueleto-contrato-ci` | pendiente |
| 2 | `feature/fase-2-host-servidor-demo` | pendiente |
| 3 | `feature/fase-3-adaptador-powerpoint` | pendiente |
| 4 | `feature/fase-4-bandeja-instalador` | pendiente |
| 5 | `feature/fase-5-android-datos-red` | pendiente |
| 6 | `feature/fase-6-android-interfaz` | pendiente |
| 7 | `feature/fase-7-punta-a-punta` | pendiente |
| 8 | `feature/fase-8-release` | pendiente |

## Fases

Cada fase es una rama y un PR. Está terminada cuando cumple su DoD, el CI está verde y el PR quedó mergeado.

### Fase 0 — Preparación y revisión del diseño

- Informe de entorno: Windows, .NET SDK, JDK, Android SDK y emulador, Python, `gh` (cuenta activa), identidad de git y PowerPoint (si está, versión y bitness).
- Instalar lo que falte (winget, Android Studio o sdkmanager). Lo que necesite a Joaco se le pide.
- Skills disponibles y las que se instalaron (ver `CLAUDE.md`).
- Revisión del diseño con `/plan-eng-review` y `/plan-design-review` sobre este plan y `docs/`. Los hallazgos aceptados se aplican a los docs (con ADR si cambian una decisión) y los rechazados se justifican en el PR.
- **DoD:** PR solo de docs mergeado, con el informe completo en el cuerpo.

### Fase 1 — Esqueleto, contrato y CI

- `desktop/`: `Atril.slnx`, `global.json`, `Directory.Build.props`, `Directory.Packages.props`, proyectos y tests con las referencias de `docs/architecture.md` y `EnableWindowsTargeting` para compilar todo en Linux; test de arquitectura.
- DTOs del protocolo en Core y test de contrato: cada fixture se deserializa, se vuelve a serializar y queda igual (`JsonNode.DeepEquals`).
- `android/`: wrapper de Gradle, version catalog, `build-logic` con convention plugins, módulos vacíos, Spotless. `:core:model` con los modelos y el mismo test de contrato, que usa `protocol/v1/fixtures` como recursos de test sin copiarlos.
- `.github/workflows/ci.yml` en `pull_request` y `workflow_dispatch`, sin correr para cambios solo de docs, con `concurrency` que cancela corridas viejas y caché de NuGet y Gradle:
  - `protocol` (ubuntu): `python protocol/validate.py`;
  - `desktop` (ubuntu): build de toda la solución + tests de Core y Server;
  - `android` (ubuntu): `spotlessCheck`, `lintDebug`, `testDebugUnitTest`, `verifyRoborazziDebug`, `assembleDebug`.
- Windows solo se usa en el workflow de release, para no gastar minutos de CI del plan gratuito (los runners de Windows cuentan doble).
- **DoD:** CI verde; `dotnet test` y `gradlew test` verdes en local.

### Fase 2 — Host: núcleo, servidor y modo demo

- Core: `StateStore` (revisiones, agrupado de 30 ms), `ShowSequence`, `PairingCode`, `PairingAttemptLimiter`, tokens, ids, `QrPayload`, registro de dispositivos en JSON con escritura atómica.
- Server: todo `docs/protocol.md` (endpoints, SSE con `state` y `ping`, auth, filtro de red, ProblemDetails, imágenes con ETag, `304` e `immutable`).
- Fakes: `DemoPresentationSource` sobre `desktop/assets/demo/demo.json`.
- `tools/Atril.DemoServer`: imprime IPs, código y un QR en texto (`AsciiQRCode`), acepta `--pairing-code` y `--auto-advance`, y con teclas en la consola pasa de diapositiva (`n`, `p`), pone negro o blanco (`b`, `w`), termina (`e`) y sale (`q`).
- `Atril.App` mínima: Generic Host + servidor + DNS-SD + `--demo`, ícono de bandeja con "Salir".
- **DoD:** escenarios de servidor de `docs/testing.md` verdes; `curl -N` contra el DemoServer muestra `state` y `ping`; `DnsServiceRegister` informa registro exitoso en el log.

### Fase 3 — Adaptador de PowerPoint

- Primero el spike de eventos (ver `docs/architecture.md`) y un ADR con el camino elegido.
- Actor STA con su loop, `IMessageFilter`, enganche, reconciliación, metadatos y notas, exportación con prioridad, `ComScope`, late binding, `busy` y desenganche.
- Tests de integración que arman su propia presentación por COM y cubren los escenarios de `docs/testing.md`.
- Si la PC de Joaco no tiene PowerPoint: tests escritos y marcados, y la verificación pasa a la checklist de la notebook (se aclara en el PR).
- **DoD:** escenarios verdes con PowerPoint real (o pendientes documentados); cerrar PowerPoint no deja `POWERPNT.EXE` vivo; CPU del actor medida en reposo.

### Fase 4 — App de bandeja, diagnóstico e instalador

- Bandeja con íconos por estado y menú; ventana "Conectar un dispositivo" (QR con `PngByteQRCode`, código con vencimiento y "Renovar", red, progreso de imágenes, dispositivos vinculados con "Desvincular"); ajustes; primer arranque (firewall y red pública); instancia única; autoarranque; logs; `--diagnose`.
- Velopack: hooks y `vpk pack` local (Setup.exe y portable).
- Medición de CPU y RAM en la PC de Joaco con el modo demo y, si hay, con PowerPoint.
- **DoD:** en la PC de Joaco: instalar con el Setup.exe, arrancar, emparejar con `curl.exe`, verificar la clave de autoarranque y lanzar ese mismo comando a mano, desinstalar y comprobar que se borró `AtrilData`.

### Fase 5 — Android: datos, red y descubrimiento

- `:core:model`, `:core:network`, `:core:discovery` y `:core:data` según `docs/architecture.md`, con deep link `atril://pair`.
- Tests JVM con `mockwebserver3` y Turbine, más contrato.
- Pantallas provisorias (sin diseño final) para probar contra el DemoServer.
- **DoD:** tests verdes; en el emulador (por `10.0.2.2`) y en el celular de Joaco, la app se empareja con el DemoServer y sigue los cambios.

### Fase 6 — Android: interfaz

- `/impeccable shape` sobre `docs/ux.md` antes de codear; lo que cambie se actualiza en el doc.
- `:core:designsystem` (tokens, Atkinson Hyperlegible Next en `res/font` con su `OFL.txt`, componentes), `:feature:connect`, `:feature:live`, `:feature:settings`, íconos (adaptable y monocromo) y splash.
- Roborazzi con la matriz de `docs/testing.md`.
- `/impeccable critique` y `audit` sobre las capturas; `harden` y `polish` al final.
- **DoD:** matriz de capturas completa; test que verifica el contraste de los tokens; checks de accesibilidad automáticos (`enableAccessibilityChecks`) en los tests de UI.

### Fase 7 — Punta a punta y endurecimiento

- `.github/workflows/e2e.yml` (manual): DemoServer + emulador API 37 en ubuntu con KVM y un test instrumentado que se empareja por deep link y ve tres cambios.
- Checklists A y B de `docs/testing.md`, con resultados en el PR.
- `/cso` sobre el repo.
- Medición de latencia, arranque en frío y reconexión con el modo diagnóstico de la app.
- **DoD:** checklists A y B pasadas; hallazgos de `/cso` resueltos o justificados; presupuestos medidos dentro del objetivo.

### Fase 8 — Release v0.1.0

- `.github/workflows/release.yml` por tag `v*`: publicación `win-x64` y `win-x86` con `vpk pack`, APK firmado, `SHA256SUMS.txt` y `gh release create --generate-notes`.
- Keystore y secretos (ADR-0007), versión desde el tag.
- Tag `v0.1.0` y verificación de la instalación desde los assets en la PC y en el celular.
- README con instrucciones de instalación definitivas.
- **DoD:** release publicado y probado. La checklist C (iglesia) la hace Joaco; lo que salga va a v0.1.1.

## Riesgos

| Riesgo | Prob. | Impacto | Mitigación |
|---|---|---|---|
| Los eventos COM no llegan en .NET 10 con tipos embebidos | Media | Medio | Spike al inicio de la fase 3; sink propio; reconciliación a 250 ms |
| PowerPoint de la notebook viejo o sin algunos miembros | Media | Bajo | Late binding y capacidades por sesión |
| Windows de la notebook anterior a 1903 | Baja | Bajo | Sin DNS-SD; QR o IP |
| Windows de 32 bits en la notebook | Media | Alto | Build `win-x86` en cada release |
| Exportar diapositivas traba la proyección | Media | Alto | Prioridad baja, nada en los 700 ms posteriores a un cambio, pre-generación al abrir |
| Red marcada como Pública o antivirus con firewall propio | Media | Alto | Aviso en el primer arranque y diagnóstico |
| Wi-Fi con aislamiento de clientes | Baja | Alto | Diagnóstico lo detecta; usar otra red (hotspot de un celular) |
| Selector de Android 17 con fallas en Samsung | Media | Medio | Camino del permiso `ACCESS_LOCAL_NETWORK` |
| Escáner de QR sin descargar y sin internet en la iglesia | Media | Bajo | Descarga anticipada del módulo; código manual |
| Capturas de Roborazzi distintas entre Windows y Linux | Media | Bajo | Fuente propia empaquetada; si persiste, grabarlas en CI |
| SmartScreen al instalar sin firma | Alta | Bajo | Pasos en el README |
| Pérdida de la keystore | Baja | Alto | Backup que hace Joaco |
| Minutos de CI del plan gratuito | Media | Medio | Todo en ubuntu salvo el release; sin CI para docs; corridas viejas canceladas |

## Lo que solo puede hacer Joaco

- Aceptar los pedidos de UAC (firewall, instaladores) en su PC y en la notebook.
- Habilitar "Plataforma del hipervisor de Windows" si el emulador no arranca (requiere admin y reinicio).
- Activar opciones de desarrollador y depuración inalámbrica en el celular y emparejarlo con `adb pair`.
- Iniciar sesión en `gh` (`gh auth login --web`) si el keyring no tiene la cuenta JoaquimColacilli.
- Guardar en su gestor de contraseñas la keystore y su contraseña.
- Probar en la notebook de la iglesia con el proyector y la tablet de su papá (checklist C) y pasarle al agente el informe de `--diagnose`.
- Instalar el APK en la tablet (permitir apps de origen desconocido).
