# Atril

Atril muestra en un iPad o en una tablet Android lo que PowerPoint está proyectando: la diapositiva actual, la que sigue y las notas. Está pensado para que quien predica no tenga que darse vuelta para mirar la pantalla.

- **En la notebook** (Windows 10 u 11): Atril vive en la bandeja del sistema, se engancha al PowerPoint abierto y publica el estado en la red local. No toca la proyección.
- **En el iPad** (iPadOS 16.4 o superior): Atril se abre en Safari desde un código QR y se agrega a la pantalla de inicio. No se instala nada de la App Store.
- **En la tablet o el celular** (Android 7 o superior): la app encuentra la notebook, se empareja con un código y muestra la presentación en vivo.

> Estado: en desarrollo. Avance en [PLAN.md](PLAN.md).

```mermaid
flowchart LR
    ppt[PowerPoint] -->|HDMI| proj([Proyector])
    ppt <-->|COM| host[Atril en la notebook]
    host -->|Wi-Fi local| app[Atril en la tablet]
    host -->|Wi-Fi local| web[Atril en el iPad]
```

## Instalación

Los archivos están en [Releases](https://github.com/JoaquimColacilli/atril/releases). `SHA256SUMS.txt` tiene el SHA-256 de cada uno.

1. **Notebook (Windows 10 u 11):** bajá `Atril-<versión>-win-x64-Setup.exe` (o `win-x86` si Windows es de 32 bits: Configuración → Sistema → Acerca de) y abrilo. Si aparece "Windows protegió tu PC", tocá "Más información" y "Ejecutar de todas formas". Aceptá el aviso de Atril y el pedido de permiso de Windows para el firewall. Sin instalar: `Atril-<versión>-win-x64-Portable.zip`.
2. **iPad (iPadOS 16.4 o superior):** en la notebook, clic en el ícono de Atril junto al reloj → "Conectar un dispositivo" → "iPad o navegador". Apuntá la Cámara del iPad al código, abrilo en Safari y seguí los pasos: Compartir → "Agregar a inicio", abrí Atril desde el ícono nuevo y escribí el código de 6 dígitos.
3. **Tablet o celular (Android 7 o superior):** bajá `atril-<versión>.apk`, abrilo y permití instalar apps de esa fuente (una versión nueva se instala encima). En la notebook, "Conectar un dispositivo" → "App de Android"; en la tablet: "Escanear el código QR", "Buscar la notebook" o "Ingresar la dirección" con el código.

## Desarrollo

Requisitos: .NET SDK 10.0.x, JDK 21, Android SDK (API 37.2), Node.js 24, Python 3 con `jsonschema`. PowerPoint es opcional (solo para el adaptador y sus tests).

```powershell
python protocol/validate.py
dotnet test desktop/Atril.slnx --filter "Category!=PowerPoint"
dotnet run --project desktop/tools/Atril.DemoServer -- --pairing-code 123456
cd android; .\gradlew.bat testDebugUnitTest :app:installDebug
cd web; npm ci; npm run lint; npm test; npm run build; npm run e2e
```

El host embebe `web/dist` solo si existe: sin `npm run build`, `/` da 404 y el resto anda igual.

El release local se arma con `.\tools\release.ps1 -Version <x.y.z>` (la primera vez, con `-CreateKeystore`). El resto de los comandos y las reglas de trabajo están en [AGENTS.md](AGENTS.md).

## Documentación

- [Plan](PLAN.md)
- [Arquitectura](docs/architecture.md)
- [Protocolo](docs/protocol.md)
- [UX/UI](docs/ux.md)
- [Pruebas](docs/testing.md)
- [Investigación](docs/research.md)
- [Decisiones (ADR)](docs/adr/)
- [Prompt del agente](docs/agent/PROMPT.md)

## Terceros

- Atkinson Hyperlegible Next (Braille Institute): SIL Open Font License 1.1.
- Las diapositivas de `desktop/assets/demo/` son de prueba y se generaron para este repo.
