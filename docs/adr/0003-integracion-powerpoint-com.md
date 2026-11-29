# ADR-0003: Leer el estado de PowerPoint por COM en vez de capturar la pantalla

**Estado:** Aceptada; la parte de animaciones la reemplaza ADR-0011 (vista en vivo)
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
Lo que el pastor necesita ver es qué diapositiva está proyectada, cuál viene y sus notas. Hay dos caminos: copiar los píxeles del proyector o preguntarle a PowerPoint.

## Decisión
Un cliente COM externo a PowerPoint que:
- se engancha a la instancia que ya está abierta (nunca abre una nueva),
- usa los eventos del show como disparadores y un ciclo de reconciliación como fuente de verdad,
- exporta cada diapositiva una vez a PNG con `Slide.Export` y la cachea,
- lee las notas del placeholder de cuerpo de `NotesPage`.

## Opciones consideradas

### A: Estado por COM + imágenes exportadas (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Media: hilo STA, `IMessageFilter`, liberación de RCW |
| Costo | Gratis |
| Recursos | Casi nulos durante el show (un JSON por cambio) |
| Familiaridad | Media; está documentado por Microsoft |

**Pros:** muestra la actual, la siguiente y las notas, igual que la Vista Moderador; no codifica video; funciona igual con el clicker, el teclado o el mouse porque observa a PowerPoint.
**Contras:** las animaciones dentro de una diapositiva no se ven paso a paso (se muestra la diapositiva completa y "Faltan N clics"); videos embebidos se ven como su primer cuadro; depende de PowerPoint de Microsoft.

### B: Captura del monitor del proyector (DXGI Desktop Duplication) + streaming
**Pros:** muestra exactamente lo proyectado, de cualquier programa. **Contras:** no da siguiente ni notas; codifica imágenes de forma continua en una notebook débil; no distingue "pantalla en negro".

### C: Complemento dentro de PowerPoint (VSTO u Office.js)
**Contras:** VSTO exige .NET Framework y un despliegue más frágil, y un error puede tumbar PowerPoint en pleno culto; Office.js no expone el estado del show de escritorio que se necesita.

### D: App comercial (ExtraPPT Remote y similares)
**Contras:** paga, cerrada, y no documenta si sigue los cambios hechos con un clicker físico.

## Detalles que no son negociables
- `GetActiveObject` por P/Invoke (`CLSIDFromProgIDEx` + `oleaut32!GetActiveObject`), porque `Marshal.GetActiveObject` solo existe en .NET Framework.
- `SlideShowNextSlide` ocurre justo antes de la transición: el estado se relee después, nunca se usa el del handler.
- `IMessageFilter.RetryRejectedCall` devuelve 150 ms de espera hasta 10 s acumulados, y después cancela (el ciclo siguiente reintenta).
- Regla de un punto: todo objeto intermedio se guarda en variable y se libera con `Marshal.ReleaseComObject` al final de la pasada (`ComScope`).
- Miembros opcionales (`GetClickIndex`, `GetClickCount` y cualquiera que no esté en todas las versiones) por late binding con `IDispatch`, nunca por vtable: no conviene suponer la versión de PowerPoint de la notebook.
- Eventos: primero `+=` sobre la interop embebida; si en .NET 10 no disparan, sink propio con `IConnectionPointContainer` + `Advise`; si tampoco, reconciliación a 250 ms durante el show. Lo que se elija se documenta en un ADR nuevo.

## Trade-offs
Se resigna la fidelidad de animaciones y videos a cambio de la información que de verdad sirve en el púlpito (siguiente y notas) y de no exigirle nada a la notebook durante el culto.

## Consecuencias
- Más fácil: estados como pantalla en negro, diapositiva oculta, fin del show, loop.
- Más difícil: pruebas de integración necesitan PowerPoint instalado (se marcan y se saltean si no está).
- A revisar: si hace falta ver animaciones, sumar como modo opcional la captura del monitor del proyector (opción B) en un ADR nuevo.

## Referencias
- Supplemental remarks de `Marshal.GetActiveObject`: https://learn.microsoft.com/dotnet/fundamentals/runtime-libraries/system-runtime-interopservices-marshal-getactiveobject
- `Application.SlideShowNextSlide`: https://learn.microsoft.com/office/vba/api/powerpoint.application.slideshownextslide
- `Slide.Export`: https://learn.microsoft.com/office/vba/api/powerpoint.slide.export
- `SlideShowView.GetClickIndex`: https://learn.microsoft.com/office/vba/api/powerpoint.slideshowview.getclickindex
- `IMessageFilter::RetryRejectedCall` (valores de retorno): https://learn.microsoft.com/windows/win32/api/objidl/nf-objidl-imessagefilter-retryrejectedcall
- `IMessageFilter` con Office desde otro hilo: https://learn.microsoft.com/archive/blogs/andreww/implementing-imessagefilter-in-an-office-add-in
- Liberación de objetos COM de Office: https://www.think-cell.com/en/resources/kb/0203
