# ADR-0011: Vista en vivo con captura de la ventana del show

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco
**Reemplaza:** la parte de ADR-0003 sobre animaciones y, en ADR-0009, la decisión de no escuchar eventos
**Actualizada por:** ADR-0013 (la captura se recorta al rectángulo de la diapositiva)

## Contexto
Con PowerPoint real, la diapositiva exportada (`Slide.Export`) muestra todas las animaciones aplicadas: el pastor no ve qué apareció ya en el proyector. Hace falta ver las dos cosas: lo que se proyecta, paso a paso, y la diapositiva completa.

## Decisión
- **Solo cuando algo cambia.** Disparan una captura `SlideShowNextSlide`, `SlideShowNextClick`, `SlideShowOnNext`, `SlideShowOnPrevious` y cualquier cambio de diapositiva, clic o estado que vea la reconciliación. Nada de streaming continuo.
- **Eventos en un STA propio**, de prioridad normal, que solo cuenta, libera los argumentos y avisa al actor de PowerPoint (que relee el estado a los 40 ms). Así PowerPoint nunca espera a un hilo ocupado o relegado: era el motivo de ADR-0009. La reconciliación sigue siendo la fuente de verdad.
- **Qué se captura:** solo el rectángulo de `SlideShowWindow.HWND`, en píxeles físicos (`DwmGetWindowAttribute` con `DWMWA_EXTENDED_FRAME_BOUNDS`, que leen el actor STA), y solo con el show en `running` o `paused`. En negro, blanco o fin no se captura.
- **Cómo:** `BitBlt` del DC de pantalla con `SRCCOPY | CAPTUREBLT`, desde un hilo propio de prioridad baja con DPI por monitor (`SetThreadDpiAwarenessContext`). JPEG calidad 85, hasta 1600 px de ancho, con System.Drawing, fuera del STA. Las últimas 10 capturas quedan en memoria y se sirven en `/v1/live/{captureId}.jpg`.
- **Cuándo:** primera captura a los 150 ms del disparador y después cada 120 ms. El snapshot del cambio sale con la primera captura, así número, clics e imagen coinciden; si no hay captura, sale a los 300 ms con `screen: null` (el plazo cuenta desde el primer cambio sin publicar, para que una ráfaga de clics no lo estire). La definitiva sale cuando dos capturas seguidas tienen la misma huella (promedios de una grilla de 64×36, a 6 bits por canal) o a los 4 s. Un disparador nuevo cancela la secuencia. Los tiempos se ajustan con lo que mida `--self-test` en la notebook.
- **Captura negra:** si sale toda negra con el show corriendo no se publica (la app muestra "Sin vista en vivo") y `--self-test` lo informa. Recién ahí se suma Desktop Duplication (DXGI) como segundo método.
- **Sin `Windows.Graphics.Capture`:** en Windows 10 dibuja un borde amarillo que se vería en el proyector.

## Opciones consideradas

### A: Captura de la ventana del show al cambiar (elegida)
**Pros:** muestra exactamente lo proyectado, paso a paso; CPU solo después de un cambio; COM sigue dando estado, siguiente y notas. **Contras:** una animación automática que arranca después de que la imagen quedó quieta no se ve hasta el próximo cambio; un video o un loop se sigue solo 4 s; si algo tapa la ventana del show (una notificación), sale en la captura.

### B: Streaming continuo del monitor (DXGI)
**Contras:** codifica todo el tiempo en una notebook débil, para lo que A resuelve con pocas capturas.

### C: `Windows.Graphics.Capture`
**Contras:** borde amarillo en Windows 10, en pleno proyector.

### D: Exportar cada paso de animación
**Contras:** PowerPoint no lo expone por COM.

## Dependencias
- System.Drawing (GDI+) para el JPEG: viene con el framework de escritorio de Windows que la App ya usa por WinForms; no es un paquete nuevo.
- GDI y DWM por P/Invoke generado con CsWin32 (ya en uso).
- DXGI solo si `--self-test` muestra capturas negras en la notebook; se documenta acá cuando se sume.

## Consecuencias
- Más fácil: la app muestra "EN PANTALLA" y "COMPLETA" lado a lado; el contrato suma `show.current.screen` de forma compatible.
- Más difícil: un hilo de captura y otro de eventos más en el host; el presupuesto (CPU media < 2 % y sin picos > 15 % durante los clics, sin trabar animaciones) se mide con `--self-test` en la notebook.

## Referencias
- `DwmGetWindowAttribute`: https://learn.microsoft.com/windows/win32/api/dwmapi/nf-dwmapi-dwmgetwindowattribute
- `BitBlt` y `CAPTUREBLT`: https://learn.microsoft.com/windows/win32/api/wingdi/nf-wingdi-bitblt
- `SetThreadDpiAwarenessContext`: https://learn.microsoft.com/windows/win32/api/winuser/nf-winuser-setthreaddpiawarenesscontext
- `Application.SlideShowNextClick`: https://learn.microsoft.com/office/vba/api/powerpoint.application.slideshownextclick
