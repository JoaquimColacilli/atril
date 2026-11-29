@AGENTS.md

# Claude Code en Atril

## Skills

Usalas en estos momentos. Si alguna no está instalada, instalala en la fase 0 o decilo en el PR y seguí.

| Momento | Skill |
|---|---|
| Revisar el diseño antes de codear (fase 0) | gstack `/plan-eng-review` y `/plan-design-review` |
| Planificar cada fase | superpowers `writing-plans`, después `executing-plans` |
| Lógica pura | superpowers `test-driven-development` |
| .NET, ASP.NET Core, MSBuild, tests, diagnóstico | dotnet/skills: `dotnet`, `dotnet-aspnetcore`, `dotnet-msbuild`, `dotnet-test`, `dotnet-diag` |
| Android (AGP 9, edge-to-edge, Navigation 3, layouts adaptables, rendimiento de Compose, R8) | android/skills |
| Capturas de pantalla | skill de Roborazzi, si está disponible |
| Diseñar la UI antes de codearla (fase 6) | impeccable `/impeccable shape` |
| UI terminada (fases 6 y 7) | impeccable `/impeccable critique`, `audit`, `harden` y `polish`, sobre las capturas de Roborazzi y el código Compose |
| Bugs raros (COM, NSD, SSE) | gstack `/investigate` o superpowers `systematic-debugging` |
| Seguridad (fase 7) | gstack `/cso` |
| Antes de dar algo por terminado | superpowers `verification-before-completion` |
| Revisión del diff antes de mergear | gstack `/review` |
| Comandos destructivos o de git delicados | gstack `/careful` |

No uses `/ship`, `/qa` ni `/design-review` de gstack: el flujo de PR de este repo está en `AGENTS.md` y no hay una web para probar con navegador.

## Forma de trabajar

- Cada sesión toma la próxima fase pendiente de `PLAN.md` y la lleva hasta el merge. Si queda margen, sigue con la siguiente.
- Al empezar una fase, plan corto con la lista de tareas; al terminar, la fila de la fase actualizada.
- Subagentes solo para revisar (`/review`, `/cso`, críticas de diseño) o para búsquedas amplias. El código lo escribís vos.
- Tool calls en paralelo cuando no dependan entre sí.
- Las decisiones que falten las tomás vos con el criterio de los docs y quedan escritas en el PR. Parás solo para lo de "Lo que solo puede hacer Joaco" en `PLAN.md`.
- En una revisión, reportá todos los hallazgos con severidad y confianza, y filtrá en una pasada aparte qué se arregla.
- Respuestas a Joaco: máximo 15 líneas, en español, con lo hecho, lo pendiente y lo que necesitás de él.
- Archivos que escribís (docs, PR bodies): concisos, sin relleno ni repeticiones.
