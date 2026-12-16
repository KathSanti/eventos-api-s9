# ms-bff

**Backend for Frontend** del sistema de eventos. Es la **única puerta del frontend**: recibe las peticiones de la página, revisa el token y el rol, y las reenvía a ms-compras o a ms-resumenes con el **mismo token del usuario**.

No guarda datos ni usa RabbitMQ: solo coordina las llamadas.

[← Volver al README principal](../README.md)

## Por qué un BFF

- El frontend llama a **una sola API** (`/bff/...`) y no necesita saber cuántos microservicios hay ni en qué puerto está cada uno.
- Los microservicios quedan detrás: el BFF los llama por la red interna de Docker (`http://ms-compras:8081`, `http://ms-resumenes:8082`).
- Agrega una capa más de seguridad: revisa el rol **antes** de reenviar la petición.

## Endpoints

Todos piden token, menos `/salud`.

| Método | Ruta | Quién puede | Reenvía a |
|---|---|---|---|
| GET | `/bff/eventos` | CLIENTE, ADMIN | ms-compras · `GET /api/eventos` |
| POST | `/bff/eventos` | ADMIN | ms-compras · `POST /api/eventos` |
| POST | `/bff/compras` | CLIENTE | ms-compras · `POST /api/compras` (publica el ticket en la cola 1) |
| GET | `/bff/compras` | CLIENTE, ADMIN | ms-compras · `GET /api/compras` |
| GET | `/bff/estadisticas` | ADMIN | ms-compras · `GET /api/compras/estadisticas` |
| POST | `/bff/procesar` | ADMIN | ms-resumenes · `POST /api/resumenes/procesar` (consume la cola 1) |
| POST | `/bff/resumenes/{numero}/s3` | CLIENTE, ADMIN | ms-resumenes · `POST /api/resumenes/{numero}/s3` |
| GET | `/bff/resumenes/{numero}/s3` | CLIENTE, ADMIN | ms-resumenes · `GET /api/resumenes/{numero}/s3` (descarga el `.txt`) |
| GET | `/salud` | Público | — (lo usa GitHub Actions después de desplegar) |

## Cómo funciona

1. El frontend llama al BFF con el token de Entra ID en el header `Authorization`.
2. **`SecurityConfig`** valida el token (firma, emisor, audiencia y expiración). Sin token o con token inválido responde **401**.
3. **`@PreAuthorize`** revisa el rol del claim `roles`. Si no corresponde responde **403**.
4. **`ComprasClient`** o **`ResumenesClient`** (con `RestClient`) llaman al microservicio.
5. **`ReenvioToken`** (*token relay*) agrega a cada llamada **el mismo token** que trajo el usuario. Así ms-compras y ms-resumenes saben quién es y aplican su propia seguridad.
6. El BFF devuelve al frontend **el mismo código y el mismo JSON** que respondió el microservicio.

## Errores

`GlobalExceptionHandler` responde siempre con el mismo formato: `timestamp`, `status`, `error` y `mensaje`.

| Caso | Respuesta |
|---|---|
| El microservicio respondió con error (400, 401, 403, 404, 409...) | El **mismo código y el mismo JSON** del microservicio |
| El microservicio no responde (contenedor caído) | **503** · "El microservicio no está disponible en este momento" |
| El usuario no tiene el rol | **403** · "No tienes el rol necesario para esta acción" |
| Error no controlado | **500** |

Si ms-resumenes está caído, el BFF responde 503 solo en procesar y S3: comprar y ver compras sigue funcionando.

## Configuración

| Variable | Para qué | Por defecto |
|---|---|---|
| `PORT` | Puerto del BFF | `8083` |
| `COMPRAS_URL` | Dirección de ms-compras | `http://localhost:8081` |
| `RESUMENES_URL` | Dirección de ms-resumenes | `http://localhost:8082` |
| `ENTRA_ISSUER` · `ENTRA_JWKS_URI` · `ENTRA_AUDIENCE` | Validar el token de Entra ID | — (obligatorias) |

En la EC2, `deploy/compose.ec2.yml` usa `COMPRAS_URL=http://ms-compras:8081` y `RESUMENES_URL=http://ms-resumenes:8082` (nombres de los contenedores en la red `cloudnative-net`).

## Cómo correrlo en tu computador

Con ms-compras y ms-resumenes corriendo (ver el [README principal](../README.md#correr-en-tu-computador)), ejecuta `MsBffApplication`. Lee las variables `ENTRA_*` del `.env` de la raíz y usa las direcciones de `localhost` por defecto.

## Tests

```bash
cd ms-bff
./mvnw clean verify
```

| Test | Qué revisa |
|---|---|
| `ComprasClientTest` | Reenvía el token del usuario a ms-compras, envía el JSON de la compra tal cual (201) y devuelve el mismo código cuando ms-compras responde error (404) |
| `MsBffApplicationTests` | La aplicación completa levanta (valores falsos de Entra ID) |

Los tests no necesitan los otros microservicios: `MockRestServiceServer` hace de ms-compras falso.