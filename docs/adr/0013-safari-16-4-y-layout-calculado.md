# ADR-0013: Safari 16.4 como mínimo y layout calculado en tablet y iPad

**Estado:** Aceptada
**Fecha:** 2026-11-30
**Decide:** Joaco
**Actualiza:** ADR-0012 (el cliente web apuntaba a Safari 12) y ADR-0011 (la captura se recorta a la diapositiva)

## Contexto
El iPad real es de 10,2", con pantalla 4:3 e iPadOS 26. En 70/30 con COMPLETA grande la pantalla se cortaba: SIGUE a medias, NOTAS casi sin lugar, sin scroll y con espacio negro sin usar. Los marcos eran 16:9 fijos aunque la presentación fuera 4:3, y la captura de EN PANTALLA llegaba con barras negras. Con el objetivo de Safari 12 no había `aspect-ratio`, `gap` de flex ni container queries para resolverlo con CSS.

## Decisión
- **Safari 16.4 como mínimo:** `build.target` y `cssTarget` `safari16.4`, `lib` ES2022 y `browserslist` `safari >= 16.4, ios_saf >= 16.4` para `eslint-plugin-compat`. Se pueden usar `aspect-ratio`, `gap`, container queries y `dvh`.
- **Layout calculado:** una función pura recibe el área, la proporción de la presentación, los pesos del modo y las alturas medidas del contador y de los encabezados. Devuelve dónde va cada marco, el contador con SIGUE y el zoom, y NOTAS. Es la misma en `web/src/layout.ts` y en `SlideLayout.kt`, con sus tests. En Android se usa en tablets; el teléfono scrollea.
- **Zoom con botones:** un reductor puro (`zoom.ts` y `ZoomState.kt`) con niveles de 1× a 3× y movimiento con tope en los bordes, aplicado con una transformación sobre la imagen del panel marcado.
- **Recorte en el host:** `ScreenTarget.FitSlide` recorta la ventana del show al rectángulo de la diapositiva antes de capturar.

## Opciones consideradas

### A: Seguir con Safari 12 y resolverlo con flex y medidas en JavaScript
**Contras:** sin `aspect-ratio` ni `gap`, cada marco necesita cálculos y medidas propias; el problema del corte seguía.

### B: Layout calculado con Safari 16.4 (elegida)
**Pros:** un solo cálculo probado con tests en las dos plataformas; Playwright verifica la matriz de tamaños. **Contras:** un iPad con iPadOS anterior a 16.4 ya no está soportado.

## Consecuencias
- Más fácil: la regla "todo entra sin scroll" se prueba con tests de la función y con Playwright en cinco tamaños de iPad, 4:3 y 16:9.
- Más difícil: el layout de la tablet ya no es solo flex; cambiar un tamaño fijo (encabezado, SIGUE, zoom) exige tocar las constantes en las dos plataformas.

## Referencias
- Container queries (Safari 16): https://webkit.org/blog/13152/webkit-features-in-safari-16-0/
- Unidades `dvh` (Safari 15.4): https://webkit.org/blog/12445/new-webkit-features-in-safari-15-4/
