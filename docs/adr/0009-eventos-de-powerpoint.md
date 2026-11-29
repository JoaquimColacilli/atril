# ADR-0009: Sin eventos COM en el MVP; reconciliación a 250 ms

**Estado:** Reemplazada en parte por ADR-0011: desde v0.1.1 los eventos se escuchan en un STA propio, solo como disparadores de captura
**Fecha:** 2026-11-29
**Decide:** el agente, con la revisión de ingeniería del MVP

## Contexto
ADR-0003 pedía probar primero el `+=` sobre los eventos de la interop, después un sink propio, y elegir con un spike. La PC de Joaco no tiene PowerPoint, así que el spike no se puede correr antes de la iglesia. Además, PowerPoint entrega los eventos de connection point con llamadas sincrónicas: si el hilo STA de Atril está ocupado (escribiendo el log, moviendo un PNG, en una pausa del GC o relegado por la prioridad `BelowNormal`), PowerPoint espera y el clicker se demora. Con la reconciliación pasa al revés: Atril espera a PowerPoint y nunca PowerPoint a Atril.

## Decisión
- El host del MVP no se suscribe a eventos de PowerPoint. La reconciliación es la única fuente de estado: cada 250 ms con un show abierto y cada 2 s sin show.
- `Atril.exe --self-test` sí se suscribe (con `+=` sobre `EApplication_Event`), cuenta los eventos que llegan y mide la latencia `View.Next()` → snapshot con y sin eventos. Con ese informe de la notebook se decide en un ADR nuevo si v0.2 suma eventos.

## Opciones consideradas

### A: Solo reconciliación a 250 ms (elegida)
**Pros:** ningún camino de PowerPoint depende de Atril; un solo mecanismo, fácil de razonar y de probar con fakes. **Contras:** hasta 250 ms más de latencia (presupuesto: 300 ms p95) y unas ocho llamadas COM cada 250 ms durante el show.

### B: `+=` sobre la interop embebida
**Contras:** PowerPoint espera al STA de Atril en cada evento; no se puede verificar antes de la iglesia.

### C: Sink propio con `IConnectionPointContainer`
**Contras:** el mismo problema de B, con más código COM sin probar.

## Consecuencias
- Más fácil: el adaptador es un loop de lectura; un evento perdido no existe.
- Más difícil: la latencia queda atada al período; si el self-test muestra que no alcanza, se evalúa B en un STA propio que solo marque un flag.

## Referencias
- `Application.SlideShowNextSlide`: https://learn.microsoft.com/office/vba/api/powerpoint.application.slideshownextslide
- `IMessageFilter`: https://learn.microsoft.com/windows/win32/api/objidl/nn-objidl-imessagefilter
