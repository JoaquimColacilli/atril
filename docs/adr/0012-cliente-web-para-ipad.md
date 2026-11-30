# ADR-0012: Cliente web para el iPad, servido por el host

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco
**Actualiza:** ADR-0006 (la PWA descartada pasa a ser el cliente del iPad) y ADR-0008 (el token también viaja en una cookie)
**Actualizada por:** ADR-0013 (Safari 16.4 como mínimo y sin A−/A+)

## Contexto
La tablet del pastor es un iPad, no un Android. No hay Mac ni equipo Apple para compilar, firmar o probar una app nativa, y la versión de iPadOS es desconocida. La app de Android sigue: la usa Joaco.

## Decisión
- **Cliente web en `web/`**, servido por el host en `http://<host>:47900/`. TypeScript + Vite + Preact 10, sin otras dependencias de runtime. Apunta a Safari 12 (iOS 12 en el iPad): `build.target safari12`, `lib` ES2018 en TypeScript, `eslint-plugin-compat` con `safari >= 12, ios_saf >= 12`, layouts con grid (sin `gap` de flex ni `aspect-ratio`). Fuente y tokens empaquetados, sin CDNs.
- **Misma pantalla que Android** (ux.md): EN PANTALLA y COMPLETA, "n de t" con "Faltan N clics", SIGUE y NOTAS, todos los estados. A−/A+ se guarda en `localStorage`.
- **Estáticos embebidos** en `Atril.Server` con `ManifestEmbeddedFileProvider`, sin autenticación: `/assets/*` (con hash) con `public, max-age=31536000, immutable`; el resto, `no-cache`. El `.csproj` embebe `web/dist/**` solo si existe `web/dist/index.html`, así `dotnet build` no necesita Node. `tools/release.ps1` corre `npm ci` y `npm run build` antes de empaquetar y falla si falta el build.
- **Token en cookie.** `POST /v1/pair` con `platform: "web"` devuelve el token y además `Set-Cookie: atril_token` (`HttpOnly`, `SameSite=Strict`, `Path=/`, 400 días, sin `Secure` porque es HTTP). El servidor acepta Bearer o cookie. El cuerpo trae el token igual que para Android, pero el cliente no lo guarda: usa la cookie, que mandan solos `fetch`, `EventSource` y `<img>`, todos del mismo origen. `DELETE /v1/devices/self` borra la cookie.
- **Origen.** Como la cookie viaja sola, un `POST` o `DELETE` con `Origin` de otro host recibe `403 forbidden-origin`. Sin `Origin` (la app de Android, curl) pasa.
- **QR del iPad:** `http://<IP>:47900/?code=XXXXXX&name=<nombre>.local`. El cliente prueba `http://<nombre>.local:47900/v1/health` (CORS abierto en ese endpoint, 2,5 s) y, si responde, sigue en el nombre: la cookie y el ícono de inicio quedan atados a un nombre que sobrevive a un cambio de IP. Si no, se queda en la IP.
- **Instalación sin service worker** (exige contexto seguro): manifest `standalone`, `apple-touch-icon`, `apple-mobile-web-app-capable` y barra `black-translucent`. En Safari se muestra "Compartir → Agregar a inicio" con "Seguir en Safari igual"; el código se pide adentro de la app instalada, porque en iOS no comparte cookies con Safari.
- **Pantalla encendida:** `navigator.wakeLock` si existe; si no (en HTTP no existe), la primera vez se muestra el paso de Bloqueo automático → Nunca. Sin trucos de video.
- **Reconexión:** el backoff del protocolo, stream muerto a los 35 s sin bytes (escucha los `ping`) y reconexión inmediata al volver a primer plano (`visibilitychange`). Como `EventSource` no expone el status, un corte se confirma con `GET /v1/state`: `401` es "desvinculado". La imagen anterior queda hasta que carga la nueva; si la nueva no baja, se muestra el marco pendiente y se reintenta sola. El cronómetro corrige el reloj con la mediana de los últimos 10 snapshots, sin el primero de cada conexión (trae la hora del último cambio), como Android.

## Opciones consideradas

### A: Cliente web servido por el host (elegida)
**Pros:** corre en Safari desde iOS 12, sin App Store; se actualiza con el host; se prueba de punta a punta con WebKit. **Contras:** sin Wake Lock, sin service worker y sin descubrimiento: el ícono abre la URL guardada y, si la notebook no está o cambió de IP sin resolver el nombre, Safari muestra su error y hay que escanear el QR de nuevo.

### B: App nativa de iOS
**Contras:** necesita una Mac con Xcode, cuenta de desarrollador y un iPad para probar; no hay ninguno.

### C: Cliente web con HTTPS autofirmado
**Contras:** Safari muestra la advertencia del certificado y confiar en una CA propia en el iPad es un trámite que el usuario no puede hacer solo. Queda con la opción B de ADR-0008.

### D: Cliente publicado en internet
**Contras:** una página HTTPS no puede pedir a `http://` de la LAN (contenido mixto).

## Dependencias
- Runtime web: `preact` 10.
- Desarrollo web: `vite`, `@preact/preset-vite`, `typescript`, `vitest`, `@playwright/test`, `eslint`, `@eslint/js`, `typescript-eslint`, `eslint-plugin-compat`, `globals`, `@types/node`.
- Host: `Microsoft.Extensions.FileProviders.Embedded` (proveedor y manifest de recursos embebidos).
- CI: `actions/setup-node` y `actions/upload-artifact`, fijadas por SHA.

## Consecuencias
- Más fácil: un dispositivo nuevo solo necesita un navegador; el DemoServer sirve una carpeta (`--web`) para las pruebas.
- Más difícil: una cookie que viaja sola exige el chequeo de `Origin`. Un sitio con DNS rebinding pasa ese chequeo pero no tiene la cookie: solo llega a lo público (health, estáticos y el emparejamiento con su límite de intentos).
- No hay equipo Apple: la cobertura es Vitest, Playwright WebKit con el iPad emulado en las dos orientaciones y el lint de compatibilidad. La primera prueba real es la checklist D de testing.md.

## Referencias
- Las apps de inicio de iOS no son parte de Safari: https://webkit.org/blog/10218/full-third-party-cookie-blocking-and-more/
- Wake Lock requiere contexto seguro: https://developer.mozilla.org/docs/Web/API/Screen_Wake_Lock_API
- `ManifestEmbeddedFileProvider`: https://learn.microsoft.com/aspnet/core/fundamentals/file-providers
- Navegadores de Playwright (WebKit): https://playwright.dev/docs/browsers
