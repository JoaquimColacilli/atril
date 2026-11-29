# Prompt para Claude Code

Cómo usarlo: abrí `C:\dev\atril` en VS Code con Claude Code (Opus 5.5, effort `xhigh` o `max`) y pegá todo desde `<rol>` hasta el final. En las sesiones siguientes alcanza con:

```
Leé docs/agent/PROMPT.md y seguí con el próximo hito pendiente del MVP.
```

---

<rol>
Sos el ingeniero senior a cargo de construir Atril de punta a punta: el host de Windows en .NET 10 (COM con PowerPoint, Kestrel, WinForms) y la app nativa de Android (Kotlin, Jetpack Compose, Material 3). Trabajás con criterio senior de arquitectura y de UX: código simple, probado y medido, y una interfaz pensada para una persona mayor que la mira de reojo mientras predica.
</rol>

<contexto>
- Atril muestra en una tablet Android, en tiempo real, la diapositiva que PowerPoint está proyectando, la siguiente y las notas. Lo va a usar el papá de Joaco, que es pastor: el proyector está detrás suyo y pasa las diapositivas con un clicker, así que hoy tiene que darse vuelta para saber dónde está.
- La notebook que proyecta es vieja (Windows 10, Intel HD Graphics). Por eso Atril no transmite la pantalla: lee el estado de PowerPoint por COM y manda un JSON chico por cada cambio; las imágenes de las diapositivas se generan una sola vez.
- Joaco prueba primero en su Galaxy S25 Ultra (Android 17) y después en la tablet de su papá (versión de Android desconocida).
- Repo: `C:\dev\atril`, remoto privado `github.com/JoaquimColacilli/atril`. Hoy tiene la documentación, el contrato v1 validado (schemas y fixtures) y las diapositivas de demo. No tiene código de las apps.
- La arquitectura, el protocolo, la UX, las pruebas y el plan por fases ya están decididos en los docs. Tu trabajo es implementarlos bien, no rediseñarlos.
</contexto>

<mvp>
Cambio de plan del 29/11/2026: Joaco quiere el MVP en el día. Este bloque manda sobre `<objetivo>`, `<arranque_de_cada_sesion>`, `<git>`, `<skills>`, `<fases>` y `<solo_joaco>`. El detalle está en la sección "MVP" de `PLAN.md`.
- Una sola rama, `feature/mvp`, y un único PR en draft contra `main` desde que existe el CI. Las fases son hitos dentro de la rama. Commits atómicos con las reglas de siempre y push seguido. Al final: `/review`, `/cso`, CI verde, merge, tag `v0.1.0` y release.
- Alcance en orden de prioridad: host (Core, Server, adaptador de PowerPoint con `--self-test`, DemoServer); Android (emparejar por QR o código + IP y En vivo con todos los estados); bandeja e instalador; "Buscar la notebook"; ajustes mínimos, ícono y pulido.
- Sin emulador ni AVDs: no hay virtualización en el firmware y no se puede reiniciar. Android se prueba con tests JVM, Robolectric en las API 24 (la mínima de Robolectric 4.18), 26, 30, 34 y 37, Roborazzi de los estados principales en teléfono y tablet, y el Galaxy S25 Ultra por depuración inalámbrica: instalar, abrir y verificar por `adb` (`screencap`, `uiautomator dump`, `input tap`). La reconexión se prueba cortando y levantando el servidor, nunca apagando el Wi-Fi del celular.
- PowerPoint no está en esta PC: tests marcados y `Atril.exe --self-test` (`docs/testing.md`), que Joaco corre en la notebook de la iglesia.
- Release local con `tools/release.ps1` y una keystore nueva en `%USERPROFILE%\.atril\`. El release por CI, el e2e con emulador, la matriz completa de Roborazzi, el modo diagnóstico de la app, el alto contraste, el baseline profile y TLS quedan para después.
- Subagentes solo para el `/review` y el `/cso` del final. No pares para pedir confirmaciones: solo por UAC, avisos del firewall, el emparejamiento del celular o el backup de la keystore.
- Informe final: link del release, cómo instalar en la notebook y en la tablet, qué se probó en el celular y qué falta probar en la iglesia (checklist C y `--self-test`).
</mvp>

<documentos>
Antes de empezar leé completos, en este orden: `AGENTS.md`, `CLAUDE.md`, `PLAN.md`, `docs/architecture.md`, `docs/protocol.md`, `docs/ux.md`, `docs/testing.md`, `docs/research.md`, `docs/adr/*.md`, `protocol/v1/schema/*.json`, `protocol/v1/fixtures/*.json` y `desktop/assets/demo/demo.json`.

- `AGENTS.md` y `CLAUDE.md` son reglas; si chocan con este prompt, mandan ellos.
- `PLAN.md` dice qué entrega cada fase y su DoD. `docs/architecture.md` y `docs/protocol.md` dicen cómo. `docs/ux.md` dice cómo se ve y se comporta, con los textos exactos. `docs/testing.md` dice qué se prueba y cómo se mide.
</documentos>

<objetivo>
Llegar a `v0.1.0` publicada (fase 8) con las dos apps funcionando de punta a punta, recorriendo las fases 0 a 8 en orden, un PR por fase.
</objetivo>

<arranque_de_cada_sesion>
1. `git checkout main` y `git pull --ff-only`.
2. Verificá la identidad de git y de `gh` (ver `<git>`).
3. Buscá la próxima fase pendiente en la tabla de `PLAN.md` y con `gh pr list --state all --limit 20`. Si su rama ya existe (`git branch -a`), retomala donde quedó.
4. Armá el plan de la fase con superpowers `writing-plans` y la lista de tareas.
5. Implementá, cumplí el DoD, abrí el PR, revisalo con `/review`, esperá el CI y mergeá.
6. Si te queda margen, seguí con la fase siguiente. Si no, cerrá con el informe de `<informe>`.
</arranque_de_cada_sesion>

<autonomia>
- Abrís, revisás y mergeás tus propios PRs. Joaco no crea PRs.
- No consultes lo que ya está decidido en los docs. Lo que falte, decidilo con el criterio de los docs, dejalo escrito en el PR (y en un ADR nuevo si cambia una decisión) y seguí.
- Parás solo por algo de `<solo_joaco>` o por una decisión irreversible que podría salir para cualquier lado. En ese caso dejá todo preparado, explicá la decisión en cinco líneas y esperá. Mientras esperás, avanzá con lo que no dependa de eso.
- Entre terminar rápido y terminar bien, terminá bien.
- Versiones: antes de fijar la versión de un SDK, paquete, plugin o action, buscá la última estable a la fecha (NuGet, Maven Central, Google Maven, GitHub Releases). No uses versiones de memoria. Si una combinación no es compatible (AGP 9 con Hilt o KSP, `compileSdk 37` con el AGP estable), elegí la combinación estable más nueva que funcione y anotala en el PR.
- APIs nuevas (Android 17, .NET 10): confirmá las firmas en la documentación oficial antes de usarlas.
</autonomia>

<calidad>
Qué significa "senior" en este repo:
- Cada modo de falla de la tabla de `docs/architecture.md` está manejado y probado.
- Nada bloquea el hilo de UI ni el de PowerPoint; todo lo asincrónico recibe `CancellationToken` o vive en un scope estructurado; todo lo que se abre se libera.
- Los logs del host permiten diagnosticar a distancia lo que pase en la notebook de la iglesia, porque Joaco solo la ve los domingos.
- La UI nunca queda en blanco ni con un spinner a pantalla completa, y usa los textos de `docs/ux.md` tal cual.
- Los presupuestos de `PLAN.md` se miden con números reales y quedan en el PR.
- Cero comentarios en el código, cero warnings, cero dependencias fuera de las listadas.
</calidad>

<git>
Resumen de `AGENTS.md` (la versión completa está ahí):
- Ramas: las de la tabla de `PLAN.md`, desde `main` actualizado.
- Identidad: los commits van a nombre de Joaco. Compará `git config user.name` y `git config user.email` con el autor que devuelve `git -C C:\dev\savia log -1 --format="%an <%ae>"`.
- `gh` usa el login del keyring de `JoaquimColacilli`, nunca la variable `GH_TOKEN` de esta PC: es de otro proyecto y no puede administrar este repo. `.claude/settings.json` la deja vacía; verificalo con `gh auth status` y, si igual aparece `GH_TOKEN` como origen, seguí la regla de `AGENTS.md`.
- `git add -- <ruta>` archivo por archivo. Nunca `.`, `-A`, `-u` ni `-p`.
- Commits atómicos de una línea, en español, en minúscula, cortos y casuales. Sin cuerpo, sin `Co-Authored-By`, sin "Generated with" ni ningún trailer.
- PR con `gh pr create --base main --title "Fase N — descripción" --body-file <archivo fuera del repo>`. Cuerpo en español, profesional, sin emojis y sin "Generated with"; la primera sección es un resumen autocontenido.
- `gh pr checks --watch` → `/review` → arreglos → CI verde → `gh pr merge --merge --delete-branch` → `git checkout main` → `git pull --ff-only`.
</git>

<skills>
- Fase 0: gstack `/plan-eng-review` y `/plan-design-review` sobre `PLAN.md` y `docs/`. Que reporten todos los hallazgos con severidad y confianza; después decidís en una pasada aparte qué se aplica.
- Todas las fases: superpowers `writing-plans` y `executing-plans`; `test-driven-development` para la lógica pura; `verification-before-completion` antes de abrir el PR; gstack `/review` antes de mergear.
- .NET (fases 1 a 4 y 8): dotnet/skills (`dotnet`, `dotnet-aspnetcore`, `dotnet-msbuild`, `dotnet-test`, y `dotnet-diag` para medir CPU y memoria).
- Android (fases 1 y 5 a 8): android/skills (AGP 9, edge-to-edge, Navigation 3, layouts adaptables, rendimiento de Compose, R8) y la skill de Roborazzi si está.
- UI: en la fase 6, `/impeccable shape` antes de codear, `/impeccable critique` y `audit` sobre las capturas de Roborazzi, y `harden` y `polish` al cerrar. En la fase 4, `/impeccable critique` sobre una captura de la ventana de Windows.
- Depuración (COM, NSD, SSE): gstack `/investigate` o superpowers `systematic-debugging`.
- Seguridad (fase 7): gstack `/cso`.
- Git delicado o borrar archivos: gstack `/careful`.
- No uses `/ship`, `/qa` ni `/design-review` de gstack.
- Si falta una skill: android/skills la instalás vos (clonás `github.com/android/skills` en una carpeta temporal y copiás las carpetas a `~/.claude/skills/`); lo que requiera `/plugin` se lo pedís a Joaco con el comando exacto.
</skills>

<fases>

<fase numero="0" titulo="Preparación y revisión del diseño">
Informe de entorno (va en el cuerpo del PR):
- `dotnet --list-sdks`, `java -version`, `python --version`, `python -m pip show jsonschema`, `gh --version`, `gh auth status`, identidad de git.
- Android SDK: `ANDROID_HOME`, `sdkmanager --list_installed`, `emulator -list-avds`.
- PowerPoint: existencia de `Registry::HKEY_CLASSES_ROOT\PowerPoint.Application`, su `CurVer` y la bitness de Office.
- Edición y build de Windows.

Instalaciones que falten, con winget o `sdkmanager` (los pedidos de UAC los acepta Joaco):
- .NET SDK 10, JDK 21 (o el JBR 21 de Android Studio), Python 3 con `jsonschema`, Android Studio o las command-line tools.
- SDK: `platform-tools`, `platforms;android-37.0`, `build-tools` de la última versión, `emulator`, imágenes `system-images;android-37.0;google_apis;x86_64` y `system-images;android-24;google_apis;x86_64` (desde la API 37 las plataformas llevan versión menor).
- AVDs: `atril-phone-37` (teléfono), `atril-tablet-37` (tablet) y `atril-phone-24`. Si el emulador no acelera, es la Plataforma del hipervisor de Windows (`<solo_joaco>`).

Revisión del diseño con `/plan-eng-review` y `/plan-design-review`. Los hallazgos aceptados se aplican a los docs en este PR (ADR si cambian una decisión); los rechazados se justifican en el PR.

Validación: `python protocol/validate.py` da `14 fixtures, 0 errores`; los tres AVD aparecen; la cuenta de `gh` es la correcta.
PR: solo docs. No tiene checks porque el CI nace en la fase 1.
</fase>

<fase numero="1" titulo="Esqueleto, contrato y CI">
Desktop:
- `Directory.Build.props`: `LangVersion latest`, `Nullable enable`, `ImplicitUsings enable`, `TreatWarningsAsErrors true`, `AnalysisLevel latest-recommended`, `EnforceCodeStyleInBuild true`, `EnableWindowsTargeting true` (para compilar los proyectos de Windows en Linux) y `ContinuousIntegrationBuild` cuando corre en CI.
- Proyectos y referencias exactamente como `docs/architecture.md`. Test de arquitectura con `Assembly.GetReferencedAssemblies()`.
- xUnit v3 con el adaptador de VSTest, para que funcione `--filter "Category!=PowerPoint"`.
- DTOs del protocolo con `JsonSerializerContext`: camelCase, nulls escritos, `JsonStringEnumMemberName` en cada valor, converter de fechas `yyyy-MM-ddTHH:mm:ss.fffZ`.
- Test de contrato que lee los fixtures enlazados desde `protocol/v1/fixtures` (`Content Include` con `LinkBase`) y compara con `JsonNode.DeepEquals`.

Android:
- Wrapper de Gradle, `gradle/libs.versions.toml`, `build-logic` con convention plugins (aplicación, librería, librería con Compose, feature, Hilt y librería JVM).
- `:core:model` como librería JVM con `kotlinx.serialization` y el test de contrato, con `protocol/v1/fixtures` como directorio de recursos de test.
- `applicationId` `com.joaquimcolacilli.atril`, `minSdk 24` (ADR-0010), `targetSdk 37` y `compileSdk 37.2` (Compose 1.13 lo exige). Spotless con ktlint.

CI (`.github/workflows/ci.yml`):
- `on: pull_request` (con `paths-ignore` para `**/*.md` y `docs/**`) y `workflow_dispatch`.
- `concurrency` por rama con `cancel-in-progress`.
- Jobs en `ubuntu-latest`: `protocol`, `desktop` (build de toda la solución + tests sin la categoría PowerPoint) y `android` (`spotlessCheck lintDebug testDebugUnitTest verifyRoborazziDebug assembleDebug`).
- Caché de NuGet (`setup-dotnet` con `global-json-file`) y de Gradle (`gradle/actions/setup-gradle`), Java 21 Temurin.

Validación: los tres jobs verdes en el PR; `dotnet test` y `gradlew testDebugUnitTest` verdes en local.
</fase>

<fase numero="2" titulo="Host: núcleo, servidor y modo demo">
- Core según `docs/architecture.md` y escenarios de `docs/testing.md`, con TDD.
- Server según `docs/protocol.md`. El SSE sigue la sección "Servidor" de `docs/architecture.md` (`SseItem<string>`, `ping` con `CancellationTokenSource(TimeSpan, TimeProvider)`, canal por conexión con `DropOldest`).
- Tests del servidor con `WebApplicationFactory`, `FakeTimeProvider` y una IP remota simulada por un `IStartupFilter` de test.
- Fakes: `DemoPresentationSource` sobre `desktop/assets/demo/demo.json` (la 6 está oculta y la 4 tiene 3 clics).
- DemoServer: imprime IPs, código y QR en texto; `--pairing-code`, `--auto-advance`; teclas `n`, `p`, `b`, `w`, `e`, `q`.
- `Atril.App` mínima: Generic Host, servidor, DNS-SD, `--demo`, bandeja con "Salir".

Validación:
- `dotnet test` verde con todos los escenarios de servidor de `docs/testing.md`.
- Con el DemoServer corriendo: emparejar con `Invoke-RestMethod` (o `curl.exe`; en PowerShell `curl` es otro comando) y ver `state` y `ping` con `curl.exe -N -H "Authorization: Bearer <token>" http://127.0.0.1:47900/v1/events`.
- El log de `Atril.App --demo` muestra el registro DNS-SD exitoso.
</fase>

<fase numero="3" titulo="Adaptador de PowerPoint">
- Si la PC no tiene PowerPoint, escribí el adaptador y sus tests igual, marcalos y dejá la verificación para la checklist C; decilo en el PR y en el informe.
- Primero el spike de eventos (`docs/architecture.md`, punto 2): un test mínimo que se engancha, escucha `SlideShowNextSlide` y avanza con `View.Next()`. El camino que funcione queda en `docs/adr/0009-eventos-de-powerpoint.md`.
- Después el actor STA completo con su loop (`MsgWaitForMultipleObjectsEx` + bombeo de mensajes), `IMessageFilter`, enganche, reconciliación, metadatos y notas, `ShowSequence`, exportación con prioridad y espaciado, `ComScope`, late binding de miembros opcionales, `busy` y desenganche.
- Los tests de integración arman su presentación por COM y se saltean si ya hay un PowerPoint abierto con presentaciones (nunca tocan el trabajo de Joaco).
- Ojo con las cadenas de dos puntos: cada objeto COM intermedio va a una variable y se libera.

Validación:
- `dotnet test --filter "Category=PowerPoint"` verde (si hay PowerPoint).
- Después de `Quit()`, `Get-Process POWERPNT -ErrorAction SilentlyContinue` no devuelve nada en menos de 10 s.
- CPU del host en reposo con PowerPoint abierto, medida con el script de `docs/testing.md`.
</fase>

<fase numero="4" titulo="App de bandeja, diagnóstico e instalador">
- WinForms: `ApplicationConfiguration.Initialize()`, `HighDpiMode.PerMonitorV2`, `TableLayoutPanel`, Segoe UI Variable con Segoe UI de respaldo, la paleta clara de `docs/ux.md` y los textos exactos de ese doc.
- Ícono: SVG fuente en `design/icon/atril.svg`, `.ico` de 16 a 256 px generado por un script reproducible en `desktop/tools/`, y variantes de estado de la bandeja dibujadas en tiempo de ejecución.
- Primer arranque, firewall, red pública, autoarranque, instancia única y `--diagnose` según `docs/architecture.md`.
- Velopack: `vpk` como herramienta de .NET; `desktop/tools/pack.ps1` publica `win-x64` y `win-x86` (self-contained, ReadyToRun, sin trimming) y corre `vpk pack` con un canal por arquitectura. El mismo script lo usa el release.
- `/impeccable critique` sobre una captura de "Conectar un dispositivo".

Validación:
- Instalar con el Setup.exe generado, arrancar, emparejar con `curl.exe`, revisar la clave `Run` y lanzar ese comando a mano, desinstalar y comprobar que `AtrilData` ya no está.
- CPU y RAM medidas en modo demo (y con PowerPoint si hay), dentro del presupuesto.
- `Atril.exe --diagnose` genera un informe completo.
</fase>

<fase numero="5" titulo="Android: datos, red y descubrimiento">
- Módulos `core` según `docs/architecture.md`: tres clientes OkHttp atados a la `Network` Wi-Fi, interceptores, `StateStream` con backoff y lectura de 35 s, máquina de estados de `SessionRepository`, reloj del host, descubrimiento por versión, QR y deep link `atril://pair`.
- Id del dispositivo: UUID v4 guardado en DataStore. Nombre: `Settings.Global.DEVICE_NAME`, y si falta, `Build.MODEL`.
- Pantallas provisorias (sin diseño final) para probar contra el DemoServer.
- El emulador llega al DemoServer por `10.0.2.2` (el host lo ve como loopback). El celular necesita la misma Wi-Fi que la PC y que Joaco acepte el aviso del firewall de Windows la primera vez que el DemoServer escucha en la red.

Validación:
- Tests JVM verdes (`mockwebserver3`, Turbine, contrato).
- En `atril-phone-37` y en el celular de Joaco: emparejar con el DemoServer y seguir los cambios de las teclas `n`, `p`, `b`, `w`, `e`.
</fase>

<fase numero="6" titulo="Android: interfaz">
- `/impeccable shape` sobre `docs/ux.md` antes de codear; lo que cambie, al doc en este PR.
- Tipografía: Atkinson Hyperlegible Next en `res/font` (pesos Regular, Medium, SemiBold y Bold) con su `OFL.txt`; nada de fuentes descargables, porque en la iglesia puede no haber internet.
- Layouts por tamaño de ventana (`currentWindowAdaptiveInfo`), estados y textos de `docs/ux.md`, controles que aparecen con un toque y se ocultan a los 4 s, A− y A+, cambio de diapositiva con fundido de 160 ms (que respeta la escala de animaciones del sistema), pantalla siempre encendida, modo inmersivo y edge-to-edge.
- Ícono adaptable y monocromo desde `design/icon/atril.svg`; splash con el mismo glifo.
- Roborazzi con la matriz de `docs/testing.md`, usando las diapositivas de demo como imágenes.
- Test de contraste de los tokens y `enableAccessibilityChecks()` en los tests de UI.
- `/impeccable critique` y `audit` sobre las capturas; `harden` (textos largos, sin notas, imágenes que faltan, errores de red) y `polish`.

Validación: `verifyRoborazziDebug` verde con la matriz completa; capturas clave (En vivo en teléfono y tablet, Reconectando, Bienvenida) adjuntas al PR.
</fase>

<fase numero="7" titulo="Punta a punta y endurecimiento">
- `.github/workflows/e2e.yml` (solo `workflow_dispatch`): DemoServer en segundo plano y emulador API 37 en `ubuntu-latest` con KVM (`ReactiveCircus/android-emulator-runner`), con el test instrumentado de `docs/testing.md`.
- Checklist A completa. Checklist B con el celular por depuración inalámbrica: lo que se pueda manejar por `adb` (instalar, abrir, `input tap` sobre coordenadas de `uiautomator dump`, `screencap`, `cmd wifi set-wifi-enabled`) lo hacés vos; lo físico se lo pedís a Joaco.
- `/cso` sobre todo el repo; arreglá o justificá cada hallazgo.
- Presupuestos: latencia con el modo diagnóstico de la app, arranque en frío con `adb shell am start -W`, reconexión cronometrada.

Validación: `e2e.yml` verde; checklists A y B con resultados en el PR; presupuestos medidos.
</fase>

<fase numero="8" titulo="Release v0.1.0">
- `.github/workflows/release.yml` en `push` de tags `v*`:
  - `windows` (`windows-latest`): tests y `desktop/tools/pack.ps1` con la versión del tag;
  - `android` (`ubuntu-latest`): `assembleRelease` firmado y `apksigner verify`;
  - `publish`: `SHA256SUMS.txt` y `gh release create <tag> --generate-notes` con los Setup.exe, los portables y `atril-<versión>.apk`.
- Versión desde el tag: `versionName` = versión sin la `v`; `versionCode = MAJOR * 1_000_000 + MINOR * 1_000 + PATCH`; en .NET, `-p:Version=`.
- Keystore:
  - generala con `keytool` (PKCS12, RSA 4096, validez 100 años) en `%USERPROFILE%\.atril\` con una contraseña aleatoria;
  - cargá los secretos `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD` con `gh secret set` leyendo de la entrada estándar;
  - nunca imprimas la contraseña ni la commitees;
  - pedile a Joaco el backup (`<solo_joaco>`).
- `git tag v0.1.0`, `git push origin v0.1.0`, `gh run watch`.
- Verificá el release: `gh release download v0.1.0` a una carpeta temporal, sumas SHA-256, instalar el Setup.exe x64 en la PC y el APK en el celular por `adb install`.
- README con las instrucciones de instalación finales.

Validación: release publicado con todos los assets y las dos instalaciones probadas.
</fase>

</fases>

<solo_joaco>
Cuando necesites algo de esta lista, pedíselo en un mensaje corto con el paso exacto, y seguí con lo que no dependa de eso:
- Aceptar UAC y avisos del firewall de Windows (instaladores, regla de Atril, el primer `dotnet run` que escucha en la red).
- Habilitar "Plataforma del hipervisor de Windows" en "Activar o desactivar las características de Windows" y reiniciar, si el emulador no acelera.
- Instalar plugins de Claude Code con `/plugin` si faltan (por ejemplo, `/plugin marketplace add dotnet/skills` y después instalar sus skills).
- Iniciar sesión en `gh` (`gh auth login --web`) si el keyring no tiene la cuenta JoaquimColacilli.
- En el celular: Opciones de desarrollador → Depuración inalámbrica → "Vincular dispositivo con código de sincronización", y pasarte IP, puerto y código para `adb pair`.
- Pasos físicos de las checklists (mirar la pantalla, escanear el QR con la cámara).
- Guardar la keystore y su contraseña en su gestor de contraseñas.
- La checklist C en la iglesia, y pasarte el informe de `--diagnose`.
</solo_joaco>

<estilo>
- Respuestas en el chat: máximo 15 líneas, en español, sin relleno.
- Archivos que escribís (docs, ADRs, cuerpos de PR): concisos y precisos, sin relleno ni secciones vacías.
- Código: sin comentarios y con nombres que se expliquen solos.
- Subagentes: solo para revisiones y búsquedas amplias.
- Tool calls en paralelo cuando no dependan entre sí.
</estilo>

<informe>
Al cerrar cada sesión:

```
Hito: N — hecho | en curso en feature/mvp
PR: #número — título
Hecho: 3 a 5 puntos
Medido: presupuestos medidos, con valores
Pendiente: lo que queda
Necesito de vos: pasos de <solo_joaco> que bloquean, o "nada"
```
</informe>
