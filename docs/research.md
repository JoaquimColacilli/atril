# Investigación (29/11/2026)

## Pregunta

Cómo mostrar en la tablet del pastor lo que PowerPoint proyecta (actual, siguiente y notas) desde una notebook vieja con Windows 10, sin internet obligatorio, sin costo y sin cargar la notebook.

## Caminos evaluados

| Camino | Qué muestra | Costo en la notebook | Veredicto |
|---|---|---|---|
| Escritorio remoto o espejo (AnyDesk, VNC, Miracast) | Los píxeles del proyector | Alto: captura y codificación continuas | Descartado |
| Vista Moderador de PowerPoint | Actual, siguiente, notas, reloj | Nulo, pero se ve en la notebook y no en el atril | Referencia de UX |
| PowerPoint Live o Teams | Depende de la cuenta | Requiere internet | Descartado |
| Apps comerciales (ExtraPPT Remote y similares) | Varía | Bajo | Descartado: pagas, cerradas y sin garantía de seguir un clicker físico |
| PowerPad (código abierto) | Actual y notas | Bajo | Abandonado, pensado para PowerPoint 2013 |
| FreeShow con su salida "Stage" | Actual, siguiente, notas | Bajo | Referencia de UX; no lee PowerPoint |
| App propia: COM + SSE + app nativa | Actual, siguiente, notas, estado del show | Casi nulo | **Elegido** (ADR-0003) |

## Repos de referencia

Estrellas al 29/11/2026; solo se anotan las que se pudieron verificar.

| Repo | Estrellas | Qué se toma |
|---|---|---|
| [localsend/localsend](https://github.com/localsend/localsend) y su [protocolo](https://github.com/localsend/protocol) | 82,3 k | Descubrimiento en LAN, emparejamiento, y para v2 HTTPS con el fingerprint del certificado |
| [pbakaus/impeccable](https://github.com/pbakaus/impeccable) | 86,2 k | Skills de diseño para el agente (`shape`, `critique`, `audit`, `harden`, `polish`) |
| [velopack/velopack](https://github.com/velopack/velopack) | ~2,3 k | Instalador y actualizaciones de Windows (lo usa osu!) |
| [ReactiveCircus/android-emulator-runner](https://github.com/ReactiveCircus/android-emulator-runner) | 1,3 k | Emulador en GitHub Actions con KVM |
| [takahirom/roborazzi](https://github.com/takahirom/roborazzi) | ~1,1 k | Capturas de Compose en la JVM |
| [gujjwal00/avnc](https://github.com/gujjwal00/avnc) | ~1 k | Cliente VNC moderno; confirmó que el espejo de pantalla no resuelve "siguiente" ni "notas" |
| [android/nowinandroid](https://github.com/android/nowinandroid) | — | Referencia oficial de Google: módulos `core`/`feature`, convention plugins, UDF |
| [android/skills](https://github.com/android/skills) | — | Skills oficiales de Android para agentes |
| [dotnet/skills](https://github.com/dotnet/skills) | — | Skills oficiales de .NET para agentes |
| [garrytan/gstack](https://github.com/garrytan/gstack) | — | Revisiones de plan, de código y de seguridad |
| [obra/superpowers](https://github.com/obra/superpowers) | — | Planes, TDD, depuración sistemática y verificación |
| [ChurchApps/FreeShow](https://github.com/ChurchApps/FreeShow) | — | Pantalla de escenario para iglesias (referencia de UX) |
| [codebude/QRCoder](https://github.com/codebude/QRCoder) | — | QR en el host |
| [microsoft/CsWin32](https://github.com/microsoft/CsWin32) | — | P/Invoke generado para Win32 |

## Hechos verificados que condicionan el diseño

### Windows y .NET

- .NET 10 es LTS con soporte hasta el 14/11/2028 (parche 10.0.15 del 10/11/2026, SDK 10.0.404); .NET 8 terminó el 10/11/2026. [Política de soporte](https://dotnet.microsoft.com/platform/support/policy)
- Windows 10 está fuera de soporte desde el 14/10/2025; 22H2 es su última versión. [Ciclo de vida](https://learn.microsoft.com/lifecycle/announcements/windows-10-22h2-end-of-support-update)
- `Marshal.GetActiveObject` existe solo en .NET Framework; en .NET moderno se usa P/Invoke. [Remarks](https://learn.microsoft.com/dotnet/fundamentals/runtime-libraries/system-runtime-interopservices-marshal-getactiveobject)
- `TypedResults.ServerSentEvents` con `SseItem<T>` es nuevo en ASP.NET Core 10. [API](https://learn.microsoft.com/dotnet/api/microsoft.aspnetcore.http.typedresults.serversentevents)
- `DnsServiceRegister` existe desde Windows 10 1903 y el registro vive mientras viva el proceso. [API](https://learn.microsoft.com/windows/win32/api/windns/nf-windns-dnsserviceregister)
- El modo oscuro de WinForms (`SystemColorMode`) solo funciona en Windows 11, por eso el host usa un tema claro propio.
- `IMessageFilter::RetryRejectedCall`: -1 cancela, 0 a 99 reintenta enseguida, 100 o más espera esos milisegundos. [API](https://learn.microsoft.com/windows/win32/api/objidl/nf-objidl-imessagefilter-retryrejectedcall)
- `SlideShowNextSlide` ocurre justo antes de la transición. [API](https://learn.microsoft.com/office/vba/api/powerpoint.application.slideshownextslide)
- Liberar cada objeto COM intermedio evita que `POWERPNT.EXE` quede vivo. [think-cell KB0203](https://www.think-cell.com/en/resources/kb/0203)
- FluentAssertions es comercial desde la v8; se usa Shouldly.

### Android

- Android 17 (API 37, 16/06/2026): las apps que apuntan a 37 necesitan `ACCESS_LOCAL_NETWORK` (grupo "Dispositivos cercanos") para hablar con la LAN, salvo que el usuario elija el dispositivo en el selector del sistema (`FLAG_SHOW_PICKER`), que autoriza solo ese dispositivo y persiste entre reinicios. Anunciar servicios siempre requiere el permiso. [Permiso de red local](https://developer.android.com/privacy-and-security/local-network-permission)
- Hay reportes de Samsung donde la UI del permiso no aparecía; se resolvió habilitando "Dispositivos cercanos".
- `NsdManager`: `registerServiceInfoCallback` desde Android 14; `resolveService` deprecado en API 34; `MulticastLock` necesario antes de T-extensions 7. [NsdManager](https://developer.android.com/reference/android/net/nsd/NsdManager)
- Si el Wi-Fi no tiene internet, Android puede mandar el tráfico por datos móviles: hay que atar el cliente a la `Network` Wi-Fi.
- AndroidX usa `minSdk 23` por defecto, pero Compose del BOM 2026.11.01 (con Material 3 1.5.0) exige `minSdk 24` y `compileSdk` 37.1 o superior.
- AGP 9 trae Kotlin integrado (KGP 2.2.10 o superior, Gradle 9.1, JDK 17 o superior). AGP 9.5.3, el último estable, soporta hasta la API 37 y exige Gradle 9.6 o superior; Gradle 9.6 depreca correr el daemon con menos de Java 21.
- Desde la API 37 las plataformas del SDK llevan versión menor (`platforms;android-37.0`, `37.1`, `37.2`).
- Robolectric 4.18 corre las API 24 a 37.
- Material 3 1.5.0 estable con los componentes expresivos; OkHttp 5.5.1 estable con `okhttp-sse`.
- El escáner de códigos de Google no pide permiso de cámara pero descarga su módulo la primera vez.
- Atkinson Hyperlegible Next (Braille Institute, febrero de 2025, OFL-1.1, 7 pesos y variable). [Braille Institute](https://www.brailleinstitute.org/freefont/)

### Empaquetado y CI

- Velopack 1.2.161 (septiembre de 2026), `vpk pack` genera Setup.exe, portable y paquetes de actualización; actualizar desde GitHub requiere releases públicos.
- En los planes gratuitos de GitHub los minutos de Windows cuentan doble; por eso el CI corre en ubuntu y Windows queda para el release.
- `android-emulator-runner` corre en `ubuntu-latest` con KVM habilitado por una regla de udev; los AVD de API 37 necesitan 4 GB de RAM.

## Prácticas de UX que se adoptan

- De la Vista Moderador: actual, siguiente, notas, reloj, cronómetro y aviso de pantalla en negro.
- De los monitores de confianza en escenarios: texto grande y ajustable, sobre todo para personas mayores, y nada que distraiga desde los bancos.
- De las guías de baja visión: tipografía hiperlegible, contraste AAA, estados que no dependen solo del color.
