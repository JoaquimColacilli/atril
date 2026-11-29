# ADR-0005: Descubrimiento por DNS-SD y emparejamiento con código

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
La tablet tiene que encontrar la notebook sin que nadie escriba IPs, en una red que puede bloquear multicast o no tener internet. Desde Android 17 (API 37), las apps que apuntan a esa versión necesitan el permiso `ACCESS_LOCAL_NETWORK` para hablar con la LAN, salvo que el usuario elija el dispositivo en el selector del sistema.

## Decisión
- **Host:** anuncia `_atril._tcp` con `DnsServiceRegister` (API nativa de Windows 10 1903+, usa el responder mDNS del sistema).
- **Android 17+:** "Buscar la notebook" usa `DiscoveryRequest.FLAG_SHOW_PICKER`; el sistema muestra el selector y la app queda autorizada a hablar solo con ese dispositivo, sin pedir permisos. Las siguientes veces usa `FLAG_USER_APPROVED_ONLY` y `checkPermissionForService`.
- **Android 14–16:** lista propia con `registerServiceInfoCallback(DiscoveryRequest)`.
- **Android 6–13:** `discoverServices` + resolución, con `MulticastLock` si las T-extensions son < 7.
- **Plan B en todas:** QR (`atril://pair?...`) o IP manual. En Android 17 ese camino pide `ACCESS_LOCAL_NETWORK` con una pantalla previa que explica por qué.
- **Emparejamiento:** código de 6 dígitos de un solo uso (10 min) → token bearer de 256 bits guardado como hash en el host.

## Opciones consideradas

### A: DNS-SD del sistema + selector de Android 17 + QR (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Media (ramas por versión de Android) |
| Costo | Gratis |
| Privacidad | La mejor disponible: en Android 17 no hace falta permiso amplio |
| Familiaridad | Media |

### B: Multicast UDP propio (como LocalSend)
**Pros:** independiente del responder mDNS. **Contras:** en Android 17 exige el permiso amplio siempre; en Windows abre otro puerto y otra regla de firewall.

### C: Solo IP manual
**Contras:** mala experiencia para un usuario mayor; la IP cambia con DHCP.

## Trade-offs
Se acepta más código de compatibilidad en Android a cambio de que el caso normal sea "tocar Buscar y elegir la notebook".

## Consecuencias
- El cliente nunca guarda IPs como fuente de verdad: guarda `host.id` y re-resuelve; la IP es solo un atajo.
- El cliente HTTP se ata a la `Network` del servicio resuelto (`network.socketFactory`) para no salir por datos móviles.
- Samsung con Android 17: si el selector falla, se cae al permiso `ACCESS_LOCAL_NETWORK` (grupo "Dispositivos cercanos").

## Referencias
- Permiso de red local: https://developer.android.com/privacy-and-security/local-network-permission
- Cambios de Android 17: https://developer.android.com/about/versions/17/behavior-changes-17
- `NsdManager`: https://developer.android.com/reference/android/net/nsd/NsdManager
- `DnsServiceRegister`: https://learn.microsoft.com/windows/win32/api/windns/nf-windns-dnsserviceregister
- Protocolo de LocalSend (referencia de descubrimiento en LAN): https://github.com/localsend/protocol
