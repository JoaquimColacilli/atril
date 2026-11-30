# ADR-0006: App de Android nativa con Kotlin y Jetpack Compose

**Estado:** Aceptada. La opción D vuelve como cliente del iPad en ADR-0012; la app de Android sigue.
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
La app corre en un Galaxy S25 Ultra (Android 17) y en una tablet vieja de versión desconocida. Necesita APIs del sistema que una web no tiene: selector de NSD de Android 17, binding a la red Wi-Fi, pantalla siempre encendida sobre HTTP en LAN, modo inmersivo, escáner de QR sin permiso de cámara.

## Decisión
Kotlin + Jetpack Compose + Material 3, arquitectura de capas con flujo unidireccional al estilo de Now in Android (módulos `core` y `feature`, convention plugins, version catalog), Hilt para inyección, Roborazzi para capturas.

## Opciones consideradas

### A: Kotlin + Compose (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Media |
| Costo | Gratis |
| Calidad de UI | La mejor en Android, con layouts adaptables oficiales |
| Familiaridad | Media (Kotlin se parece a Java/TS) |

**Pros:** acceso directo a todo lo de arriba; skills oficiales de Android para agentes; tooling de test maduro.
**Contras:** solo Android (aceptable: no hay iPad en el alcance).

### B: Flutter
**Contras:** el selector de NSD de Android 17 y el binding de red requieren código nativo igual.

### C: React Native / Expo
**Contras:** ídem, más un runtime de JS en una tablet vieja.

### D: PWA servida por el host
**Pros:** sin instalación. **Contras:** sobre `http://` en LAN no hay Wake Lock (exige contexto seguro), no hay descubrimiento, no hay modo inmersivo confiable.

## Consecuencias
- `minSdk 23` (default de AndroidX) para cubrir la tablet vieja; `targetSdk 37`. Reemplazado por `minSdk 24` en ADR-0010.
- Una web viewer queda como posible v2 para iPad u otros dispositivos. Hecho en v0.2.0 (ADR-0012).

## Referencias
- Now in Android: https://github.com/android/nowinandroid
- Skills oficiales de Android: https://github.com/android/skills
- Default de `minSdk` de AndroidX: https://developer.android.com/jetpack/androidx/versions
- Wake Lock requiere contexto seguro: https://developer.mozilla.org/docs/Web/API/Screen_Wake_Lock_API
