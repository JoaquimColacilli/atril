# ADR-0001: Monorepo con dos apps y un contrato compartido

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
Hay dos programas que tienen que evolucionar juntos: el host de Windows y la app de Android. Lo que los une es el protocolo. Un cambio de protocolo sin el cambio correspondiente del otro lado rompe el producto.

## Decisión
Un solo repo con `desktop/`, `android/`, `protocol/` y `docs/`. El protocolo se define una vez (JSON Schema + fixtures) y las dos apps lo verifican con tests de contrato. Una sola versión (tag `vX.Y.Z`) para las dos apps.

## Opciones consideradas

### A: Monorepo con contrato compartido (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Baja: un CI con jobs por app |
| Costo | Ninguno |
| Escalabilidad | Suficiente para un producto chico |
| Familiaridad | Alta |

**Pros:** cambios de protocolo atómicos (un PR toca host, app y schema); un release con todos los instaladores; un solo lugar para docs y ADRs.
**Contras:** el CI corre jobs que quizás no hacen falta (se filtra por rutas).

### B: Dos repos
**Pros:** CI más simple por repo. **Contras:** versionar el contrato aparte; PRs coordinados; releases desfasados.

### C: Una sola base de código multiplataforma (KMP, Flutter o Tauri para las dos)
**Pros:** UI y modelos compartidos. **Contras:** el host necesita COM de Windows con eventos y un hilo STA, donde ninguna de estas opciones es de primera; agrega peso en una notebook vieja.

## Trade-offs
Se prioriza la coherencia del contrato por sobre la independencia de despliegue, que acá no aporta nada.

## Consecuencias
- Más fácil: cambiar el protocolo, revisar, publicar.
- Más difícil: nada relevante.
- A revisar: si aparece un tercer cliente (iPad, web), el contrato ya está listo para sumarlo.

## Acciones
1. [ ] `ci.yml` con filtros por ruta (`desktop/**`, `android/**`, `protocol/**`).
2. [ ] Tests de contrato en ambas apps que lean `protocol/v1/fixtures`.
