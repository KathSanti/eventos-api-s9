# ms-compras

Microservicio de **eventos y compras de entradas**. Es el **productor** de la mensajería: cada compra se guarda en **MySQL** (`compras_db`, AWS RDS) y se publica en RabbitMQ.

[← Volver al README principal](../README.md)

## Endpoints

| Método | Ruta | Quién puede | Qué hace |
|---|---|---|---|
| GET | `/api/eventos` | Público | Eventos disponibles con nombre, fecha y precio |
| POST | `/api/eventos` | ADMIN | Crea un evento |
| POST | `/api/compras` | CLIENTE | Reserva entradas, guarda la compra y publica el ticket en la cola 1. Devuelve el `numeroResumen` |
| GET | `/api/compras` | CLIENTE, ADMIN | Mis compras. Filtro opcional: `?evento=Rock Fest` |
| GET | `/api/compras/{numero}` | CLIENTE, ADMIN | Una compra. El cliente solo ve las suyas |
| GET | `/api/compras/estadisticas` | ADMIN | Ventas y reservas por evento: compras, entradas vendidas e ingresos (solo compras activas) |
| DELETE | `/api/compras/{numero}` | ADMIN | Desactivado lógico: `activa = false` (no se borra) |
| GET | `/salud` | Público | Lo usa GitHub Actions después de desplegar |

## Mensajería (productor)

`CompraService.comprar(...)` publica con `TicketProducer` en el exchange `compras.exchange` (direct, mensajes en JSON):

| Resultado de la compra | Mensaje | Destino | Respuesta al cliente |
|---|---|---|---|
| Sale bien | `TicketMensaje` (datos del ticket) | Cola 1 · `boletas.queue` | **201** |
| El evento no existe | `TicketErrorMensaje` (motivo, código, solicitud y fecha) | Cola 2 · `boletas_error.queue` | **404** |
| El evento no está disponible | `TicketErrorMensaje` | Cola 2 · `boletas_error.queue` | **409** |
| RabbitMQ caído | — (`@Transactional` deshace la compra) | — | **503** |

## Seguridad en 4 capas

```text
  Petición con token
        │
        ▼
  1. API Gateway ........ ¿El token es válido? ..................... ✖ 401
        │ ✔
        ▼
  2. SecurityConfig ..... ¿Firma, emisor, audiencia y expiración? .. ✖ 401
        │ ✔
        ▼
  3. @PreAuthorize ...... ¿Tu rol (CLIENTE / ADMIN) puede? ......... ✖ 403
        │ ✔
        ▼
  4. CompraService ...... ¿La compra es tuya y está activa? ........ ✖ 403 / 404
        │ ✔
        ▼
  Respuesta
```

- El dueño de una compra es el `oid` del token (`UsuarioActual`), no el email del body.
- El **cliente** ve solo sus compras activas. El **admin** ve todas, también las desactivadas.

## Cómo correrlo en tu computador

Necesita MySQL y RabbitMQ: sigue [Correr en tu computador](../README.md#correr-en-tu-computador) y ejecuta `MsComprasApplication`.

## Tests

```bash
cd ms-compras
./mvnw clean verify
```

| Test | Qué revisa |
|---|---|
| `CompraServiceTest` | Total con el precio de la BD, dueño = token, filtro por evento, compra ajena (403), desactivada (404 cliente / visible admin), evento no disponible (409), **compra exitosa → cola 1** y **evento inexistente → cola 2** |
| `EventoServiceTest` | El catálogo no muestra eventos pasados, nombre repetido (409) |
| `MsComprasApplicationTests` | La aplicación completa levanta (H2 y valores falsos) |

Los tests no necesitan RabbitMQ: el `TicketProducer` es un mock.

