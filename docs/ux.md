# UX/UI

## Para quién y dónde

- **Quien predica** (el usuario principal): adulto mayor, con la tablet apoyada en el atril, a la distancia de un brazo. Mira de reojo entre la congregación y la pantalla. Pasa las diapositivas con su clicker. No toca la tablet durante el culto.
- **Quien opera** (Joaco): deja todo listo antes del culto en la notebook y en la tablet. Prueba primero en su Galaxy S25 Ultra.
- **Ambiente**: iglesia con luz baja o media, proyector detrás del púlpito, Wi-Fi que puede no tener internet.

## Principios

1. **Se entiende de un vistazo.** Lo más grande es la diapositiva actual; después, qué número es y qué viene.
2. **Cero interacción durante el culto.** Nada cambia por un toque o un roce. Los controles aparecen solo con una pulsación larga y se ocultan solos.
3. **Nunca en blanco.** Si se corta la conexión o termina la presentación, quedan la última diapositiva y sus notas con un aviso claro. Nunca un spinner a pantalla completa.
4. **Calmo y oscuro.** Fondo casi negro para no encandilar ni llamar la atención desde los bancos. Movimiento mínimo.
5. **Legible para baja visión.** Atkinson Hyperlegible Next en toda la app, contraste AAA en notas y números, zoom de la diapositiva y tamaño de notas ajustable en los Ajustes de Android.
6. **La proyección manda.** Mientras hay una presentación en curso, Atril nunca le quita el foco a PowerPoint: el clicker es un teclado y sus teclas van a la ventana activa.

## Mapa de pantallas (Android)

```mermaid
flowchart LR
    start{¿Hay notebook vinculada?} -->|no| welcome[Bienvenida]
    start -->|sí| connecting[Conectando]
    connecting --> live[En vivo]
    connecting -->|15 s sin respuesta| notfound[No encuentro la notebook]
    welcome --> qr[Escanear código QR]
    welcome --> address[Ingresar la dirección]
    welcome --> find[Buscar la notebook]
    find --> code[Ingresar el código]
    qr --> pairing[Vinculando]
    address --> pairing
    code --> pairing
    pairing --> live
    notfound --> qr
    notfound --> address
    live --> settings[Ajustes]
    settings -->|Desvincular| welcome
```

- **Buscar la notebook** (hito 6; si no existe, el botón no aparece): en Android 17 abre el selector del sistema (no pide permisos). En versiones anteriores muestra la lista propia con las notebooks encontradas. Si en 8 s no aparece nada: "No la encuentro. Probá con el código QR."
- **Permiso de red local** (solo Android 17, cuando la app habla con la notebook sin el selector: QR, dirección, o selector que falla): pantalla previa que explica por qué y después el diálogo del sistema ("Dispositivos cercanos").
- **Escanear código QR**: escáner de Google (no pide permiso de cámara). Antes de abrirlo la app comprueba el módulo y, si falta, pide la descarga. Cancelar no muestra nada; módulo ausente, error o QR ajeno muestran su mensaje y dejan a mano "Ingresar la dirección". Nunca se cierra la app.
- **Después de un cierre inesperado**: al abrir, un aviso discreto abajo, "Atril se cerró por un error la última vez.", con "Copiar informe" (copia la traza para mandársela a Joaco) y "Cerrar".
- **Ingresar la dirección**: dirección IP de la notebook y código.

### Textos de conexión

| Pantalla o caso | Texto |
|---|---|
| Bienvenida | "Conectá esta tablet con la notebook" / "En la notebook, hacé clic en el ícono de Atril que está junto al reloj." Botones: "Escanear el código QR", "Ingresar la dirección" y, si existe, "Buscar la notebook" |
| Ingresar la dirección | Campo "Dirección" (ayuda: "Está en la ventana de la notebook, por ejemplo 192.168.0.23") y campo "Código" (numérico, agrupado de a 3; se envía al completarlo). El puerto se escribe solo si no es 47900: "192.168.0.23:48000" |
| Vinculando | "Vinculando con {notebook}…" |
| Código incorrecto o vencido (401) | "Ese código no sirve. Puede estar mal escrito o vencido: en la notebook tocá Renovar y escribí el nuevo." |
| Demasiados intentos (429) | "Demasiados intentos. Probá de nuevo en {m:ss}." |
| Sin respuesta | "No pude llegar a la notebook. Fijate que la tablet y la notebook estén en la misma red Wi-Fi." |
| Red que no es local (403) | "Esta red no es una red local. Conectá la tablet al Wi-Fi de la notebook." |
| QR ajeno | "Este código QR no es de Atril." |
| Escáner no disponible | "El lector de QR no está disponible: necesita Google Play y, la primera vez, internet para descargarse. Mientras tanto, ingresá la dirección y el código." |
| Escáner con error | "No se pudo abrir el lector de QR. Probá de nuevo o usá Ingresar la dirección." |
| Antes del permiso | "Para hablar con la notebook, Android necesita el permiso Dispositivos cercanos." + "Continuar" |
| Permiso negado | "Sin ese permiso la tablet no puede conectarse con la notebook." + "Probar de nuevo"; si quedó negado para siempre, "Abrir Ajustes de Android" |
| Deep link con otra notebook vinculada | "¿Conectar con {notebook}? Esta tablet deja de estar vinculada con {anterior}." + "Conectar" / "Cancelar" |
| Deep link con la misma notebook vinculada | "¿Volver a vincular esta tablet con {notebook} ({ip})?" + "Conectar" / "Cancelar". Un link de afuera nunca re-vincula sin preguntar |

La app decide por el `type` del problema, nunca por su `title` o `detail`.

## En vivo

### Tablet y iPad

```
┌──────────────────────────────────────────────────────────────────────────┐
│ ● Notebook Iglesia                      18:42                    ⏱ 32:15 │
├──────────────────────────────────────────────────────────────────────────┤
│ EN PANTALLA [50/50|70/30|⤢]   COMPLETA               [50/50|▓70/30▓|⤢]  │
│ ┌──────────────────┐          ┌───────────────────────────────────────┐  │
│ │ lo que se        │          │                                       │  │
│ │ proyecta         │          │ la diapositiva completa, grande       │  │
│ └──────────────────┘          │                                       │  │
│ Diapositiva 6 de 23           └───────────────────────────────────────┘  │
│ Faltan 2 clics                NOTAS                                      │
│ SIGUE                         Leer Juan 3:16 despacio.                   │
│ ┌────────────┐                Pausa antes de la pregunta…                │
│ │ siguiente  │ [−] 1× [+]     Siguen más notas ↓                         │
│ └────────────┘                                                           │
└──────────────────────────────────────────────────────────────────────────┘
```

- Arriba, los dos marcos, siempre los dos aunque muestren lo mismo y lo más grandes posible. Por defecto van 50/50; cada uno tiene su selector de modo (ver "Modos de vista").
- Debajo del panel angosto: "Diapositiva 6 de 23" con "Faltan 2 clics", SIGUE (la miniatura entera, de al menos 120 de alto) y los controles de zoom. Debajo del ancho: NOTAS. En 50/50, el primer grupo va a la izquierda y NOTAS a la derecha. SIGUE y el zoom van uno al lado del otro si entran; si no, el zoom va debajo.
- Todo entra sin scroll y sin cortar nada. Si falta alto, las diapositivas se achican lo justo para que entren el contador, SIGUE y el zoom; NOTAS usa el resto y scrollea adentro, con "Siguen más notas ↓".
- Todos los marcos (paneles, SIGUE y ampliado) usan la proporción de la presentación (`aspectRatio`: 4:3, 16:9 u otra), nunca un 16:9 fijo.
- El cálculo es el mismo en el iPad (`web/src/layout.ts`) y en la tablet (`SlideLayout.kt`), en las dos orientaciones. En Android vale desde 600 dp en el lado corto; si con esa ventana una diapositiva quedara de menos de 80 dp o SIGUE de menos de 120, se usa el diseño del teléfono. En la web, en una ventana muy baja (otro navegador, o el iPad en una ventana), las diapositivas no bajan de 80 px: la vista scrollea adentro.
- En el iPad respeta las zonas seguras (`env(safe-area-inset-*)`) y mide el alto con `100dvh`.
- "EN PANTALLA" nunca muestra la exportación: sin captura queda el marco vacío con "Sin vista en vivo", porque la completa adelantaría contenido.
- La captura de "EN PANTALLA" llega recortada a la diapositiva: el host recorta la ventana del show al rectángulo de la presentación (tamaño de la ventana y `aspectRatio`), sin las barras negras de los costados o de arriba y abajo. Barras de menos de 5 píxeles en total no se recortan.
- Entre capturas no hay parpadeo: la anterior queda hasta que la nueva está decodificada y cambia con el mismo fundido de 160 ms.
- "Faltan N clics" solo aparece si la diapositiva tiene animaciones pendientes: avisa que el próximo clic no cambia de diapositiva. Con uno: "Falta 1 clic". Su línea queda reservada, así nada salta.

### Teléfono (Android)

```
┌──────────────────────────┐
│ ● Notebook   18:42 32:15 │
├──────────────────────────┤
│ EN PANTALLA  COMPLETA    │
│ ┌──────────┐ ┌──────────┐│
│ │ proyect. │ │ completa ││
│ └──────────┘ └──────────┘│
│ 6 de 23   Faltan 2 clics │
│ SIGUE                    │
│ ┌──────────┐ [−] 1× [+]  │
│ │siguiente │             │
│ └──────────┘             │
│ NOTAS                    │
│ Leer Juan 3:16 despacio… │
└──────────────────────────┘
```

- La pantalla puede scrollear. Los marcos ocupan como mucho el 55 % del alto (45 % con menos de 480 dp; en 70/30, 70 % y 60 %) y se achican juntos si no entran.
- SIGUE (hasta 160 dp de alto) con el zoom al lado; si no entran, el zoom va debajo.
- NOTAS ocupa lo que queda de la pantalla, al menos 160 dp, y scrollea adentro. En horizontal va al lado de SIGUE.

### Estados

| Estado (`UiState`) | Qué se ve | Texto |
|---|---|---|
| `Connecting` (de 0 a 15 s) | Logo chico + nombre de la notebook y el botón "Desvincular" | "Conectando con {notebook}…" |
| `NotFound` (desde los 15 s; sigue intentando) | Punto `danger` y los botones "Escanear el código QR", "Ingresar la dirección", "Desvincular" (olvida la notebook y vuelve a la bienvenida para vincular otra) y "Ajustes" | "No encuentro {notebook}" / "Fijate que la notebook esté prendida, con Atril abierto y en la misma red Wi-Fi que esta tablet. Sigo intentando." |
| `HostReinstalled` (en la dirección guardada responde otro `host.id`) | Pantalla de aviso con "Volver a conectar" | "Atril se reinstaló en la notebook. Volvé a conectar esta tablet." |
| `WaitingForPowerPoint` | El glifo de Atril en grande | "Esperando PowerPoint en la notebook" |
| `WaitingForShow` (presentación que todavía no tuvo show) | Título de la presentación si hay | "Esperando que empiece la presentación" |
| `Live` (`running`) | Layout de arriba | "Diapositiva {n} de {total}" |
| `Live` (sin captura: `screen: null`) | "EN PANTALLA" vacío con texto secundario; "COMPLETA" igual | "Sin vista en vivo" |
| `Live` (`black`) | "EN PANTALLA" en negro con cartel; "COMPLETA" sigue a contraste completo | "La pantalla está en negro" |
| `Live` (`white`) | "EN PANTALLA" en blanco con cartel; "COMPLETA" igual | "La pantalla está en blanco" |
| `Live` (`paused`) | Chip en la fila del contador | "En pausa" |
| `Live` (diapositiva oculta) | Chip en el contador | "Diapositiva oculta" |
| `Live` (última) | "Sigue" reemplazado por | "Es la última diapositiva" |
| `Live` (`busy` por más de 3 s) | Chip ámbar en la fila del contador, sin atenuar | "PowerPoint no responde" |
| `Live` (más de 20 s sin bytes del host) | Punto ámbar y chip | "Conexión inestable" |
| `Ended` (pantalla negra del final, o `show: null` con la misma presentación después de un show, por ejemplo con `Esc`) | El cartel va en "EN PANTALLA"; "COMPLETA" atenuada, con sus notas y su contador | "Terminó la presentación" |
| `Ended` (`notRunning` después de un show) | Igual | "Se cerró PowerPoint en la notebook" |
| `Reconnecting` | Las imágenes al 40 %; notas, contador, reloj y cronómetro a contraste completo. Los primeros 3 s solo el punto ámbar; después el banner, en el lugar de la barra superior, sin mover la diapositiva | "Reconectando con la notebook…"; a los 60 s, "No puedo conectar con la notebook. Sigo intentando." |
| `Unpaired` (401 durante un show) | Última diapositiva atenuada, banner y "Volver a conectar" | "Esta tablet se desvinculó de {notebook}" |
| `Unpaired` (401 sin show) | Bienvenida con el mismo aviso | "Esta tablet se desvinculó de {notebook}" |
| `Incompatible` | Pantalla de aviso | "Actualizá Atril en la notebook" / "Actualizá esta app" |
| Imagen pendiente o que no bajó | Marco estático con la proporción de la presentación y el número grande; las notas ocupan el resto. Se reintenta sola, sin ícono de error | "La imagen todavía no está lista" |
| Siguiente sin imagen | Marco estático con el número | "Sigue: diapositiva {n}" |
| Sin notas | Texto atenuado | "Sin notas" |

- `Ended` se mantiene hasta que empieza otro show o cambia la presentación.
- La atenuación de `Ended` es la misma de `Reconnecting`: solo imágenes, nunca las notas.

### Modos de vista

Lo pidió el pastor, que lee desde COMPLETA y con el 50/50 tenía que hacer zoom. Cada panel tiene arriba una fila de 44 pt (48 dp en Android): a la izquierda su etiqueta y a la derecha un control segmentado con "50/50", "70/30" y "Ampliar".

```
50/50 (por defecto, marcado en COMPLETA)
│ EN PANTALLA  [50/50|70/30|⤢ Ampliar]     COMPLETA  [▓50/50▓|70/30|⤢ Ampliar] │
│ ┌──────────────────────────────────┐     ┌──────────────────────────────────┐ │
│ │ lo que se proyecta               │     │ la diapositiva completa          │ │
│ └──────────────────────────────────┘     └──────────────────────────────────┘ │

70/30 tocado en COMPLETA
│ EN PANTALLA [50/50|70/30|⤢]   COMPLETA            [50/50|▓70/30▓|⤢ Ampliar] │
│ ┌──────────────────┐          ┌──────────────────────────────────────────┐ │
│ │ lo que se        │          │                                          │ │
│ │ proyecta         │          │ la diapositiva completa, grande          │ │
│ └──────────────────┘          │                                          │ │
│                               └──────────────────────────────────────────┘ │

Ampliado (desde cualquiera de los dos)
┌──────────────────────────────────────────────────────────────────────────┐
│ 6 de 23 · Faltan 2 clics      [−] 1× [+]    [50/50] [70/30] [▓ Salir ▓] │
├──────────────────────────────────────────────────────────────────────────┤
│       ┌──────────────────────────────────────────────────────────┐       │
│       │   el panel elegido, entero y con su proporción           │       │
│       └──────────────────────────────────────────────────────────┘       │
└──────────────────────────────────────────────────────────────────────────┘
```

- **Un solo estado para los dos selectores:** panel (`screen` = EN PANTALLA, `full` = COMPLETA) y modo (50/50, 70/30 o ampliado). Por defecto, 50/50 marcado en COMPLETA.
- **70/30** agranda el panel del selector que se tocó: desde EN PANTALLA queda 70/30; desde COMPLETA, 30/70.
- **La marca** (fondo ámbar) aparece solo en el selector del panel que se tocó último; el otro queda discreto.
- **El cambio de proporción se anima** en 200 ms con ease-out. Sin animación si el sistema pide reducir el movimiento (web) o con la escala de animaciones del sistema (Android). Lo de abajo se acomoda solo.
- **Las imágenes** mantienen la proporción de la presentación y entran enteras. Cambiar de modo no las recarga.
- **En paneles angostos,** "Ampliar" muestra solo el ícono. Si la etiqueta y el selector no entran en una fila, la etiqueta va arriba (y puede ocupar dos líneas). El panel chico nunca es más angosto que su selector: en un teléfono vertical, el 70/30 queda cerca de 60/40. En Android, con letra grande, el texto de los selectores y de la barra del ampliado crece hasta 1,3 veces, para que los botones no se aplasten (TalkBack lee igual su etiqueta).
- **Ampliado:** el panel ocupa toda la pantalla menos la fila de arriba, que nunca se oculta.
  - A la izquierda, el punto de conexión y "6 de 23 · Faltan 2 clics", o "Diapositiva oculta".
  - A la derecha, los controles de zoom, "50/50", "70/30" y un "Salir" grande, en ámbar.
  - Si no entran en una fila (teléfono), los botones bajan a una segunda línea. La diapositiva va entera en una caja con su proporción, centrada: un blanco proyectado no pone blanca toda la pantalla.
  - "Salir" vuelve al modo que había antes; "50/50" y "70/30" salen directo a ese modo para ese panel.
  - Ningún gesto entra ni sale: solo los botones. La pulsación larga que muestra los controles no funciona en el ampliado.
  - Lo que queda tapado no lo leen VoiceOver ni TalkBack. En web, al entrar el foco va a "Salir".
- **Los avisos se ven en todos los modos.** En el ampliado, "Reconectando…", "Conexión inestable", "En pausa", "PowerPoint no responde" y "desvinculado" van como chips en la fila de arriba. Negro, blanco y fin del show se ven dentro del panel.
- **Se guardan el panel y el modo** (50/50 o 70/30): en `localStorage` en web y en DataStore en Android. El ampliado nunca se guarda: la app siempre arranca fuera de él.

| Botón | Texto | Etiqueta para VoiceOver y TalkBack |
|---|---|---|
| Mitad | "50/50" | "Mitad y mitad" (con su estado: seleccionado o no) |
| Agrandar | "70/30" | "Agrandar este panel" (con su estado) |
| Ampliar | "Ampliar" con ícono de expandir, o solo el ícono | "Ampliar a toda la pantalla" |
| Salir | "Salir" | "Salir de la vista ampliada" |

Se llama "Ampliar" y no "Pantalla completa" para no confundirlo con el panel COMPLETA.

### Zoom

Para leer de cerca una parte de la diapositiva sin cambiar de modo.

```
[−] 1,5× [+]      ↑
               ←  ⟲  →
                  ↓
```

- Un grupo discreto que nunca tapa una diapositiva: lupa −, el nivel ("1,5×") y lupa +. Con zoom aparecen las flechas en cruz con "Restablecer" en el centro; en 1× no se ven, pero su lugar queda reservado.
- Se aplica a la imagen del panel marcado: el grande en 70/30, el de la marca en 50/50 y el ampliado. El marco no cambia de tamaño.
- Niveles: 1×, 1,5×, 2×, 2,5× y 3×. Cada flecha mueve un 20 % de lo que se ve; mantenerla apretada sigue moviendo (a los 400 ms, y después cada 140 ms) y se frena en el borde, donde esa flecha se apaga. "Restablecer" vuelve a 1× centrado.
- Las transiciones duran 150 ms, sin animación si el sistema pide reducir el movimiento (web) o con la escala de animaciones del sistema (Android).
- Al cambiar de diapositiva se mantiene el nivel y la vista vuelve arriba al centro.
- Solo botones: ni pellizcar ni arrastrar. Mantener apretado un botón del zoom no muestra la barra de controles.
- En el ampliado, los controles van en la fila de arriba, entre el contador y "50/50", "70/30" y "Salir"; si no entran (teléfono), bajan a otra línea. Las flechas también tienen su lugar reservado ahí, así "Acercar" no se mueve al aparecer.
- El zoom solo agranda la imagen: los avisos ("Terminó la presentación", negro, blanco) quedan siempre a la vista. Con el teclado, si el botón usado se apaga (o desaparece con "Restablecer"), el foco pasa a la otra lupa.
- No se guarda: la app siempre arranca en 1×.

| Botón | Etiqueta para VoiceOver y TalkBack |
|---|---|
| Lupa − | "Alejar" |
| Lupa + | "Acercar" |
| Flechas | "Mover arriba", "Mover abajo", "Mover a la izquierda", "Mover a la derecha" |
| Centro | "Restablecer zoom" |

Los botones miden 44 × 44 pt en el iPad y 48 × 48 dp en Android.

### iPad (cliente web)

En vivo es la misma pantalla y los mismos estados de arriba, en las dos orientaciones, con "iPad" en lugar de "tablet" en los textos. Cambia lo de alrededor:

```mermaid
flowchart LR
    qr[QR con la Cámara] --> safari{¿Abierto desde el ícono?}
    safari -->|no| install[Agregar a inicio]
    install -->|Seguir en Safari igual| paired
    safari -->|sí| paired{¿Vinculado?}
    paired -->|no| code[Código de 6 dígitos]
    code --> autolock[Bloqueo automático, la primera vez]
    autolock --> live[En vivo]
    paired -->|sí| live
    live -->|tocar el nombre de la notebook| confirm[¿Desvincular?]
    confirm --> code
```

| Pantalla o caso | Texto |
|---|---|
| Agregar a inicio | "Agregá Atril a la pantalla de inicio" / "Así se abre a pantalla completa, sin la barra de Safari, y queda conectado a la notebook." Pasos: "Tocá Compartir, el cuadrado con la flecha hacia arriba.", "Elegí "Agregar a inicio" y después "Agregar".", "Abrí Atril desde el ícono nuevo y escribí el código que muestra la notebook." Botón secundario: "Seguir en Safari igual" |
| Código | "Conectá este iPad con la notebook" / "Escribí los 6 números que muestra la ventana "Conectar un dispositivo" de Atril en la notebook." Campo numérico "Código" (si llegó en el QR y seguimos en Safari, ya viene escrito) y "Conectar" |
| Código incorrecto (401) | "Ese código no sirve. Revisá el de la notebook o tocá Renovar ahí." |
| Demasiados intentos (429) | "Demasiados intentos. Esperá un minuto y probá de nuevo." |
| Sin respuesta | "No pude llegar a la notebook. Fijate que esté prendida, con Atril abierto y en la misma red Wi-Fi." |
| Bloqueo automático (la primera vez; si existe Wake Lock, además se usa) | "Que la pantalla no se apague" / "En el iPad: Ajustes → Pantalla y brillo → Bloqueo automático → Nunca. Después del culto lo podés volver a poner como estaba." + "Listo" |
| Desvincular | Tocar el nombre de la notebook en la barra superior: "¿Desvincular este iPad de {notebook}?" |
| Desvinculado desde la notebook | "Este iPad se desvinculó de {notebook}" + "Volver a conectar" |

- El código se pide adentro de la app instalada: en iOS el ícono de inicio no comparte cookies con Safari.
- Sin escáner y sin "Buscar la notebook": el QR lo lee la Cámara del iPad.
- En la lista de dispositivos de la notebook figura como "iPad" o, desde otro navegador, "Navegador".
- Necesita iPadOS 16.4 o superior (Safari 16.4).
- Sin A− ni A+: las notas van a 28 px.
- Se actualiza solo: cuando reconecta, si la notebook tiene otra versión de Atril, la página se recarga (una vez por versión). La primera vez, para pasar de la 0.2.0 a la 0.3.0, hay que cerrar Atril en el iPad y abrirlo de nuevo.

### Interacción

- Una pulsación larga (600 ms) en cualquier parte muestra la barra de controles. Un toque o un scroll no hacen nada, y ningún gesto cambia de diapositiva.
- La barra es opaca (`surfaceRaised`), no tapa el contador y lleva texto bajo cada ícono: "Siguiente", "Notas", "Ajustes". Los tres botones tienen el mismo ancho y las etiquetas van en una línea, todas del mismo tamaño: si con la letra del sistema no entran, se achican juntas. Los íconos no cambian con la letra del sistema.
- "Siguiente" y "Notas" ocultan SIGUE y NOTAS; en la tablet, su lugar pasa a las diapositivas.
- Se oculta a los 4 s sin uso (desde la API 29, el tiempo recomendado del sistema si es mayor); cada uso reinicia el tiempo y con TalkBack activo no se oculta.
- En "En vivo", Atrás pide "Tocá Atrás otra vez para salir".
- Ajustes vuelve sola a "En vivo" tras 30 s sin uso si hay un show en curso.
- Notas: scroll vertical; vuelven arriba cuando cambia la diapositiva actual. Si no entran, al pie y a contraste completo: "Siguen más notas ↓".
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
| Notas (rango, en Ajustes) | 20–64 sp en pasos de 2 | 14–36 sp |

El tamaño efectivo de las notas (ajuste propio × escala de fuente del sistema) tiene un tope de 64 sp.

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

### Foco

- Mientras hay una presentación en curso, Atril nunca toma el foco: el clic izquierdo en la bandeja solo muestra el estado en el tooltip, la ventana "Conectar un dispositivo" se abre solo desde el menú y sin activarse, y ningún aviso es modal ni aparece solo.
- Las ventanas se abren siempre en la pantalla principal, junto a la bandeja, nunca en la del proyector.

### Bandeja

| Ícono | Significado | Tooltip |
|---|---|---|
| Atril con "!" | La tablet no puede conectarse (tiene prioridad sobre los demás) | "Atril · La tablet no puede conectarse: {motivo}" |
| Atril gris | Esperando PowerPoint | "Atril · Esperando PowerPoint" |
| Atril blanco | PowerPoint abierto, sin show | "Atril · Listo · {n} dispositivos" |
| Atril con punto verde | Show en curso | "Atril · Diapositiva 6 de 23 · {n} dispositivos" |
| Atril con punto ámbar | Preparando diapositivas | "Atril · Preparando 12 de 24" |

- Motivos de "!": "falta el permiso del firewall", "otro programa usa el puerto 47900", "la notebook no tiene red". La categoría de la red (Pública o Privada) no es un problema: la regla del firewall vale en todos los perfiles para la subred local, y la categoría queda como dato en `--diagnose`.
- PowerPoint abierto que Atril no ve (ROT o administrador): "Atril · PowerPoint está abierto pero Atril no lo ve: hacé clic en otra ventana y volvé (antes de empezar la presentación)".
- Show que empezó con imágenes sin generar: "Atril · Faltan {n} imágenes: se generan cuando termine la presentación".
- DNS-SD no disponible: la ventana dice "La búsqueda automática no está disponible en esta notebook: usá el código QR".
- Clic izquierdo: sin show, abre "Conectar un dispositivo"; con show, solo el tooltip.
- Menú: Conectar un dispositivo… · Dispositivos vinculados · Iniciar con Windows ✓ · Regenerar diapositivas · Reparar la conexión de red · Diagnóstico… · Abrir registro · Salir.
- "Reparar la conexión de red" vuelve a crear la regla del firewall, revisa la red y el puerto, y contesta "Todo en orden" o el motivo.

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

- Arriba del QR, un selector de dos opciones: "iPad o navegador" (la que viene elegida) y "App de Android". Con iPad el QR es la URL `http://…` y el texto dice "En el iPad, abrí la Cámara y apuntá a este código: se abre Atril en Safari. Seguí los pasos de la pantalla para agregarlo al inicio."; con Android, el `atril://pair` de siempre. El código y su vencimiento son los mismos.
- Si la tablet no puede conectarse, el motivo reemplaza al QR, con su botón cuando hay algo para hacer ("Pedir permiso de nuevo").
- Mientras faltan imágenes, en `warning`: "Faltan {n} imágenes: esperá antes de empezar la presentación".
- Debajo de "{n} dispositivos vinculados", uno por línea: "{nombre} · Desvincular". Desvincular corta su conexión al instante y la tablet pasa a "Esta tablet se desvinculó de {notebook}".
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
| `warning` | `#B45309` | Preparando | 5,0:1 |
| `danger` | `#B91C1C` | Errores | 6,5:1 |
- El código en fuente monoespaciada tabular, agrupado de a 3.

### Primer arranque

1. Aviso propio antes del de Windows: "Para que la tablet vea las diapositivas, Windows te va a pedir permiso. Hacé clic en Sí." → crea la regla de firewall (TCP 47900, todos los perfiles, solo la subred local) con un pedido de elevación. El servidor recién escucha en la red después de este paso.
2. Abre "Conectar un dispositivo".

## Marca

- Nombre: **Atril**. Glifo: un atril simple de línea gruesa, legible a 16 px.
- Ícono adaptable de Android (fondo `#0A0A0B`, glifo ámbar) e ícono monocromo para temas del sistema.
- Ícono de bandeja en 16, 20, 24, 32 y 48 px, con variantes de estado.
