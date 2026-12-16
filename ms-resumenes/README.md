# ms-resumenes

Microservicio de **resúmenes de compra**. Es el **consumidor** de la mensajería y usa dos almacenamientos:

- **MySQL `resumenes_db`** (AWS RDS, mismo servidor que ms-compras pero su propia base): tabla **`ticket`** con los tickets que llegan por la cola 1.
- **AWS S3**: los archivos `.txt` del resumen.

Ya **no llama a ms-compras por HTTP**: los datos llegan solo por RabbitMQ.

[← Volver al README principal](../README.md)

## Cómo funciona

1. **`POST /api/resumenes/procesar`:** `TicketConsumer` saca los mensajes de la cola 1 uno por uno y `TicketService` los guarda en la tabla `ticket`.
2. **`POST /api/resumenes/{numero}/s3`:** `ResumenService` lee el ticket de la tabla, `GeneradorResumen` arma el `.txt` y `S3RepositoryImpl` lo sube a `{numero}/resumen-compra-{numero}.txt`.
3. **`GET /api/resumenes/{numero}/s3`:** descarga el archivo desde S3.

## Endpoints

| Método | Ruta | Quién puede | Qué hace |
|---|---|---|---|
| POST | `/api/resumenes/procesar` | ADMIN | Consume la cola 1 y guarda los tickets en la tabla. Responde `{"ticketsGuardados": n}` |
| GET | `/api/resumenes/{numero}` | CLIENTE, ADMIN | Genera el resumen desde la tabla como archivo `.txt` descargable |
| POST | `/api/resumenes/{numero}/s3` | CLIENTE, ADMIN | Sube el resumen a S3 en la carpeta `{numero}/` |
| PUT | `/api/resumenes/{numero}/s3` | CLIENTE, ADMIN | Modifica el archivo (form-data, campo `file`) |
| GET | `/api/resumenes/{numero}/s3` | CLIENTE, ADMIN | Descarga el archivo desde S3 |
| DELETE | `/api/resumenes/{numero}/s3` | ADMIN | Borra el archivo de S3 |
| GET | `/salud` | Público | Health check que usa el pipeline |

## Mensajería (consumidor)

- **Endpoint, no listener:** la actividad pide un endpoint que consuma la cola. Por eso no hay `@RabbitListener`: la cola se procesa cuando se llama a `/procesar`. Si está vacía, responde `{"ticketsGuardados": 0}`.
- Si un ticket no se puede guardar (por ejemplo, viene sin `numeroResumen`), se publica en la **cola 2** con el motivo, el ticket y la fecha.
- Un mensaje repetido no se duplica: `numeroResumen` es único en la tabla.
- `TicketMensaje` usa `@JsonIgnoreProperties(ignoreUnknown = true)` (*tolerant reader*): si ms-compras agrega campos, el consumidor no se cae.

## Tabla `ticket`

Guarda los datos del mensaje: `numeroResumen` (único), `usuarioId`, `nombreCliente`, `emailCliente`, `nombreEvento`, `fechaEvento`, `cantidad`, `precioUnitario`, `precioTotal`, `fechaCompra` y `fechaRegistro` (cuándo se sacó de la cola). Se crea sola con `ddl-auto=update`.

## Seguridad

Después del API Gateway, la autorización funciona en **2 capas**:

1. **Token (`SecurityConfig`):** valida el JWT de Entra ID. Todo pide token, menos `/salud`. Sin token responde **401**.
2. **Rol (`@PreAuthorize`):** la regla de la clase permite CLIENTE y ADMIN. El `DELETE` y `/procesar` son solo para ADMIN. Sin el rol responde **403**.

## Validaciones

- El número de resumen tiene que ser mayor que 0 (**400**).
- **Antes de cualquier operación, el ticket tiene que estar en la tabla.** Si no está, responde **404** (*"Procesa la cola primero"*), aunque el archivo esté en S3.
- **Antes de modificar, descargar o borrar, verifica que el archivo exista en S3.** Si no está responde **404**, y hay que subirlo primero con `POST .../s3`.
- El archivo para modificar debe ser `.txt`, no estar vacío y pesar como máximo 1 MB (**400** / **413**).
- La ruta en S3 la arma el servidor (`{numero}/resumen-compra-{numero}.txt`). El cliente nunca elige el bucket ni la carpeta.

## Errores

Los errores de negocio usan `ApiException` (400 y 404) y responden con el mismo JSON gracias a `GlobalExceptionHandler`. Sin el rol responde **403**. Si RabbitMQ está caído responde **503**, y si S3 falla (por ejemplo, porque vencieron las credenciales de AWS Academy) responde **502**.

## Tests

```bash
cd ms-resumenes
./mvnw clean verify
```

| Test | Qué revisa |
|---|---|
| `ResumenServiceTest` | Generar, subir, modificar, descargar y borrar con una tabla y un "bucket" falsos. Si el ticket no está en la tabla responde 404 |
| `TicketConsumerTest` | Cola 1 → tabla; si falla el guardado → cola 2; con la cola vacía no guarda nada |
| `TicketServiceTest` | Guarda los datos del mensaje, no duplica tickets y lanza error si falta el número (→ cola 2) |
| `MsResumenesApplicationTests` | La aplicación completa levanta (H2 y valores falsos) |

Ningún test necesita AWS, RabbitMQ ni MySQL.