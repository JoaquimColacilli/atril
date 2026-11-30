# ADR-0008: Seguridad de v1 — LAN, token y TLS diferido

**Estado:** Aceptada. ADR-0012 suma la cookie `atril_token` para el cliente web y el chequeo de `Origin` en `POST` y `DELETE`.
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
La red de una iglesia es compartida. El contenido que viaja son diapositivas y notas de un sermón: bajo impacto si alguien de la misma red lo ve. Lo que sí importa es que nadie de afuera de la LAN pueda llegar y que un desconocido de la misma red no pueda engancharse sin el código que solo se ve en la notebook.

## Decisión (v1)
- Solo LAN: el host rechaza IPs que no sean privadas, link-local o loopback. La regla de firewall vale en todos los perfiles (privado, público y dominio) pero solo desde la subred local (`remoteip=localsubnet`): la red de la iglesia puede figurar como Pública y no se cambia. La seguridad sigue en el código de 6 dígitos y en el token; la categoría de la red queda como dato en `--diagnose` (Joaco, 29/11/2026).
- Emparejamiento con código de 6 dígitos visible solo en la pantalla de la notebook, de un solo uso, 10 minutos, 5 intentos cada 5 minutos por IP.
- Token bearer de 256 bits; el host guarda solo el hash; revocable desde la notebook y desde la app.
- HTTP sin TLS en v1.

## Opciones consideradas

### A: LAN + código + token, sin TLS (elegida para v1)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Baja |
| Riesgo residual | Alguien en la misma red podría leer el tráfico y el token, y ver diapositivas y notas |
| Costo | Gratis |

### B: HTTPS con certificado autofirmado y pinning por QR (como LocalSend)
**Pros:** cifra todo y evita MITM si el fingerprint viaja en el QR. **Contras:** más piezas (generación del certificado, pinning en OkHttp, rotación) y más puntos de falla para el primer release. Queda como v2.

### C: Sin autenticación
**Contras:** cualquiera en la red ve las notas.

## Consecuencias
- En Android hace falta permitir tráfico en claro: `network_security_config` con `cleartextTrafficPermitted` solo donde corresponde y documentado.
- A revisar en v2: opción B, con el fingerprint del certificado en el QR y en el TXT de DNS-SD.

## Referencias
- Diseño de LocalSend (HTTPS con fingerprint): https://github.com/localsend/protocol
