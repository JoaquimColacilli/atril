# ADR-0004: HTTP + Server-Sent Events como transporte

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
El flujo es unidireccional: el host avisa cambios, la app solo escucha. Hace falta algo simple de depurar, que reconecte bien en Wi-Fi inestable y que tenga buen soporte en .NET 10 y en Android.

## Decisión
REST para consultas puntuales e imágenes, y SSE (`GET /v1/events`) para el estado, con snapshots completos, un evento `ping` cada 15 s sin cambios y reconexión con backoff. El `ping` es un evento con nombre y no un comentario SSE porque `SseItem<T>` de .NET no escribe comentarios; en Android, el timeout de lectura de OkHttp (35 s) detecta la conexión muerta con cualquiera de los dos.

## Opciones consideradas

### A: HTTP + SSE (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Baja |
| Costo | Gratis |
| Escalabilidad | Sobrada (unos pocos clientes) |
| Familiaridad | Alta: es HTTP |

**Pros:** nativo en .NET 10 (`TypedResults.ServerSentEvents`); en Android con `okhttp-sse` de OkHttp 5; se prueba con `curl`; un proxy o firewall lo trata como HTTP común.
**Contras:** si algún día la tablet manda comandos, van por POST aparte (aceptable).

### B: WebSocket
**Pros:** bidireccional. **Contras:** más código de ciclo de vida para un caso que no lo necesita.

### C: SignalR
**Contras:** cliente Java/Kotlin pesado y menos mantenido; protocolo propio.

### D: gRPC streaming
**Contras:** HTTP/2 y tooling de protobuf en las dos puntas por un JSON de 1 KB.

## Trade-offs
Se elige la opción más simple que cumple, sabiendo que sumar comandos en el futuro no obliga a cambiar el transporte del estado.

## Consecuencias
- Más fácil: depurar con `curl -N -H "Authorization: Bearer …" http://ip:47900/v1/events`.
- A revisar: nada.

## Referencias
- `TypedResults.ServerSentEvents`: https://learn.microsoft.com/dotnet/api/microsoft.aspnetcore.http.typedresults.serversentevents
- OkHttp: https://square.github.io/okhttp/
