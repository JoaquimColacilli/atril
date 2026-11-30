# Arquitectura

## Resumen

Un host y dos clientes en un monorepo, unidos por un contrato versionado (`protocol/v1`).

- **Host de Windows** (`desktop/`, .NET 10): vive en la bandeja del sistema de la notebook que proyecta. Se engancha a PowerPoint por COM, escucha los eventos del show, lee el estado real con un ciclo de reconciliación, genera una vez las imágenes de las diapositivas y las publica por HTTP + SSE en la red local.
- **App de Android** (`android/`, Kotlin + Jetpack Compose): encuentra la notebook (DNS-SD, QR o IP), se empareja con un código, escucha el stream de estado y muestra la diapositiva actual, la siguiente y las notas.
- **Cliente web** (`web/`, TypeScript + Vite + Preact): la misma pantalla para el iPad, servida por el host en `http://<host>:47900/` y agregada al inicio desde Safari (ADR-0012).

No se captura ni se codifica video. Por cada cambio de diapositiva viaja un JSON de alrededor de 1 KB; las imágenes se bajan una vez y quedan en caché.

```mermaid
flowchart LR
    clicker([Clicker del pastor]) -->|teclas| ppt
    subgraph notebook[Notebook Windows 10]
        ppt[PowerPoint] -->|HDMI| proj([Proyector])
        host[Atril host] <-->|COM: eventos + lectura| ppt
    end
    host -->|HTTP + SSE · LAN| app
    host -->|HTTP + SSE · LAN| web
    subgraph tablet[Tablet o celular Android]
        app[Atril]
    end
    subgraph ipad[iPad]
        web[Atril en Safari]
    end
```

La prioridad de todo el diseño es que Atril nunca trabe la proyección. Por eso el proceso corre con prioridad baja, las exportaciones se espacian y ninguna llamada a PowerPoint bloquea la interfaz ni el servidor.

## Host de Windows

### Proyectos (`desktop/`)

| Proyecto | Target | Contenido |
|---|---|---|
| `src/Atril.Core` | `net10.0` | Dominio y contrato: DTOs del protocolo con `JsonSerializerContext`, `IPresentationSource`, `StateStore` (snapshot vigente + revisiones), `ShowSequence` (posición, total y siguiente), emparejamiento (`PairingCode`, `PairingAttemptLimiter`), tokens e ids, `QrPayload`, `IDeviceRegistry`, vista en vivo (`LiveCaptures`, `CaptureSchedule`, `ScreenFeed`) |
| `src/Atril.Server` | `net10.0` | Kestrel con Minimal APIs: endpoints v1, SSE, autenticación por token o cookie, filtro de red privada, chequeo de `Origin`, ProblemDetails, imágenes, cliente web embebido. Multiplataforma |
| `src/Atril.PowerPoint` | `net10.0-windows` | `PowerPointPresentationSource`: actor STA, enganche, eventos (en su STA), reconciliación, ventana del show para la captura, metadatos y notas, `SlideExporter`, `ComScope`, `MessageFilter` |
| `src/Atril.Fakes` | `net10.0` | `DemoPresentationSource`, que lee `demo.json` (título, diapositivas, notas y `aspectRatio` opcional) y sus PNG de `desktop/assets/demo` (16:9) o de la carpeta que se le pase (`desktop/assets/demo-4x3`) |
| `src/Atril.App` | `net10.0-windows` (WinExe, WinForms) | Composición con Generic Host, bandeja, ventanas, ajustes, `Platform/` (DNS-SD, firewall, categoría de red, autoarranque, instancia única, captura de la ventana del show), diagnóstico, Velopack, Serilog |
| `tools/Atril.DemoServer` | `net10.0` (consola) | Servidor + fuente demo sin dependencias de Windows, para desarrollar los clientes y para el e2e en CI. `--web <carpeta>` sirve un build del cliente web y `--demo <carpeta>` cambia el mazo (por ejemplo, el 4:3); la tecla `d` corta los streams abiertos. No se distribuye |
| `tests/Atril.Core.Tests` | `net10.0` | Lógica pura (TDD), contrato contra fixtures, test de arquitectura |
| `tests/Atril.Server.Tests` | `net10.0` | Integración con `WebApplicationFactory` y `FakeTimeProvider` |
| `tests/Atril.PowerPoint.Tests` | `net10.0-windows` | Lógica pura del adaptador + integración con PowerPoint real (`[Trait("Category","PowerPoint")]`, se saltea si no hay PowerPoint) |

Referencias permitidas entre proyectos (las verifica un test con `Assembly.GetReferencedAssemblies()`):

- `Core` no referencia nada del repo.
- `Server`, `PowerPoint` y `Fakes` referencian solo a `Core`.
- `App` referencia a `Core`, `Server`, `PowerPoint` y `Fakes`.
- `DemoServer` referencia a `Core`, `Server` y `Fakes`.
- Nadie referencia a `App` ni a `DemoServer`. `Server` nunca conoce a `PowerPoint`.

Base del repo: `Atril.slnx`, `global.json` (SDK 10.0.x, `rollForward: latestFeature`), `Directory.Build.props` (`Nullable`, `TreatWarningsAsErrors`, `AnalysisLevel` `latest-recommended`, `EnforceCodeStyleInBuild`), `Directory.Packages.props` (Central Package Management).

### Hilos

```mermaid
flowchart TB
    subgraph ui[Hilo UI · STA · WinForms]
        tray[Bandeja y ventanas]
    end
    subgraph sta[Hilo PowerPoint · STA dedicado]
        loop[Loop del actor] --> rec[Reconciliación]
        loop --> exp[Exportación]
    end
    subgraph pool[Thread pool]
        kestrel[Kestrel · endpoints · SSE]
    end
    loop -->|publica snapshot inmutable| store[(StateStore)]
    store --> kestrel
    store --> tray
    kestrel -->|pide prioridad de imagen| loop
```

- **Todo el COM vive en un solo hilo STA** (`ThreadPriority.BelowNormal`). Su loop:
  1. `MsgWaitForMultipleObjectsEx` espera a la vez el evento "hay comandos" y los mensajes de Windows, con un timeout igual al tiempo que falta para la próxima reconciliación.
  2. Si hay mensajes, `PeekMessage`/`TranslateMessage`/`DispatchMessage` hasta vaciar la cola. Así funciona el `IMessageFilter`.
  3. Si hay comandos (prioridad de imagen, regenerar, detener), los ejecuta.
  4. Si venció el timeout, reconcilia.
- Al arrancar el hilo se registra el `IMessageFilter` con `CoRegisterMessageFilter`: `RetryRejectedCall` reintenta cada 150 ms hasta 10 s acumulados y después cancela; el ciclo siguiente vuelve a intentar.
- Ningún otro hilo toca objetos COM: le mandan comandos al actor por un `Channel<T>` y leen snapshots inmutables del `StateStore`. La excepción es la suscripción a eventos (ADR-0011): un STA propio de prioridad normal, con su propia referencia a PowerPoint, que solo avisa al actor.
- La captura de pantalla corre en otro hilo (`BelowNormal`): espera los tiempos, hace el `BitBlt`, calcula la huella, codifica el JPEG y publica el snapshot.
- El proceso corre con `ProcessPriorityClass.BelowNormal` para que PowerPoint gane siempre la CPU.

### Adaptador de PowerPoint

1. **Enganche.** Cada 2 s, si no hay sesión, intenta tomar la instancia abierta del ProgID `PowerPoint.Application` con P/Invoke a `ole32!CLSIDFromProgIDEx` + `oleaut32!GetActiveObject` (`Marshal.GetActiveObject` no existe en .NET moderno). Nunca crea una instancia nueva.
2. **Eventos.** Desde v0.1.1 (ADR-0011) se escuchan `SlideShowNextSlide`, `SlideShowNextClick`, `SlideShowOnNext` y `SlideShowOnPrevious` en un STA propio que no hace otra cosa, así PowerPoint nunca espera a un hilo ocupado. Cada evento hace que el actor relea el estado a los 40 ms y dispare una captura; el estado sigue saliendo de la reconciliación. Se suscribe y se libera junto con el enganche.
3. **Reconciliación (fuente de verdad).** Cada 250 ms con un show abierto y cada 2 s sin show, lee `SlideShowWindows.Count`, `View.State`, `View.Slide.SlideIndex`, `View.CurrentShowPosition` y, si existen, `View.GetClickIndex()`/`View.GetClickCount()`. Arma el snapshot y lo publica solo si cambió. Si hay más de un show abierto, usa el último que empezó. `GetClickIndex` puede devolver valores especiales negativos: se acotan entre 0 y el total.
4. **Metadatos por presentación** (una vez, cacheados por id): `SlideID`, oculta (`SlideShowTransition.Hidden`), notas (placeholder de cuerpo de `NotesPage`), relación de aspecto (`PageSetup`), configuración del show (`RangeType`, `StartingSlide`, `EndingSlide`, show personalizado, `LoopUntilStopped`). `ShowSequence` (en Core, puro) calcula posición, total y siguiente a partir de eso. Las notas de la actual y la siguiente se releen en cada cambio de diapositiva, por si se editaron sin guardar.
5. **Exportación.** `Slide.Export(ruta, "PNG", 1600, alto)` a `%LocalAppData%\AtrilData\cache\slides\<presentationId>\<index>.png`, escribiendo a un temporal y moviendo.
   - Prioridad: actual > siguiente > resto en orden del show > ocultas.
   - Sin show, al abrir una presentación se generan todas en segundo plano, de a una.
   - Mientras PowerPoint exporta no atiende el clicker. Con el show abierto solo se exportan la actual y la siguiente si faltan, nunca en los 700 ms posteriores a un cambio y solo si la última exportación tardó menos de 250 ms; el resto espera a que termine el show.
   - El log registra la duración de cada exportación; `--self-test` y `--diagnose` la informan.
6. **Id de presentación.** `p_` + 16 hex del SHA-256 de (ruta completa o nombre, lista de `SlideID`, `LastWriteTimeUtc` y tamaño del archivo si existe, y un contador de regeneración). Cambia si se guarda una versión nueva o con "Regenerar diapositivas", así la tablet baja las imágenes nuevas aunque las viejas estén en su caché.
7. **Liberación de COM.** Cada pasada usa un `ComScope` que libera con `Marshal.ReleaseComObject` todo objeto intermedio, sin cadenas de dos puntos (`app.SlideShowWindows[1].View` se hace en tres pasos). Entre pasadas solo vive la `Application`. Cerrar PowerPoint con Atril abierto no puede dejar `POWERPNT.EXE` vivo: si al cerrarlo con la X queda invisible y sin presentaciones porque Atril tiene una referencia, Atril la libera y pasa a `notRunning`. Nunca se engancha a una instancia invisible que no abrió él.
8. **Miembros opcionales por late binding.** `GetClickIndex`, `GetClickCount` y cualquier miembro que no exista en todas las versiones se llaman por `IDispatch` (`dynamic` o `GetIDsOfNames` + `Invoke`), nunca por vtable. `DISP_E_UNKNOWNNAME` o `DISP_E_MEMBERNOTFOUND` apagan esa capacidad para la sesión (ej. `clicks: null`).
9. **Ocupado.** Si el `IMessageFilter` cancela (PowerPoint con un diálogo modal, por ejemplo), el estado pasa a `busy` sin perder la última diapositiva; vuelve a `connected` con la próxima lectura exitosa.
10. **Desenganche.** Ante `RPC_E_DISCONNECTED` (0x80010108), `RPC_E_SERVER_DIED` (0x80010007), `RPC_E_SERVER_DIED_DNE` (0x80010012), `CO_E_OBJNOTCONNECTED` (0x800401FD), `RPC_S_SERVER_UNAVAILABLE` (0x800706BA) o `RPC_S_CALL_FAILED` (0x800706BE) se liberan todos los RCW y se vuelve a `notRunning`. Otra `COMException` se registra con su HRESULT, se conserva el último snapshot y se reintenta en la pasada siguiente.
11. **Vista en vivo (ADR-0011).** Cuando cambia la diapositiva, el clic o el estado (o llega un evento), el actor pasa el `HWND` de la ventana del show y su rectángulo en píxeles físicos, recortado a la diapositiva con `ScreenTarget.FitSlide` (tamaño de la ventana y `aspectRatio`, centrado), a `ScreenFeed`, que retiene ese snapshot hasta la primera captura (150 ms) o hasta los 300 ms sin ella, y publica la definitiva cuando la imagen se queda quieta o a los 4 s. Una captura toda negra no se publica. Lo que no cambia de posición (notas, imágenes listas, `busy`) sale enseguida con la captura vigente.
12. **Enganche que no llega.** Office puede registrarse en la ROT recién cuando pierde el foco, y un PowerPoint abierto como administrador no se ve desde un proceso normal. Si `POWERPNT.EXE` corre pero `GetActiveObject` falla, el log y `--diagnose` lo distinguen de "PowerPoint cerrado" y la bandeja lo avisa con el texto de `docs/ux.md`.

### Servidor

- Kestrel con `ListenAnyIP(47900)` (puerto configurable). Límites acotados: 128 conexiones, cuerpo de 4 KB, 10 s para los encabezados y 30 s de keep-alive.
- Endpoints, autenticación y errores según `docs/protocol.md`.
- **SSE** con `TypedResults.ServerSentEvents` y `SseItem<string>` (el JSON se serializa antes con el contexto de source generation):
  - `event: state`, `id` = revisión, `retry: 2000` en el primero;
  - `event: ping` con `data: {}` cada 15 s sin cambios, con un `CancellationTokenSource(TimeSpan, TimeProvider)` para poder testearlo con `FakeTimeProvider`;
  - cada conexión tiene su `Channel` con capacidad 1 y `BoundedChannelFullMode.DropOldest`: un cliente lento solo se pierde estados intermedios.
- **Autenticación:** handler propio que toma el bearer o, si no viene, la cookie `atril_token`, contra el registro de dispositivos (hash SHA-256 del token, `CryptographicOperations.FixedTimeEquals`). `lastSeen` se escribe a disco como mucho una vez por minuto.
- **Orden del pipeline:** filtro de red, chequeo de `Origin` (`POST` y `DELETE` de otro host reciben `403`), archivos estáticos, routing, rate limiter, autenticación y endpoints. Los estáticos van antes del routing para que el fallback de endpoints no los tape.
- **Cliente web:** `ManifestEmbeddedFileProvider` sobre `wwwroot`, que el `.csproj` arma con `web/dist/**` solo si existe `web/dist/index.html` (sin build web, `/` da `404` y el resto anda igual). `/assets/…` con `immutable` por un año; `index.html` y el manifest con `no-cache`; todos con `nosniff` y `X-Frame-Options: DENY`. Tests y DemoServer pueden pasar una carpeta (`WebRoot`). `pack.ps1` falla si falta el build web.
- **Emparejamiento:** contador de fallos por IP en Core (`PairingAttemptLimiter`, 5 cada 5 min, con `TimeProvider`) y, como techo, el rate limiter nativo de ASP.NET Core (30 pedidos por minuto por IP en `/v1/pair`).
- **Filtro de red:** acepta loopback, `10/8`, `172.16/12`, `192.168/16`, `169.254/16`, `fc00::/7` y `fe80::/10`, normalizando antes las IPv4 mapeadas en IPv6. El resto recibe `403`.
- **Errores:** `AddProblemDetails` con tipos `urn:atril:problem:*`.
- **Imágenes:** ruta `/v1/presentations/{presentationId:regex(^p_[a-f0-9]{{16}}$)}/slides/{index:int:min(1)}.png`, `ETag` = hash del archivo, `Cache-Control: private, max-age=31536000, immutable`, `304` con `If-None-Match`. Si todavía no existe, `404` y se le pide al actor prioridad para esa diapositiva.
- **Capturas en vivo:** `/v1/live/{captureId}.jpg` desde memoria (las últimas 10), `ETag` = id de la captura, mismo `Cache-Control`; `404` si ya no está.
- **JSON:** camelCase, nulls escritos (el contrato los exige), enums con `JsonStringEnumMemberName` (ej. `notRunning`) y fechas con un converter propio a `yyyy-MM-ddTHH:mm:ss.fffZ`, para coincidir byte a byte con los fixtures.

### Integración con Windows (`Atril.App/Platform`)

- **DNS-SD:** `DnsServiceConstructInstance` + `DnsServiceRegister` (P/Invoke generado con `Microsoft.Windows.CsWin32` con `allowMarshaling: false`, porque Windows usa el pedido de forma asíncrona y tiene que vivir en memoria nativa hasta desregistrarlo; la arquitectura de CsWin32 sale del RID del publish), instancia = nombre visible, servicio `_atril._tcp.local`, TXT `v=1` e `id=h_…`. Usa el responder mDNS del propio Windows, así que no abre el puerto 5353. Se re-registra ante `NetworkChange.NetworkAddressChanged` (con 2 s de espera para agrupar cambios). Si la API no existe (Windows 10 anterior a 1903) o falla, se anota en el log, la ventana avisa "La búsqueda automática no está disponible en esta notebook: usá el código QR" y todo lo demás sigue igual.
- **Firewall:** regla de entrada `AtrilTablet` para `Atril.exe` y TCP 47900, en todos los perfiles pero solo desde la subred local (`remoteip=localsubnet`, ADR-0008): la iglesia no cambia la categoría de su red. El nombre no puede ser `Atril`: Windows crea sus propias reglas con el nombre del programa la primera vez que escucha. Se consulta sin elevar (`netsh advfirewall firewall show rule name=AtrilTablet`) y, si falta, se crea con un único pedido de elevación (`netsh advfirewall firewall add rule …` con `Verb = "runas"`), precedido por el aviso propio de `docs/ux.md`. Atada al ejecutable, también evita el aviso de Windows.
- **Red:** `Get-NetConnectionProfile` (un `powershell.exe` oculto), cruzado por índice de interfaz con la IP que se anuncia primero, da el nombre de la red para la ventana y la categoría para `--diagnose`; no es un problema de la bandeja. `INetworkListManager` por late binding no sirve porque `GetAdapterId` devuelve un `GUID` que `IDispatch` no transporta. Se revisa al arrancar, al cambiar la red y cada 5 minutos, nunca durante un show.
- **Autoarranque:** `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` apuntando al ejecutable estable que deja Velopack (no a la carpeta versionada), con `--minimized`.
- **Instancia única:** `Mutex` `Local\Atril.Host`. Una segunda instancia avisa a la primera por un `EventWaitHandle` con nombre y se cierra; la primera abre "Conectar un dispositivo".
- **Diagnóstico:** `Atril.exe --diagnose` y el menú "Diagnóstico…" generan `logs\diagnose-<fecha>.txt` con: versión y build de Windows y si es de 32 o 64 bits, versión y bitness de PowerPoint, versión de .NET, adaptadores e IPs, categoría de red, estado de la regla de firewall, resultado de DNS-SD, puerto libre u ocupado, duración de exportar una diapositiva (si hay una presentación abierta) y un `GET /v1/health` contra cada IP propia.
- **Autoprueba:** `Atril.exe --self-test` corre en su propio proceso (no toma el `Mutex` de instancia única ni levanta el servidor) y usa el mismo actor STA del adaptador contra una presentación temporal armada por COM. Pasos, códigos de salida e informe en `docs/testing.md`.
- **Velopack:** `VelopackApp.Build()` es la primera línea de `Main`; hooks de primera ejecución y desinstalación (borra `AtrilData`); actualizador apagado mientras el repo sea privado (ADR-0007).
- **Release del MVP:** `tools/release.ps1` (en la raíz) usa `desktop/tools/pack.ps1` y el build firmado de Android, y publica con `gh release create` (ADR-0007).

### Datos en disco

| Ruta | Contenido |
|---|---|
| `%LocalAppData%\AtrilData\settings.json` | `hostId`, nombre visible, puerto, ancho de exportación, autoarranque |
| `%LocalAppData%\AtrilData\devices.json` | Dispositivos vinculados (id, nombre, hash del token, alta, último uso) |
| `%LocalAppData%\AtrilData\cache\slides\` | PNG por presentación; se conservan las últimas 10 presentaciones o 1 GB |
| `%LocalAppData%\AtrilData\logs\` | Log rotativo diario (7 días) e informes de diagnóstico y de autoprueba |

Fuera de la carpeta que administra Velopack, para que una actualización no borre datos. Escrituras de JSON atómicas (temporal + `File.Move` con reemplazo).

### Dependencias del host

| Proyecto | Paquetes |
|---|---|
| Core | ninguno |
| Server | framework ASP.NET Core, `Microsoft.Extensions.FileProviders.Embedded` (ADR-0012) |
| PowerPoint | `Microsoft.Office.Interop.PowerPoint` (embebida), `Microsoft.Windows.CsWin32`, framework ASP.NET Core (solo por `ILogger`) |
| App | `QRCoder` (`PngByteQRCode`), `Velopack`, `Serilog.Extensions.Hosting`, `Serilog.Sinks.File`, `Microsoft.Windows.CsWin32`; System.Drawing para el JPEG de las capturas, del framework de escritorio que ya trae WinForms (ADR-0011) |
| DemoServer | `QRCoder` (`AsciiQRCode`) |
| Tests | `xunit.v3.mtp-off` (xUnit v3 sin Microsoft.Testing.Platform, para correr con VSTest y `--filter`), `xunit.runner.visualstudio`, `Microsoft.NET.Test.Sdk`, `Microsoft.AspNetCore.Mvc.Testing`, `Microsoft.Extensions.TimeProvider.Testing`, `Shouldly` |
| Herramientas | `vpk` (herramienta local de .NET) |

Nada más sin ADR. FluentAssertions queda afuera (licencia comercial desde la v8). La interop de PowerPoint no trae `office.dll`: los miembros con tipos de Office (`MsoTriState`) se llaman por late binding.

## App de Android

### Módulos (`android/`)

```mermaid
flowchart TB
    app[:app] --> fconnect[:feature:connect]
    app --> flive[:feature:live]
    app --> fsettings[:feature:settings]
    fconnect --> data[:core:data]
    flive --> data
    fsettings --> data
    fconnect --> ds[:core:designsystem]
    flive --> ds
    fsettings --> ds
    data --> network[:core:network]
    data --> discovery[:core:discovery]
    network --> model[:core:model]
    discovery --> model
    data --> model
```

| Módulo | Contenido |
|---|---|
| `:core:model` | Modelos del protocolo (`kotlinx.serialization`, `ignoreUnknownKeys = true`) y de dominio |
| `:core:network` | `AtrilApi` (OkHttp 5), `StateStream` (okhttp-sse → `Flow<StreamEvent>`), interceptores, backoff con jitter, binding a la `Network` Wi-Fi |
| `:core:discovery` | `HostDiscovery` según versión de Android, `MulticastLock` cuando corresponde, parser del QR |
| `:core:data` | `PairedHostRepository` y `SettingsRepository` (DataStore), `SessionRepository` (`StateFlow<SessionState>`), reloj del host |
| `:core:designsystem` | Tema, tipografía (Atkinson Hyperlegible Next empaquetada), tokens de `docs/ux.md`, componentes |
| `:core:testing` | Fakes, dispatchers de test y lector de fixtures (usa `protocol/v1/fixtures` como recursos de test, sin copiarlos) |
| `:feature:connect` | Bienvenida, búsqueda, QR, código, permisos |
| `:feature:live` | Vista "En vivo" adaptable |
| `:feature:settings` | Tamaño de texto, mostrar siguiente/notas, orientación, alto contraste, desvincular, acerca de, modo diagnóstico |

Un `feature` nunca depende de otro `feature`. Build: AGP 9 estable con Kotlin integrado, Gradle 9, JDK 21, version catalog (`gradle/libs.versions.toml`), convention plugins en `build-logic/`. `minSdk 24` (ADR-0010), `targetSdk 37` y `compileSdk` 37.2 (Compose 1.13 exige 37.1 o superior).

Dependencias: Compose BOM, Material 3 (1.5+), `material3-adaptive`, Navigation 3 (con `lifecycle-viewmodel-navigation3`), Lifecycle, Activity Compose, Core KTX y `core-splashscreen`, Hilt + KSP (con `hilt-lifecycle-viewmodel-compose`), `kotlinx-serialization-json`, coroutines, OkHttp 5 + `okhttp-sse`, Coil 3 + `coil-network-okhttp`, DataStore, `play-services-code-scanner`. Tests: JUnit 4, Robolectric, Roborazzi (con `roborazzi-compose` y `roborazzi-junit-rule`), Turbine, `mockwebserver3`, `kotlinx-coroutines-test`, Compose UI Test. Formato: Spotless + ktlint. Nada más sin ADR. Las fechas usan `kotlin.time.Instant`: `java.time` no existe antes de la API 26.

### Red

- Tres clientes OkHttp que comparten pool y dispatcher: API (conexión 3 s, lectura 10 s), SSE (lectura 35 s: si en 35 s no llega ni un byte, la conexión se da por muerta) e imágenes (para Coil).
- Los tres usan el `socketFactory` de la `Network` Wi-Fi por la que se resolvió el host, para no salir por datos móviles cuando el Wi-Fi de la iglesia no tiene internet.
- Cuando el Wi-Fi vuelve, Android crea una `Network` nueva y los clientes atados a la vieja fallan para siempre. Un `NetworkCallback` sigue la `Network` Wi-Fi vigente: si cambia, los clientes se reconstruyen sobre la nueva y el backoff de reconexión vuelve a empezar.
- Interceptores: `Authorization`, `X-Atril-Protocol: 1`, y uno que rechaza destinos que no sean IP privada o link-local.
- `network_security_config` con tráfico en claro permitido en `base-config` (no se pueden declarar rangos de IP), justificado en ADR-0008.
- Coil 3 con caché de disco cuya clave es `hostId + ruta`, no la URL con IP, así sobrevive a cambios de DHCP. Precarga la siguiente (el snapshot no trae la que viene después).

### Descubrimiento

| Android | Camino |
|---|---|
| 17+ (API 37) | Selector del sistema con `DiscoveryRequest` + `FLAG_SHOW_PICKER` (no pide permiso). El host elegido queda marcado como aprobado y la app no pide `ACCESS_LOCAL_NETWORK` para él. Volver a encontrarlo si cambia la IP (`FLAG_USER_APPROVED_ONLY` y `checkPermissionForService`) queda para después del MVP |
| 14 a 16 | `discoverServices` + `registerServiceInfoCallback` |
| 6 a 13 | `discoverServices` + `resolveService` encolado (una resolución por vez), `MulticastLock` si las T-extensions son menores a 7 |
| Todas | QR o IP manual; en Android 17 ese camino pide `ACCESS_LOCAL_NETWORK` con la pantalla previa de `docs/ux.md` |

Las firmas exactas se toman de la documentación oficial al compilar contra API 37, no de memoria. Lo que se guarda del host es su `host.id`; la IP es un atajo que se vuelve a resolver si falla.

### Estado y ciclo de vida

- Modos de vista: `ViewModes.kt` (reductor puro, igual al de web), `ViewModeControls.kt` (selector y ampliado) y `SettingsStore` (`view_panel` y `view_size` en DataStore). El estado vive en `LiveViewModel`, que arranca con lo guardado y guarda cada cambio salvo el ampliado. El contenido de cada panel es un `movableContentOf`, así pasa al ampliado y vuelve sin recargar la imagen. El ampliado tapa la pantalla normal, que no recibe toques ni queda en la accesibilidad; mientras dura, `LiveControls` no escucha la pulsación larga. Los anchos mínimos y el alto de los encabezados salen de medir los textos (`rememberPaneHeaderSizes`).
- Layout de la tablet: `SlideLayout.kt` (función pura, la misma que `web/src/layout.ts`) da los rectángulos de marcos, contador con SIGUE y zoom, y NOTAS; `LiveScreen` los anima con `animateRectAsState`. El alto del contador se mide. Si una diapositiva quedaría de menos de 80 dp, se usa el diseño del teléfono, que scrollea.
- Zoom: `ZoomState.kt` (reductor puro, igual a `web/src/zoom.ts`) en un `remember` de la pantalla, que no se guarda; `ZoomControls.kt` dibuja lupas, nivel y joystick (repite al mantener con el `InteractionSource` del botón). La imagen del panel marcado se escala con `graphicsLayer`, recortada por el marco.
- UDF: `SessionRepository` es una máquina de estados (`Idle → Resolving → Connecting → Live ⇄ Reconnecting`, y los terminales `Unauthorized` e `Incompatible`) que combina host vinculado, conectividad y stream. Cada ViewModel la mapea a un `UiState` sellado.
- El flujo se comparte con `SharingStarted.WhileSubscribed(5_000)`: una rotación no reconecta; pasar a segundo plano sí corta el stream.
- Reloj del host: offset = mediana de (`hostTime` − hora local de recepción) de los últimos 10 snapshots. El cronómetro usa `startedAt` corregido con ese offset.
- Deep link `atril://pair` (intent filter): si se escanea el QR con la cámara del sistema, abre la app con todo cargado.
- Escáner de Google detrás de `QrScanner` (`QrScanners.factory`, reemplazable en tests), creado con la `Activity`: antes de abrirlo, `ModuleInstallClient` comprueba el módulo y, si falta, pide la descarga. Cada resultado (`Scanned`, `Cancelled`, `Unavailable`, `Failed`) termina en un mensaje o en el ingreso manual, nunca en un cierre. R8 conserva el constructor de los `ComponentRegistrar` de ML Kit (`proguard-rules.pro`): sin eso el APK de release se cerraba al escanear.
- Cierres inesperados: `CrashLog` guarda la traza en `filesDir/crash.txt` y en el arranque siguiente la app muestra un aviso discreto con "Copiar informe".
- Pantalla siempre encendida mientras se ve "En vivo" o "Esperando", edge-to-edge y modo inmersivo.

## Cliente web

`web/`, con Vite y TypeScript estricto; el build (`web/dist`, unos 32 KB de JS) lo embebe el host. Decisiones y límites en ADR-0012.

| Archivo | Contenido |
|---|---|
| `src/protocol.ts` | Tipos del contrato |
| `src/live.ts` | `LiveReducer`: snapshot y conexión → pantalla (lógica pura, como los `UiState` de Android) |
| `src/stream.ts` | `LiveStream`: `EventSource`, backoff del protocolo, muerto a los 35 s sin bytes, inestable a los 20 s, reconexión al volver a primer plano y prueba con `GET /v1/state` para distinguir desvinculado de sin red. Marca el primer estado de cada conexión |
| `src/clock.ts` | `HostClock`: diferencia de reloj con la mediana de los últimos 10 snapshots, sin el primero de cada conexión (como `HostClock` de Android) |
| `src/api.ts` | Emparejamiento (se rinde a los 10 s), prueba de estado y desvincular |
| `src/device.ts` | Si es un iPad (también con iPadOS en modo escritorio), para registrarse como "iPad" o "Navegador" |
| `src/qr.ts` | Lectura de `?code` y `?name`, y salto al nombre `.local` si resuelve |
| `src/storage.ts` | `localStorage`: id del dispositivo, host vinculado, modo de vista y pasos ya vistos; `sessionStorage`: la versión por la que ya recargó |
| `src/view.ts` | Reductor de los modos de vista: panel y modo (50/50, 70/30, ampliado), con el modo anterior para "Salir", pesos de cada panel, marca y qué se guarda (ux.md) |
| `src/layout.ts` | Cálculo del layout (función pura): dónde van los dos marcos, el contador con SIGUE y el zoom, y NOTAS, para que todo entre sin scroll; si con la ventana una diapositiva quedara de menos de 80, calcula un alto mayor y la vista scrollea adentro (`fitLayout`) |
| `src/zoom.ts` | Reductor del zoom: niveles, movimiento con tope en los bordes, vuelta arriba al cambiar de diapositiva y la transformación CSS |
| `src/update.ts` | Recarga cuando, al reconectar, `GET /v1/hello` trae otra versión del host que la del build (una vez por versión) |
| `src/strings.ts` | Todos los textos de la UI |
| `src/ui/` | `App` (qué pantalla va), `Install`, `Pair`, `Live` (mide el área, el contador y los encabezados, y posiciona todo con `layout.ts`), `Zoom` (lupas, nivel y joystick que repite al mantener), `ViewModes` (selector de cada panel y barra del ampliado) y piezas comunes. El ampliado es el mismo panel con `position: fixed`, así no se recargan las imágenes; su barra va adentro del panel y la caja de la diapositiva se mide con `getBoundingClientRect`. Lo tapado lleva `aria-hidden` |
| `src/styles.css`, `src/fonts/` | Tokens de ux.md, `100dvh`, zonas seguras y Atkinson Hyperlegible Next en woff2 |
| `public/` | Manifest e íconos (`apple-touch-icon` incluido) |
| `tests/`, `e2e/` | Vitest y Playwright (testing.md) |

Dependencias: solo `preact` en runtime; las de desarrollo están en ADR-0012. Nada más sin ADR.

## Secuencias

### Emparejamiento

```mermaid
sequenceDiagram
    participant U as Joaco
    participant A as App Android
    participant H as Host
    U->>H: abre "Conectar un dispositivo"
    H-->>U: QR + código 482 913 (10 min)
    U->>A: escanea el QR (o elige la notebook y escribe el código)
    A->>H: GET /v1/hello
    H-->>A: protocol 1, host id y nombre
    A->>H: POST /v1/pair {code, device}
    H-->>A: 200 {token}
    A->>A: guarda host + token (DataStore)
    A->>H: GET /v1/events (Bearer)
    H-->>A: event: state (snapshot vigente)
```

### Cambio de diapositiva

```mermaid
sequenceDiagram
    participant C as Clicker
    participant P as PowerPoint
    participant S as Actor STA
    participant K as Kestrel
    participant A as App Android
    C->>P: Av Pág
    S->>P: reconciliación cada 250 ms (lee el estado real)
    S->>K: snapshot revision 43
    K-->>A: event: state (≈ 1 KB)
    A->>A: muestra la imagen cacheada y precarga la siguiente
```

### Corte y vuelta del Wi-Fi

```mermaid
sequenceDiagram
    participant A as App Android
    participant H as Host
    A--xH: 35 s sin bytes o red perdida
    A->>A: última diapositiva atenuada + "Reconectando…"
    loop backoff 0,5 → 5 s con jitter
        A->>H: GET /v1/events
    end
    H-->>A: event: state (vigente)
    A->>A: vuelve a "En vivo"
```

## Modos de falla

| Falla | Comportamiento |
|---|---|
| PowerPoint cerrado | `powerPoint: notRunning`; la app muestra "Esperando PowerPoint en la notebook" |
| PowerPoint con un diálogo abierto | `busy`; la app mantiene la última diapositiva |
| Cambio de diapositiva | La reconciliación lo ve en ≤ 250 ms (no hay eventos en el MVP) |
| PowerPoint abierto pero fuera de la ROT o como administrador | El log y `--diagnose` lo distinguen y la bandeja lo avisa |
| Imagen no generada | `image: null`; la app muestra el esqueleto con el número y las notas |
| Host reiniciado | Nueva sesión; la app reemplaza el estado al ver una `revision` menor |
| Token revocado | `401`; la app vuelve a la pantalla de conexión |
| Multicast bloqueado o DNS-SD no disponible | QR o IP manual |
| Red marcada como Pública en Windows | Funciona igual: la regla vale en todos los perfiles para la subred local; la categoría queda en `--diagnose` |
| Antivirus con firewall propio | El diagnóstico lo detecta (`/v1/health` local responde, desde la tablet no); el doc de pruebas explica cómo abrir el puerto |
| Wi-Fi con aislamiento de clientes | Ningún dispositivo llega al host; el diagnóstico de la app lo distingue de "host apagado" y sugiere usar otra red (por ejemplo, el hotspot de un celular) |
