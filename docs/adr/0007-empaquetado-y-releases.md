# ADR-0007: Instaladores con Velopack y APK firmado en GitHub Releases

**Estado:** Aceptada
**Fecha:** 2026-11-29
**Decide:** Joaco

## Contexto
Joaco quiere un release con sus instaladores: algo que se instale en la notebook de la iglesia con doble clic y un APK para el celular y la tablet. Sin Play Store.

## Decisión
- **Windows:** Velopack (`vpk pack`) genera `Setup.exe`, un portable y los paquetes de actualización. Instalación por usuario, sin admin, con hooks para crear y borrar datos. Se publican `win-x64` y `win-x86`.
- **Android:** APK de release firmado con una keystore propia (fuera del repo, secretos en GitHub Actions), minificado con R8.
- **Versión única:** el tag `vX.Y.Z` define la versión de ambas. `versionCode = X * 1_000_000 + Y * 1_000 + Z`.
- **Workflow `release.yml`** por tag: compila, firma, genera `SHA256SUMS.txt` y crea el release con notas automáticas.
- **Actualizaciones automáticas:** el host trae el código de actualización de Velopack apuntando a GitHub Releases, apagado mientras el repo sea privado (los assets de un repo privado no se pueden bajar sin token y no se embebe ninguno).

## Opciones consideradas

### A: Velopack (elegida)
| Dimensión | Evaluación |
|---|---|
| Complejidad | Baja: un comando en CI |
| Costo | Gratis, open source |
| Actualizaciones | Incluidas, con deltas |
| Familiaridad | Nueva, documentación buena |

### B: Inno Setup
**Pros:** clásico y estable. **Contras:** las actualizaciones hay que hacerlas a mano.

### C: WiX (MSI)
**Contras:** más complejo, pensado para despliegues corporativos.

### D: MSIX
**Contras:** exige certificado de firma confiable para instalar sin fricción.

## Consecuencias
- El instalador no está firmado: SmartScreen muestra "Windows protegió tu PC" → "Más información" → "Ejecutar de todas formas". Firmar (por ejemplo con Azure Trusted Signing) queda para después.
- Sin la keystore no se pueden publicar actualizaciones del APK. Joaco decidió (29/11/2026) guardarla solo en su PC (`%USERPROFILE%\.atril`), sin copia externa: si se pierde, la app se desinstala, se instala la nueva y se vuelve a emparejar.
- Si el repo pasa a público, se prende la actualización automática del host y se puede usar Obtainium en la tablet.

## Actualización (29/11/2026, MVP)
v0.1.0 se publica con `tools/release.ps1` desde la PC de Joaco: firma el APK con la keystore de `%USERPROFILE%\.atril\`, arma Setup.exe y portable `win-x64` y `win-x86` con `desktop/tools/pack.ps1`, genera `SHA256SUMS.txt` y crea el release con `gh release create`. `release.yml` y los secretos de la keystore en GitHub quedan para después del MVP; el resto de la decisión sigue igual.

## Referencias
- Velopack: https://github.com/velopack/velopack
