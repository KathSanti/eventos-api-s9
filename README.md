# Eventos · Semana 9 · Frontend + BFF + Microservicios + RabbitMQ

Sistema de venta de entradas para eventos. Tiene un **frontend** web, un **BFF** (Backend for Frontend) y dos microservicios que se comunican por **RabbitMQ**. Login y roles con **Microsoft Entra ID**, peticiones por **AWS API Gateway** y despliegue con Docker en **EC2** mediante GitHub Actions.

## Componentes

| Componente | Rol | Qué hace | Almacenamiento | Puerto |
|---|---|---|---|---|
| [**frontend**](frontend/README.md) | Página web | Login con Entra ID y pantallas por rol. Solo llama al BFF | — | 8090 (nginx) |
| [**ms-bff**](ms-bff/README.md) | Backend for Frontend | Única puerta del frontend: revisa token y rol, y reenvía a cada microservicio con el mismo token | — | 8083 |
| [**ms-compras**](ms-compras/README.md) | Productor | Eventos, compras y estadísticas por evento | MySQL `compras_db` (RDS) | 8081 |
| [**ms-resumenes**](ms-resumenes/README.md) | Consumidor | Guarda los tickets de la cola 1 y genera el resumen de compra | MySQL `resumenes_db` (RDS, tabla `ticket`) + AWS S3 | 8082 |

- ms-compras y ms-resumenes **no se llaman por HTTP entre ellos**: se comunican solo por RabbitMQ. Cada uno tiene **su propia base de datos** en el mismo servidor RDS.
- El BFF sí los llama por HTTP, por la red interna de Docker (`http://ms-compras:8081`, `http://ms-resumenes:8082`).

## Flujo

```mermaid
flowchart LR
    U["Navegador<br/>frontend"]
    P["Postman"]
    E["Microsoft Entra ID<br/>login + roles"]
    G["AWS API Gateway"]

    subgraph EC2["AWS EC2 · Docker"]
        F["frontend :8090<br/>nginx /web"]
        B["ms-bff :8083<br/>BFF"]
        C["ms-compras :8081<br/>PRODUCTOR"]
        Q1["RabbitMQ · cola 1<br/>boletas.queue"]
        Q2["RabbitMQ · cola 2<br/>boletas_error.queue"]
        R["ms-resumenes :8082<br/>CONSUMIDOR"]
    end

    DB1[("RDS MySQL<br/>compras_db")]
    DB2[("RDS MySQL<br/>resumenes_db · tabla ticket")]
    S3[("AWS S3<br/>resúmenes .txt")]

    U -- "1 · login (MSAL)" --> E
    E -- "2 · token con roles" --> U
    U -- "3 · /web y /bff + token" --> G
    P -- "/api + token" --> G
    G -- "/web" --> F
    G -- "/bff" --> B
    G -- "/api" --> C
    G -- "/api" --> R
    B -- "token relay" --> C
    B -- "token relay" --> R
    C -- "guarda la compra" --> DB1
    C -- "publica el ticket" --> Q1
    C -. "compra fallida" .-> Q2
    Q1 -- "POST /procesar" --> R
    R -. "no se pudo guardar" .-> Q2
    R -- "guarda el ticket" --> DB2
    R -- "sube el resumen" --> S3
```

El frontend usa `/web` y `/bff`. Postman prueba los microservicios directo por `/api`. Las flechas punteadas van a la cola 2 (errores).

## Mensajería (RabbitMQ)

| Elemento | Nombre | Qué lleva |
|---|---|---|
| Exchange (direct) | `compras.exchange` | — |
| Cola 1 | `boletas.queue` · routing key `boleta.creada` | Tickets de compras exitosas |
| Cola 2 | `boletas_error.queue` · routing key `boleta.error` | Errores: compras fallidas (404 / 409) y tickets que ms-resumenes no pudo guardar |

- Las colas son **durables** y los mensajes viajan en JSON. Si ms-resumenes está caído, ms-compras sigue vendiendo y los tickets esperan en la cola 1.
- Si RabbitMQ está caído, la compra no queda a medias: `@Transactional` la deshace y ms-compras responde **503**.
- ms-resumenes no tiene listener: la cola 1 se procesa con el endpoint adicional `POST /api/resumenes/procesar` (o `POST /bff/procesar` desde el frontend).
- RabbitMQ corre en su propio contenedor (`rabbitmq-cloudnative`). Los microservicios llegan a él por la red interna de Docker (`cloudnative-net`) con el nombre `rabbitmq`. El puerto 5672 se publica para poder correr el proyecto en local; en la EC2 queda cerrado en el Security Group. El panel (15672) está abierto solo para la IP del equipo.

## Requisitos de la actividad

| Requisito | API (Postman) | Frontend (vía BFF) |
|---|---|---|
| Generar tickets y enviarlos a la cola 1 | `POST /api/compras` | *Comprar entradas* (CLIENTE) |
| Endpoint adicional: consumir la cola 1 | `POST /api/resumenes/procesar` | *Procesar cola 1* (ADMIN) |
| Errores a la cola 2 | Automático: compra fallida (404 / 409) o ticket que no se pudo guardar | — |
| Subir tickets a S3 | `POST /api/resumenes/{numero}/s3` | Botón *Subir* en cada compra |
| Descargar tickets por usuario o evento | `GET /api/compras` (el cliente ve solo las suyas) · `GET /api/compras?evento=...` · archivo: `GET /api/resumenes/{numero}/s3` | *Mis compras* y botón *Descargar* |
| Modificar detalles del ticket | `PUT /api/resumenes/{numero}/s3` | — |
| Eliminar tickets específicos | `DELETE /api/resumenes/{numero}/s3` (archivo en S3) · `DELETE /api/compras/{numero}` (desactivado lógico) | — |
| Estadísticas de ventas y reservas por evento | `GET /api/compras/estadisticas` | Panel *Estadísticas por evento* (ADMIN) |

El detalle de cada endpoint está en el README de cada componente.

## Roles

Se asignan en Entra ID (*Aplicaciones empresariales → Usuarios y grupos*) y llegan en el claim `roles` del token.

| Rol | Qué puede hacer |
|---|---|
| **ADMIN** | Crear eventos, ver todas las compras (también las desactivadas), desactivar compras, ver estadísticas por evento, procesar la cola 1 y borrar resúmenes de S3 |
| **CLIENTE** | Reservar entradas, ver o filtrar **sus** compras, y generar, subir, modificar y descargar resúmenes |

## Seguridad en capas

| Capa | Dónde | Qué revisa | Si falla |
|---|---|---|---|
| 1 | API Gateway (autorizador JWT) | Que venga un token válido de Entra ID | 401 |
| 2 | ms-bff (`SecurityConfig` + `@PreAuthorize`) | Token y rol, antes de reenviar al microservicio | 401 / 403 |
| 3 | `SecurityConfig` de ms-compras y ms-resumenes | Firma, emisor, audiencia y expiración del token reenviado | 401 |
| 4 | `@PreAuthorize` en cada microservicio | Que el rol (CLIENTE / ADMIN) pueda usar ese endpoint | 403 |
| 5 | Services | Que la compra sea del usuario (`oid` del token) y esté activa | 403 / 404 |

Aunque alguien llame directo a la IP de la EC2 sin pasar por el API Gateway, las demás capas se siguen aplicando. Los únicos endpoints sin token son `/salud` (en cada servicio) y `GET /api/eventos` (en ms-compras).

## API Gateway

Una **API HTTP** con un **autorizador JWT** que usa el emisor y la audiencia de Entra ID.

| Rutas | Integración (HTTP URI) | Autorizador |
|---|---|---|
| `/web/...` | frontend · `http://<IP-EC2>:8090` | Ninguno (es la página de login) |
| `/bff/...` | ms-bff · `http://<IP-EC2>:8083` + mapeo `path` → `$request.path` | JWT |
| `/api/compras/...`, `/api/eventos` | ms-compras · `http://<IP-EC2>:8081` + mapeo `path` → `$request.path` | JWT |
| `/api/resumenes/...` | ms-resumenes · `http://<IP-EC2>:8082` + mapeo `path` → `$request.path` | JWT |
| `GET /api/compras/salud` · `GET /api/resumenes/salud` | `http://<IP-EC2>:8081/salud` · `:8082/salud` | Ninguno |

- El frontend y el BFF entran por el **mismo dominio** del API Gateway, por eso `apiBase` en `frontend/web/config.js` está vacío.
- Si cambia la IP pública de la EC2 (por ejemplo, al reiniciar el laboratorio), hay que actualizar las integraciones y volver a **implementar** la etapa.

## Probar

**Con el frontend:** abre `https://<api-gateway>/web/index.html`, entra con un usuario ADMIN o CLIENTE y usa las pantallas de ese rol.

**Con Postman:** la colección está en [`postman/`](postman/).

1. Importa la colección y completa `client_secret` en la pestaña *Variables* (no se sube a GitHub).
2. Inicia sesión con Entra ID: en la colección, *Authorization* → *Clear cookies* → *Get new access token* → *Use Token*.
3. Con el usuario ADMIN, ejecuta la 1.1. Con el usuario CLIENTE, la 1.2. Los tokens duran cerca de una hora.
4. Ejecuta las carpetas en orden:

| Carpeta | Qué demuestra |
|---|---|
| 0 | Los microservicios responden en `/salud`, sin token |
| 1 | Login con Entra ID y tokens por rol |
| 2 | Seguridad en capas: sin token, token falso, acceso directo a la EC2 y rol incorrecto |
| 3 | Compras como CLIENTE: los tickets llegan a la cola 1 |
| 4 | Endpoint adicional: procesa la cola 1 |
| 5 | Tickets: resumen, S3, modificar, eliminar y consulta por usuario o evento |
| 6 | Estadísticas por evento (ADMIN 200, CLIENTE 403) |
| 7 | Compra con un evento inexistente: 404 y mensaje en la cola 2 |
| 8 | Resiliencia: con ms-resumenes apagado, ms-compras sigue vendiendo |

## Correr en tu computador

```bash
cp .env.example .env                                               # ENTRA_*, RABBITMQ_*, S3 y AWS
docker network create cloudnative-net                              # solo la primera vez
docker compose -f deploy/compose.rabbit.yml --env-file .env up -d  # RabbitMQ (panel: http://localhost:15672)
docker compose up -d mysql-compras                                 # MySQL local
```

Luego ejecuta desde el IDE `MsComprasApplication` (8081), `MsResumenesApplication` (8082) y `MsBffApplication` (8083). Las variables se leen del `.env`. Las 3 credenciales de AWS van como variables de entorno de la ejecución. El frontend se puede levantar con Docker (ver su [README](frontend/README.md)).

## Despliegue (GitHub Actions)

Cada push a `main` ejecuta 3 jobs:

1. **tests:** `mvn verify` de ms-compras, ms-resumenes y ms-bff.
2. **docker:** construye las 4 imágenes (ms-compras, ms-resumenes, ms-bff y frontend) y las sube a Docker Hub.
3. **deploy-ec2:** levanta RabbitMQ y los 4 contenedores en la EC2, prueba `/salud` en los puertos 8081, 8082 y 8083, y revisa que el frontend responda en `8090/web/index.html`.

Si un test falla, no se despliega.

### Secrets

| Para qué | Secrets |
|---|---|
| Docker Hub | `DOCKERHUB_USERNAME` · `DOCKERHUB_TOKEN` |
| EC2 | `EC2_HOST` · `EC2_USER` · `EC2_SSH_KEY` |
| RDS | `DB_HOST` · `DB_USER` · `DB_PASSWORD` |
| RabbitMQ | `RABBITMQ_USER` · `RABBITMQ_PASSWORD` |
| AWS S3 (Learner Lab: vencen en cada sesión) | `AWS_ACCESS_KEY_ID` · `AWS_SECRET_ACCESS_KEY` · `AWS_SESSION_TOKEN` |

### Variables (pestaña *Variables*)

| Para qué | Variable |
|---|---|
| Entra ID | `ENTRA_ISSUER` · `ENTRA_JWKS_URI` · `ENTRA_AUDIENCE` |
| Bucket de resúmenes | `S3_BUCKET` |
| Opcionales | `DB_NAME` (por defecto `compras_db`) · `AWS_REGION` (por defecto `us-east-1`) |
