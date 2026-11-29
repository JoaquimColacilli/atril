# ADR-0002: Host de Windows en .NET 10 con WinForms en la bandeja

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
El host corre en una notebook vieja con Windows 10 e Intel HD Graphics, al lado de PowerPoint. Tiene que: engancharse a PowerPoint por COM y recibir sus eventos (eso exige un hilo STA con message loop), servir HTTP y SSE, mostrar un ícono en la bandeja y una ventana chica, e instalarse y actualizarse fácil.

## Decisión
C# sobre .NET 10 (LTS hasta noviembre de 2028), self-contained y ReadyToRun, con WinForms solo para la bandeja y la ventana "Conectar un dispositivo". Kestrel con Minimal APIs para el servidor.

## Opciones consideradas

### A: .NET 10 + WinForms (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Baja: la interop con Office es nativa de la plataforma (interop assemblies, eventos, `IMessageFilter`) |
| Costo | Gratis |
| Recursos | Objetivo < 90 MB de RAM y ~0 % de CPU en reposo; aceptable en la notebook |
| Familiaridad | Alta: C# es muy parecido a Java; Kestrel y Minimal APIs son estándar |

**Pros:** la interop de Office está documentada y probada; SSE nativo (`TypedResults.ServerSentEvents`, nuevo en .NET 10); WinForms trae `NotifyIcon` y es lo más liviano para UI en Windows; soporte LTS.
**Contras:** alrededor de 100 MB instalado (self-contained con ASP.NET Core y WinForms); `Marshal.GetActiveObject` no existe en .NET moderno (se resuelve con P/Invoke); el modo oscuro de WinForms solo funciona en Windows 11 (se usa tema claro propio).

### B: Rust (windows-rs)
**Pros:** binario chico y RAM mínima. **Contras:** sin bindings tipados para el modelo de objetos de PowerPoint; eventos COM con `IConnectionPoint` y un sink `IDispatch` hechos a mano; mucho riesgo para poca ganancia (la diferencia de RAM no cambia nada en esta notebook).

### C: Electron o Tauri
**Pros:** UI web. **Contras:** arrastran un navegador (Chromium o WebView2) para una ventana que casi no se ve; COM igual requiere un módulo nativo.

### D: Python con pywin32
**Pros:** eventos COM simples. **Contras:** empaquetado frágil, runtime pesado, peor experiencia de instalación y actualización.

## Trade-offs
Se cambia un poco de peso en disco y RAM por la interop más robusta y la menor cantidad de código propio en la parte más delicada (COM).

## Consecuencias
- Más fácil: eventos de PowerPoint, servidor HTTP, tests de integración con `WebApplicationFactory`, instalador con Velopack.
- Más difícil: no se puede usar Native AOT (la interop COM integrada y WinForms no lo soportan); hay que ser disciplinado liberando objetos COM.
- A revisar: si la RAM medida en la notebook supera 90 MB, perfilar con las skills de diagnóstico de .NET antes de cambiar de stack.

## Acciones
1. [ ] `global.json` con SDK 10.0.x y `Directory.Build.props` con warnings como errores.
2. [ ] Publicación `win-x64` y `win-x86`, `SelfContained=true`, `PublishReadyToRun=true`, GC de estación de trabajo no concurrente.
