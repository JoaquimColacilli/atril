# UX/UI

## Para quién y dónde

- **Quien predica** (el usuario principal): adulto mayor, con la tablet apoyada en el atril, a la distancia de un brazo. Mira de reojo entre la congregación y la pantalla. Pasa las diapositivas con su clicker. No toca la tablet durante el culto.
- **Quien opera** (Joaco): deja todo listo antes del culto en la notebook y en la tablet. Prueba primero en su Galaxy S25 Ultra.
- **Ambiente**: iglesia con luz baja o media, proyector detrás del púlpito, Wi-Fi que puede no tener internet.

## Principios

1. **Se entiende de un vistazo.** Lo más grande es la diapositiva actual; después, qué número es y qué viene.
2. **Cero interacción durante el culto.** Nada cambia por un toque accidental. Los controles aparecen solo si se tocan a propósito y se ocultan solos.
3. **Nunca en blanco.** Si se corta la conexión, queda la última diapositiva atenuada con un aviso claro. Nunca un spinner a pantalla completa.
4. **Calmo y oscuro.** Fondo casi negro para no encandilar ni llamar la atención desde los bancos. Movimiento mínimo.
5. **Legible para baja visión.** Atkinson Hyperlegible Next en toda la app, contraste AAA en notas y números, tamaño de notas ajustable.

## Mapa de pantallas (Android)

```mermaid
flowchart LR
    start{¿Hay notebook vinculada?} -->|no| welcome[Bienvenida]
    start -->|sí| live[En vivo]
    welcome --> find[Buscar la notebook]
    welcome --> qr[Escanear código QR]
    find --> code[Ingresar el código]
    qr --> pairing[Conectando]
    code --> pairing
    pairing --> live
    live --> settings[Ajustes]
    settings -->|Desvincular| welcome
```

- **Buscar la notebook**: en Android 17 abre el selector del sistema (no pide permisos). En versiones anteriores muestra la lista propia con las notebooks encontradas. Si en 8 s no aparece nada: "No la encuentro. Probá con el código QR."
- **Permiso de red local** (solo Android 17, solo si se usa QR o IP manual): pantalla previa que explica por qué y después el diálogo del sistema ("Dispositivos cercanos").
- **Escanear código QR**: escáner de Google (no pide permiso de cámara). Si no hay Google Play Services, se ofrece "Ingresar la dirección" (IP y código).

## En vivo

### Tablet horizontal (ancho ≥ 840 dp)

```
┌──────────────────────────────────────────────────────────────────────────┐
│ ● Notebook Iglesia                      18:42                    ⏱ 32:15 │
├───────────────────────────────────────────────┬──────────────────────────┤
│                                               │ SIGUE                    │
│                                               │ ┌──────────────────────┐ │
│                                               │ │                      │ │
│            DIAPOSITIVA ACTUAL                 │ │   siguiente (16:9)   │ │
│              (16:9, máximo)                   │ └──────────────────────┘ │
│                                               │ NOTAS                    │
│                                               │ Leer Juan 3:16 despacio. │
│                                               │ Pausa antes de la        │
│                                               │ pregunta…                │
├───────────────────────────────────────────────┤                          │
│ Diapositiva 6 de 23          Faltan 2 clics   │                          │
└───────────────────────────────────────────────┴──────────────────────────┘
```

- Proporción 65/35. La columna derecha se puede ocultar desde ajustes (entonces la actual ocupa todo).
- "Faltan N clics" solo aparece si la diapositiva tiene animaciones pendientes: avisa que el próximo clic no cambia de diapositiva.

### Teléfono vertical (ancho < 600 dp)

```
┌──────────────────────────┐
│ ● Notebook   18:42 32:15 │
├──────────────────────────┤
│                          │
│    DIAPOSITIVA ACTUAL    │
│                          │
├──────────────────────────┤
│ 6 de 23   Faltan 2 clics │
├────────────┬─────────────┤
│  siguiente │ SIGUE       │
│   (chica)  │ Diapo. 8    │
├────────────┴─────────────┤
│ NOTAS                    │
│ Leer Juan 3:16 despacio… │
└──────────────────────────┘
```

Ancho medio (600–840 dp): igual que la tablet con proporción 60/40 en horizontal, o como el teléfono en vertical.

### Estados

| Estado (`UiState`) | Qué se ve | Texto |
|---|---|---|
| `Connecting` | Logo chico + nombre de la notebook | "Conectando con {notebook}…" |
| `WaitingForPowerPoint` | Ilustración tranquila | "Esperando PowerPoint en la notebook" |
| `WaitingForShow` | Título de la presentación si hay | "Esperando que empiece la presentación" |
| `Live` (`running`) | Layout de arriba | "Diapositiva {n} de {total}" |
| `Live` (`black`) | Actual al 20 % + cartel centrado | "La pantalla está en negro" |
| `Live` (`white`) | Actual al 20 % + cartel | "La pantalla está en blanco" |
| `Live` (`paused`) | Chip en la barra | "En pausa" |
| `Live` (diapositiva oculta) | Chip en el contador | "Diapositiva oculta" |
| `Live` (última) | "Sigue" reemplazado por | "Es la última diapositiva" |
| `Ended` | Última diapositiva atenuada | "Terminó la presentación" |
| `Reconnecting` | Último frame al 40 % + banner arriba | "Reconectando con la notebook…" |
| `Incompatible` | Pantalla de aviso | "Actualizá Atril en la notebook" / "Actualizá esta app" |
| Imagen pendiente | Esqueleto 16:9 con el número grande | "Preparando diapositiva {n}…" |
| Sin notas | Texto atenuado | "Sin notas" |

### Interacción

- Un toque en cualquier parte muestra por 4 s una barra translúcida abajo: A−, A+, mostrar/ocultar siguiente, mostrar/ocultar notas, ajustes. Ningún gesto cambia de diapositiva.
- Notas: scroll vertical; al cambiar de diapositiva vuelven arriba.
- Pantalla siempre encendida con la vista abierta. Modo inmersivo (barras del sistema ocultas, aparecen deslizando).
- Rotación libre por defecto; se puede fijar en ajustes.

## Tokens

### Color (tema oscuro único)

| Token | Valor | Uso |
|---|---|---|
| `background` | `#0A0A0B` | Fondo |
| `surface` | `#141416` | Paneles |
| `surfaceRaised` | `#1C1C1F` | Barra de controles, chips |
| `outline` | `#2A2A2E` | Borde de diapositivas |
| `textPrimary` | `#F4F4F5` | Notas, números (≈ 18:1 sobre fondo) |
| `textSecondary` | `#A1A1AA` | Etiquetas ("SIGUE", "NOTAS") |
| `brand` | `#F2B544` | Ámbar de "lámpara de atril": logo, foco, selección |
| `live` | `#34D399` | Punto de conexión ok |
| `warning` | `#FBBF24` | Reconectando, en pausa |
| `danger` | `#F87171` | Sin conexión |

Modo "Alto contraste" en ajustes: fondo `#000000`, texto `#FFFFFF`, sin grises intermedios.

### Tipografía

Atkinson Hyperlegible Next (Braille Institute, OFL-1.1), empaquetada en la app. Números tabulares (`tnum`) en reloj, cronómetro y contador.

| Rol | Tablet | Teléfono |
|---|---|---|
| Reloj | 32 sp, SemiBold | 22 sp |
| Contador "6 de 23" | 28 sp, SemiBold | 20 sp |
| Etiquetas | 14 sp, Bold, tracking +8 % | 12 sp |
| Notas (default) | 24 sp, interlineado 1,4 | 20 sp |
| Notas (rango) | 16–44 sp en pasos de 2 | 14–36 sp |

### Espaciado, formas y movimiento

- Grilla de 8 dp; márgenes 24 dp en tablet, 16 dp en teléfono.
- Diapositivas con radio 16 dp (tablet) / 12 dp (teléfono), borde de 1 dp `outline`, sin sombras.
- Cambio de diapositiva: fundido de 160 ms (`FastOutSlowInEasing`). Si el sistema tiene las animaciones desactivadas, cambio instantáneo.
- Cambios de estado (banner, chips): 200 ms.

## Accesibilidad

- Contraste ≥ 7:1 en notas, números y textos principales; ≥ 4,5:1 en etiquetas.
- Objetivos táctiles ≥ 48 dp.
- TalkBack: la diapositiva actual se anuncia como "Diapositiva 6 de 23" y, si cambia, se anuncia solo el número (live region educada).
- Respeta el tamaño de fuente del sistema además del ajuste propio.
- Nada depende solo del color: cada estado tiene texto.

## Host de Windows

### Bandeja

| Ícono | Significado | Tooltip |
|---|---|---|
| Atril gris | Esperando PowerPoint | "Atril · Esperando PowerPoint" |
| Atril blanco | PowerPoint abierto, sin show | "Atril · Listo · {n} dispositivos" |
| Atril con punto verde | Show en curso | "Atril · Diapositiva 6 de 23 · {n} dispositivos" |
| Atril con punto ámbar | Preparando diapositivas | "Atril · Preparando 12 de 24" |

- Clic izquierdo: abre "Conectar un dispositivo".
- Menú: Conectar un dispositivo… · Dispositivos vinculados · Iniciar con Windows ✓ · Regenerar diapositivas · Reparar la conexión de red · Abrir registro · Salir.

### Ventana "Conectar un dispositivo" (420 × 600, fija)

```
┌──────────────────────────────────────┐
│ Atril                              ✕ │
│                                      │
│ Conectá la tablet                    │
│ Abrí Atril en la tablet y escaneá    │
│ este código, o elegí esta notebook   │
│ y escribí el número.                 │
│                                      │
│          ┌──────────────┐            │
│          │   (QR 240)   │            │
│          └──────────────┘            │
│                                      │
│            482 913                   │
│        Vence en 9:41 · Renovar       │
│                                      │
│ Red: Wi-Fi Iglesia · 192.168.0.23    │
│ ──────────────────────────────────── │
│ PowerPoint: Domingo 30 de noviembre  │
│ ███████████░░░░ 18 de 24 listas      │
│ ──────────────────────────────────── │
│ 2 dispositivos vinculados · Ver      │
│                              v0.1.0  │
└──────────────────────────────────────┘
```

- Tema claro consistente en Windows 10 y 11 (Segoe UI Variable si existe, si no Segoe UI). No depende del modo oscuro de WinForms, que solo funciona en Windows 11.

| Token (Windows) | Valor | Uso | Contraste sobre blanco |
|---|---|---|---|
| `background` | `#FFFFFF` | Fondo de la ventana | — |
| `surface` | `#F4F4F5` | Bloques (red, PowerPoint, dispositivos) | — |
| `border` | `#E4E4E7` | Separadores | — |
| `text` | `#18181B` | Títulos, código de emparejamiento | 17,7:1 |
| `textSecondary` | `#52525B` | Textos de apoyo | 7,7:1 |
| `brand` | `#92400E` | Links y acentos | 7,1:1 |
| `live` | `#047857` | "En vivo", conexión ok | 5,5:1 |
| `warning` | `#B45309` | Red pública, preparando | 5,0:1 |
| `danger` | `#B91C1C` | Errores | 6,5:1 |
- El código en fuente monoespaciada tabular, agrupado de a 3.

### Primer arranque

1. Aviso propio antes del de Windows: "Para que la tablet vea las diapositivas, Windows te va a pedir permiso. Tocá Sí." → crea la regla de firewall (TCP 47900, perfil privado) con un pedido de elevación.
2. Si la red actual está marcada como pública: "Esta red está como Pública y Windows bloquea la conexión. Cambiala a Privada." con botón que abre la configuración de red.
3. Abre "Conectar un dispositivo".

## Marca

- Nombre: **Atril**. Glifo: un atril simple de línea gruesa, legible a 16 px.
- Ícono adaptable de Android (fondo `#0A0A0B`, glifo ámbar) e ícono monocromo para temas del sistema.
- Ícono de bandeja en 16, 20, 24, 32 y 48 px, con variantes de estado.
