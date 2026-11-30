# AGENTS.md

Reglas para cualquier agente que trabaje en este repo. Si una regla choca con un prompt, gana la regla, salvo que Joaco diga otra cosa por escrito.

## Antes de tocar código

Leé completos, en este orden: este archivo, `CLAUDE.md`, `PLAN.md`, `docs/architecture.md`, `docs/protocol.md`, `docs/ux.md`, `docs/testing.md`, `docs/research.md` y `docs/adr/`. Las decisiones ya están tomadas. Si encontrás una mejor, proponela con un ADR nuevo en el PR; no te desvíes en silencio.

## Repo

| Carpeta | Contenido |
|---|---|
| `protocol/` | Contrato v1: JSON Schema, fixtures y validador |
| `desktop/` | Host de Windows (.NET 10) |
| `android/` | App de Android (Kotlin + Compose) |
| `web/` | Cliente web para el iPad (TypeScript + Vite + Preact), servido por el host |
| `docs/` | Arquitectura, protocolo, UX, pruebas, investigación, ADRs y el prompt del agente |
| `tools/` | Scripts del repo (release local) |
| `.github/` | CI |

## Idioma

- Código, identificadores, nombres de archivos de código y logs técnicos: inglés.
- Textos de la UI, documentación, commits y PRs: español rioplatense (voseo), claro y sin jerga.
- Ningún texto de UI hardcodeado: `strings.xml` en Android, un único archivo de recursos en Windows y `web/src/strings.ts` en el cliente web.

## Código

- **Sin comentarios en el código**: ni explicativos, ni `TODO`, ni encabezados. Lo que necesite explicación va en el PR o en un ADR. Si una herramienta o un template genera comentarios, se sacan antes de commitear.
- Warnings como errores en las dos apps y en el cliente web (`eslint --max-warnings 0`). Suprimir uno exige explicarlo en el PR.
- C#: nullable, file-scoped namespaces, `sealed` por defecto, records para DTOs, `TimeProvider` para todo lo que dependa del tiempo, logging estructurado con `LoggerMessage`, serialización con `JsonSerializerContext` (sin reflexión).
- TypeScript: `strict`, `lib` ES2018 y nada que Safari 12 no tenga (`eslint-plugin-compat`); layouts con grid, sin `gap` de flex ni `aspect-ratio`.
- Kotlin: estilo oficial con ktlint vía Spotless, `kotlinx.serialization`, coroutines estructuradas (nada de `GlobalScope`), estado inmutable expuesto como `StateFlow`.
- Dependencias: solo las de `docs/architecture.md`. Sumar una exige ADR.
- Referencias entre proyectos y módulos: solo las de `docs/architecture.md` (en desktop las verifica un test).
- Nada de secretos, tokens ni rutas personales en el código.

## Pruebas

- TDD para la lógica pura (Core, parsers, máquinas de estado, mapeos a `UiState`): primero el test que falla.
- Contrato: si cambia el protocolo, en el mismo PR cambian el schema, los fixtures, `docs/protocol.md` y las dos apps.
- Capturas de Roborazzi: se actualizan a propósito (`recordRoborazziDebug`), se revisan a ojo y el PR lo dice.
- Tests que necesitan PowerPoint: `[Trait("Category", "PowerPoint")]` y se saltean solos si no hay PowerPoint. En la notebook se prueba con `Atril.exe --self-test`.
- Android sin emulador: tests JVM, Robolectric en varias API, Roborazzi y el celular de Joaco por `adb` (ver `docs/testing.md`). La reconexión se prueba cortando y levantando el servidor, nunca apagando el Wi-Fi del celular (se corta el `adb` inalámbrico).

## Comandos

Desde la raíz, en PowerShell:

```powershell
python protocol/validate.py
dotnet build desktop/Atril.slnx -c Release
dotnet test desktop/Atril.slnx -c Release --filter "Category!=PowerPoint"
dotnet test desktop/Atril.slnx -c Release --filter "Category=PowerPoint"
dotnet run --project desktop/src/Atril.App -- --demo
dotnet run --project desktop/src/Atril.App -- --self-test
dotnet run --project desktop/tools/Atril.DemoServer -- --pairing-code 123456 --auto-advance 5s
.\tools\release.ps1 -Version 0.1.0
```

Desde `android/`:

```powershell
.\gradlew.bat spotlessApply
.\gradlew.bat spotlessCheck lintDebug testDebugUnitTest
.\gradlew.bat verifyRoborazziDebug
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

Desde `web/`:

```powershell
npm ci
npm run lint
npm test
npm run build
npm run e2e
```

## Git y PRs

- MVP: una sola rama, `feature/mvp`, y un único PR en draft contra `main` desde que existe el CI. Los hitos de `PLAN.md` son etapas dentro de esa rama, no PRs. Push seguido, así el CI corre en cada uno.
- Antes del primer commit de cada sesión:
  - `git config user.name` y `git config user.email` tienen que ser los de Joaco;
  - `gh auth status` tiene que mostrar la cuenta `JoaquimColacilli` con el token del keyring.
- `GH_TOKEN`: en esta PC hay una variable `GH_TOKEN` con un token de otro proyecto que no puede crear ni administrar este repo (falla con `Resource not accessible by personal access token`). `gh` tiene que usar el login del keyring:
  - `.claude/settings.json` deja vacías `GH_TOKEN` y `GITHUB_TOKEN` en todas las sesiones de Claude Code de este repo;
  - si `gh auth status` igual muestra `GH_TOKEN` como origen, sacala en el mismo comando: `env -u GH_TOKEN -u GITHUB_TOKEN gh …` en bash, o `Remove-Item Env:GH_TOKEN, Env:GITHUB_TOKEN -ErrorAction SilentlyContinue; gh …` en PowerShell;
  - si el keyring no tiene sesión, pará y pedile a Joaco `gh auth login --web`. Nunca toques credenciales ni la variable de usuario.
- `git add` siempre con rutas explícitas, archivo por archivo: `git add -- ruta/al/archivo`. Nunca `git add .`, `-A`, `-u` ni `-p`.
- Commits atómicos de una línea, en español, en minúscula, cortos y casuales (`agrego el stream de eventos con ping`). Sin cuerpo, sin `Co-Authored-By`, sin "Generated with" ni ningún otro trailer.
- Nunca commitear keystores, `local.properties`, tokens, `.env` ni nada de `%LocalAppData%`.
- PR: `gh pr create --draft --base main --title "MVP v0.1.0" --body-file <archivo fuera del repo>`.
  - Cuerpo en español, profesional, sin emojis y sin "Generated with".
  - Primera sección: resumen autocontenido. Después: qué cambia, decisiones tomadas, cómo se probó (comandos y resultados), capturas si hay UI, y qué queda pendiente.
- CI: `gh pr checks --watch`. Si falla, se arregla en la misma rama.
- Antes de mergear: `/review` y `/cso` (gstack) sobre el diff, aplicar lo que corresponda y esperar el CI otra vez.
- Merge: `gh pr ready`, `gh pr merge --merge --delete-branch`, después `git checkout main` y `git pull --ff-only`. El tag `v0.1.0` va sobre el merge en `main`.
- Nunca `push --force` a `main`, nunca reescribir historia publicada.

## Entorno de Joaco

- Windows 11 con PowerShell. No hay `rg`: usá `git --no-pager grep` (de a un comando por vez, porque sin `--no-pager` el pager se come los siguientes) o `Select-String`.
- Hay una variable `GH_TOKEN` de otro proyecto (ver Git y PRs).
- Sin PowerPoint y sin virtualización en el firmware: no hay emulador de Android y no se puede reiniciar para habilitarla.
- `JAVA_HOME` de usuario apunta al JDK 8, que puede usar otro proyecto: no se cambia. `gradlew` arranca igual y corre el daemon con el JDK 21 (`C:\Program Files\Eclipse Adoptium\jdk-21*`) por `android/gradle/gradle-daemon-jvm.properties`. La CLI `android` y `sdkmanager` sí necesitan `JAVA_HOME` en el 21 para esa terminal.
- Android SDK en `%LOCALAPPDATA%\Android\Sdk` (`ANDROID_HOME` de usuario). Para instalar paquetes, `android --no-metrics sdk install "platforms;android-37.0"`: el `sdkmanager.bat` nuevo parte los nombres en el `;`.
- El celular se conecta por depuración inalámbrica (`adb pair` y `adb connect`); el emparejamiento lo hace Joaco.

## Definición de terminado

Cada hito:
- Build, tests, lint y formato verdes en local y en CI, sin warnings.
- Docs actualizados si cambió comportamiento, contrato o una decisión.
- Sin comentarios en el código, sin secretos, sin archivos de más.
- Fila del hito actualizada en `PLAN.md` y commits pusheados.

El MVP: todos los hitos, `/review` y `/cso` aplicados, CI verde, mergeado, tag `v0.1.0` y release publicado.
