# Atril

Atril muestra en una tablet Android lo que PowerPoint está proyectando: la diapositiva actual, la que sigue y las notas. Está pensado para que quien predica no tenga que darse vuelta para mirar la pantalla.

- **En la notebook** (Windows 10 u 11): Atril vive en la bandeja del sistema, se engancha al PowerPoint abierto y publica el estado en la red local. No captura la pantalla ni toca la proyección.
- **En la tablet o el celular** (Android 7 o superior): la app encuentra la notebook, se empareja con un código y muestra la presentación en vivo.

> Estado: en desarrollo. Avance en [PLAN.md](PLAN.md).

```mermaid
flowchart LR
    ppt[PowerPoint] -->|HDMI| proj([Proyector])
    ppt <-->|COM| host[Atril en la notebook]
    host -->|Wi-Fi local| app[Atril en la tablet]
```

## Instalación

Los archivos están en [Releases](https://github.com/JoaquimColacilli/atril/releases). `SHA256SUMS.txt` tiene el SHA-256 de cada uno.

1. **Notebook (Windows 10 u 11):** bajá `Atril-<versión>-win-x64-Setup.exe` (o `win-x86` si Windows es de 32 bits: Configuración → Sistema → Acerca de) y abrilo. Si aparece "Windows protegió tu PC", tocá "Más información" y "Ejecutar de todas formas". Aceptá el aviso de Atril y el pedido de permiso de Windows para el firewall. Si la red figura como Pública, cambiala a Privada. Sin instalar: `Atril-<versión>-win-x64-Portable.zip`.
2. **Tablet o celular (Android 7 o superior):** bajá `atril-<versión>.apk`, abrilo y permití instalar apps de esa fuente.
3. **Conectar:** en la notebook, clic en el ícono de Atril junto al reloj → "Conectar un dispositivo". En la tablet: "Escanear el código QR", "Buscar la notebook" o "Ingresar la dirección" con el código.

## Desarrollo

Requisitos: .NET SDK 10.0.x, JDK 21, Android SDK (API 37.2), Python 3 con `jsonschema`. PowerPoint es opcional (solo para el adaptador y sus tests).

```powershell
python protocol/validate.py
dotnet test desktop/Atril.slnx --filter "Category!=PowerPoint"
dotnet run --project desktop/tools/Atril.DemoServer -- --pairing-code 123456
cd android; .\gradlew.bat testDebugUnitTest :app:installDebug
```

El release local se arma con `.	oolselease.ps1 -Version <x.y.z>` (la primera vez, con `-CreateKeystore`). El resto de los comandos y las reglas de trabajo están en [AGENTS.md](AGENTS.md).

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
