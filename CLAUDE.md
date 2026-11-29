@AGENTS.md

# Claude Code en Atril

## Skills

Usalas en estos momentos. Si alguna no está instalada, decilo en el PR y seguí.

| Momento | Skill |
|---|---|
| Planificar cada hito | superpowers `writing-plans`, después `executing-plans` |
| Lógica pura | superpowers `test-driven-development` |
| .NET, ASP.NET Core, MSBuild, tests, diagnóstico | dotnet/skills: `dotnet`, `dotnet-aspnetcore`, `dotnet-msbuild`, `dotnet-test`, `dotnet-diag` |
| Android (AGP 9, edge-to-edge, Navigation 3, layouts adaptables, rendimiento de Compose, R8) | android/skills |
| Capturas de pantalla | skill de Roborazzi |
| Diseñar la UI antes de codearla (hito 4) | impeccable `/impeccable shape` |
| UI terminada (hito 7) | impeccable `/impeccable critique` y `polish`, sobre las capturas de Roborazzi y el código Compose |
| Bugs raros (COM, NSD, SSE) | gstack `/investigate` o superpowers `systematic-debugging` |
| Antes de dar algo por terminado | superpowers `verification-before-completion` |
| Revisión del diff y seguridad antes de mergear (hito 8) | gstack `/review` y `/cso` |
| Comandos destructivos o de git delicados | gstack `/careful` |

No uses `/ship`, `/qa` ni `/design-review` de gstack: el flujo de PR de este repo está en `AGENTS.md` y no hay una web para probar con navegador.

## Forma de trabajar

- MVP: cada sesión sigue con el próximo hito pendiente de `PLAN.md` en la rama `feature/mvp`. El merge es uno solo, al final.
- Al empezar un hito, plan corto con la lista de tareas; al terminarlo, la fila del hito actualizada.
- Subagentes solo para el `/review` y el `/cso` del final. El código lo escribís vos.
- Tool calls en paralelo cuando no dependan entre sí.
- Las decisiones que falten las tomás vos con el criterio de los docs y quedan escritas en el PR. No parás para pedir confirmaciones: solo por UAC, avisos del firewall, el emparejamiento del celular o el backup de la keystore.
- En una revisión, reportá todos los hallazgos con severidad y confianza, y filtrá en una pasada aparte qué se arregla.
- Respuestas a Joaco: máximo 15 líneas, en español, con lo hecho, lo pendiente y lo que necesitás de él.
- Archivos que escribís (docs, PR bodies): concisos, sin relleno ni repeticiones.
