# Protocolo v1

Contrato entre el host de Windows y sus clientes: la app de Android y el cliente web del iPad (ADR-0012). La fuente de verdad son los JSON Schema de `protocol/v1/schema/`; los ejemplos de `protocol/v1/fixtures/` se usan como tests de contrato en las dos apps. Si algo de este documento contradice un schema, manda el schema.

## Principios

- **Snapshots completos.** Cada evento trae el estado entero (`StateSnapshot`). El cliente reemplaza su estado; nunca aplica diffs. Así un evento perdido no deja al cliente desincronizado.
- **Solo lectura.** v1 no tiene comandos para cambiar de diapositiva. Atril observa PowerPoint; las diapositivas las pasa el clicker.
- **LAN y nada más.** El host rechaza pedidos desde IPs que no sean privadas o de loopback.
- **Imágenes inmutables.** La URL de una diapositiva incluye el id de la presentación, que cambia si cambia el archivo. Se cachean para siempre.

## Transporte

- HTTP/1.1 en el puerto TCP `47900` (configurable en el host).
- Eventos por Server-Sent Events (`text/event-stream`).
- JSON en UTF-8, propiedades en camelCase, fechas RFC 3339 en UTC (`2026-11-29T18:30:12.345Z`).
- Errores en `application/problem+json` (RFC 9457) con `type` de la lista de `problem.schema.json`.

## Descubrimiento

- DNS-SD sobre mDNS: tipo de servicio `_atril._tcp`, instancia = nombre del host (ej. `Notebook Iglesia`).
- TXT: `v=1` (versión de protocolo), `id=h_…` (id estable del host).
- Si el multicast no llega (redes con aislamiento de clientes), el cliente usa el QR o la IP manual.

## QR de emparejamiento

```
atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=Notebook%20Iglesia&code=482913&port=47900&ip=192.168.0.23&ip=10.0.0.5
```

- `ip` se repite por cada IPv4 privada del host, en orden de preferencia (primero la del adaptador Wi-Fi/Ethernet con gateway).
- El cliente prueba cada `ip` con `GET /v1/hello` (timeout 1,5 s) y se queda con la primera que responde con el mismo `id`.

Para el iPad, el QR es una URL que abre la Cámara:

```
http://192.168.0.23:47900/?code=482913&name=notebook-iglesia.local
```

- `name` es el nombre de la máquina en minúsculas con `.local`. El cliente pide `http://<name>:47900/v1/health` (2,5 s) y, si responde, sigue en esa dirección con el mismo `code`; si no, se queda en la IP.
- El cliente saca `code` y `name` de la barra de direcciones apenas los lee.

## Autenticación

- `GET /v1/hello`, `POST /v1/pair`, `GET /v1/health` y los archivos del cliente web (`/`, `/assets/…`) son públicos (dentro de la LAN).
- El resto exige `Authorization: Bearer atk_…` o la cookie `atril_token`.
- El token se obtiene con `POST /v1/pair` usando el código de 6 dígitos. El host guarda solo el SHA-256 del token.
- Con `device.platform: "web"`, la respuesta además trae `Set-Cookie: atril_token=…; Max-Age=34560000; Path=/; HttpOnly; SameSite=Strict` (sin `Secure`: es HTTP). El cuerpo trae el token igual, pero el cliente web no lo guarda: usa la cookie. `DELETE /v1/devices/self` la borra.
- Un `POST` o `DELETE` con un `Origin` que no es el mismo host y puerto del pedido recibe `403 forbidden-origin`. Sin `Origin` pasa.
- `401` con `urn:atril:problem:unauthorized` significa que el dispositivo fue desvinculado: el cliente borra el token y vuelve a la pantalla de conexión.

## Endpoints

| Método y ruta | Auth | Respuesta |
|---|---|---|
| `GET /` y `GET /assets/…` | no | El cliente web, con `X-Content-Type-Options: nosniff` y `X-Frame-Options: DENY`. `/assets/…` lleva hash en el nombre y `Cache-Control: public, max-age=31536000, immutable`; el resto, `no-cache` |
| `GET /v1/health` | no | `200 {"status":"ok","hostTime":"…"}` con `Access-Control-Allow-Origin: *` (la app lo usa para medir la diferencia de reloj en el modo diagnóstico; el cliente web, para probar el nombre `.local`) |
| `GET /v1/hello` | no | `200 HelloResponse` |
| `POST /v1/pair` | no | `200 PairResponse` · `400 bad-request` · `401 invalid-code` · `429 too-many-attempts` (con `Retry-After`) |
| `GET /v1/state` | sí | `200 StateSnapshot` |
| `GET /v1/events` | sí | `200 text/event-stream` |
| `GET /v1/presentations/{presentationId}/slides/{index}.png` | sí | `200 image/png` con `ETag` · `304` · `404 not-found` si todavía no se generó |
| `GET /v1/live/{captureId}.jpg` | sí | `200 image/jpeg` con `ETag` y `Cache-Control: private, max-age=31536000, immutable` · `304` · `404 not-found` si ya no está (el host guarda las últimas 10) |
| `DELETE /v1/devices/self` | sí | `204` (el dispositivo se desvincula a sí mismo) |

Un cuerpo que no es `application/json` o no cumple el schema recibe `400 bad-request`. Cualquier pedido desde una IP no privada recibe `403 forbidden-network`. Un cliente con un `protocol` mayor que el del host recibe `426 incompatible-protocol` en `/v1/pair` y `/v1/events` si manda `X-Atril-Protocol`.

### Reglas de emparejamiento

- El código tiene 6 dígitos, se genera al abrir la ventana "Conectar un dispositivo", dura 10 minutos y es de un solo uso.
- Límite: 5 intentos cada 5 minutos por IP de origen (IPv6 agrupada por /64), contados antes de leer el cuerpo y descontados si el código es correcto; después `429` con `Retry-After`. A los 10 códigos incorrectos el código vigente se invalida y hay que renovarlo en la notebook.
- Un mismo `device.id` que vuelve a emparejar reemplaza su token anterior.

## Stream de eventos

```
retry: 2000
id: 42
event: state
data: {"protocol":1,"revision":42,...}

event: ping
data: {}

```

- Al conectar, el host manda enseguida el snapshot vigente.
- Después manda un `state` por cada cambio, agrupando cambios seguidos (como mucho uno cada 30 ms).
- Si pasan 15 s sin cambios manda `event: ping` con `data: {}`. El cliente lo ignora; solo sirve para que la conexión no quede muda.
- El cliente considera la conexión muerta si pasan 35 s sin recibir bytes, y reconecta con backoff (0,5 s, 1 s, 2 s, 4 s, tope 5 s; cada espera es al azar entre la mitad y el total del paso). `Last-Event-ID` es opcional: el host siempre responde con el estado vigente.
- `revision` crece de a uno por cada snapshot publicado dentro de una sesión del host. Si el cliente recibe una `revision` menor que la última que vio con el mismo `host.id`, el host se reinició: reemplaza el estado sin más.
- Eventos con un `event` desconocido se ignoran.

## StateSnapshot

Campos (ver `state.schema.json`):

| Campo | Significado |
|---|---|
| `hostTime` | Hora del host al publicar. El cliente la usa para estimar la diferencia de reloj con el host |
| `powerPoint` | `notRunning` (no hay PowerPoint abierto), `connected`, `busy` (PowerPoint no responde, por ejemplo con un diálogo abierto) |
| `presentation` | La presentación del show en curso, o la activa si no hay show. `imagesReady` cuenta cuántas diapositivas ya tienen imagen |
| `show` | `null` si no hay presentación con diapositivas en curso |
| `show.startedAt` | Hora del host en que empezó el show. El cronómetro de la app se calcula con este dato corregido por la diferencia de reloj |
| `show.status` | `running`, `paused`, `black` (pantalla en negro), `white` (pantalla en blanco), `ended` (llegó al final) |
| `show.position` / `show.total` | Posición dentro del show (1 en adelante) y cantidad de diapositivas del show sin contar las ocultas. `position` es `null` si la actual está oculta |
| `show.current.clicks` | `{done, total}` de animaciones de la diapositiva actual, o `null` si la versión de PowerPoint no lo informa |
| `show.current.screen` | Captura de lo que muestra el proyector, solo con lo que ya apareció: `/v1/live/{captureId}.jpg`, con un id nuevo por captura. `null` en negro, blanco, fin del show o si la captura falló. Llega junto con el cambio de diapositiva o de clic que la provocó (o a los 300 ms sin captura) y después, una vez, con la imagen quieta |
| `show.next` | La diapositiva que viene, o `null` si es la última. Con `loop: true`, después de la última viene la primera |
| `image` | Ruta relativa al host, o `null` mientras se genera. Cuando esté lista llega un snapshot nuevo con la ruta |

Ejemplos de cada estado en `protocol/v1/fixtures/state-*.json`.

## Compatibilidad

- `protocol` es entero y solo cambia con cambios incompatibles. Campos nuevos opcionales no suben la versión; el cliente ignora campos desconocidos (los schemas son estrictos para el host, no para el cliente).
- `device.platform: "web"` y `forbidden-origin` (v0.2.0) no suben la versión: el cliente web lo sirve el mismo host, así que nunca habla con uno anterior.
- Desde v0.3.0, cada vez que el cliente web reconecta compara `host.version` de `GET /v1/hello` con la versión de su build. Si difieren, recarga la página para tomar el cliente nuevo, como mucho una vez por versión en la misma sesión.
- `show.current.screen` (v0.1.1) es opcional para el cliente: con un host anterior falta y vale `null`; una app anterior lo ignora. El host nuevo siempre lo manda.
- `GET /v1/hello` informa `protocol` y `minProtocol` para que el cliente muestre "Actualizá Atril en la notebook" o "Actualizá la app" según corresponda.
