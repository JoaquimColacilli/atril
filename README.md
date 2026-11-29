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

Cuando haya un release:

1. **Notebook:** bajá `Atril-win-x64-Setup.exe` desde Releases (o `Atril-win-x86-Setup.exe` si Windows es de 32 bits) y abrilo. Si aparece "Windows protegió tu PC", tocá "Más información" y "Ejecutar de todas formas". Aceptá el pedido de Windows para el firewall.
2. **Tablet:** bajá `atril-<versión>.apk`, abrilo y permití la instalación.
3. **Conectar:** en la notebook, clic en el ícono de Atril → "Conectar un dispositivo". En la tablet, "Buscar la notebook" o "Escanear código QR".

## Desarrollo

Requisitos: .NET SDK 10.0.x, JDK 21, Android SDK (API 37) y emulador, Python 3 con `jsonschema`. PowerPoint es opcional (solo para el adaptador y sus tests).

```powershell
python protocol/validate.py
dotnet test desktop/Atril.slnx --filter "Category!=PowerPoint"
dotnet run --project desktop/tools/Atril.DemoServer -- --pairing-code 123456
cd android; .\gradlew.bat testDebugUnitTest :app:installDebug
```

El resto de los comandos y las reglas de trabajo están en [AGENTS.md](AGENTS.md).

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
