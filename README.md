# Eventos · Semana 8 · Microservicios + RabbitMQ

Sistema de venta de entradas para eventos con **mensajería asíncrona** (RabbitMQ). Login y roles con **Microsoft Entra ID**, peticiones por **AWS API Gateway** y despliegue con Docker en **EC2** mediante GitHub Actions.

## Microservicios

| Microservicio | Rol en la mensajería | Qué hace | Almacenamiento | Puerto |
|---|---|---|---|---|
| [**ms-compras**](ms-compras/README.md) | Productor | Eventos, compras y estadísticas por evento | MySQL `compras_db` (RDS) | 8081 |
| [**ms-resumenes**](ms-resumenes/README.md) | Consumidor | Guarda los tickets de la cola 1 y genera el resumen de compra | **MySQL `resumenes_db`** (RDS, tabla `ticket`) + **AWS S3** | 8082 |

Los microservicios **no se llaman por HTTP**: se comunican solo por RabbitMQ. Cada uno tiene **su propia base de datos** en el mismo servidor RDS.

## Mensajería (RabbitMQ)

| Elemento | Nombre | Qué lleva |
|---|---|---|
| Exchange (direct) | `compras.exchange` | — |
| Cola 1 | `boletas.queue` · routing key `boleta.creada` | Tickets de compras exitosas |
| Cola 2 | `boletas_error.queue` · routing key `boleta.error` | Errores: compras fallidas (404 / 409) y tickets que ms-resumenes no pudo guardar |

- Las colas son **durables**. Si ms-resumenes está caído, ms-compras sigue vendiendo y los tickets esperan en la cola 1.
- RabbitMQ corre en su propio contenedor. El puerto 5672 **no está expuesto**: los microservicios llegan a él por la red interna de Docker (`cloudnative-net`). El panel (15672) está abierto solo para la IP del equipo.

## Flujo

```mermaid
flowchart LR
    U["Usuario<br/>(Postman)"]
    E["Microsoft Entra ID<br/>login + roles"]
    G["AWS API Gateway<br/>autorizador JWT"]

    subgraph EC2["AWS EC2 · Docker"]
        C["ms-compras :8081<br/>PRODUCTOR"]
        Q1["RabbitMQ · cola 1<br/>boletas.queue"]
        Q2["RabbitMQ · cola 2<br/>boletas_error.queue"]
        R["ms-resumenes :8082<br/>CONSUMIDOR"]
    end

    DB1[("RDS MySQL<br/>compras_db")]
    DB2[("RDS MySQL<br/>resumenes_db · tabla ticket")]
    S3[("AWS S3<br/>resúmenes .txt")]

    U -- "1 · login" --> E
    E -- "2 · token con roles" --> U
    U -- "3 · petición + token" --> G
    G --> C
    G --> R
    C -- "4 · guarda la compra" --> DB1
    C -- "5 · publica el ticket" --> Q1
    C -. "compra fallida" .-> Q2
    Q1 -- "6 · POST /procesar" --> R
    R -. "no se pudo guardar" .-> Q2
    R -- "7 · guarda el ticket" --> DB2
    R -- "8 · sube el resumen" --> S3
```

Las flechas punteadas van a la cola 2 (errores).

## Roles

Se asignan en Entra ID (*Aplicaciones empresariales → Usuarios y grupos*) y llegan en el claim `roles` del token.

| Rol | Qué puede hacer |
|---|---|
| **ADMIN** | Crear eventos, ver todas las compras (también las desactivadas), desactivar compras, ver estadísticas por evento, procesar la cola 1 y borrar resúmenes de S3 |
| **CLIENTE** | Reservar entradas, ver o filtrar **sus** compras, y generar, subir, modificar y descargar resúmenes |

## API Gateway

Todas las rutas `/api/**` están registradas en una **API HTTP** con un **autorizador JWT** que usa el emisor y la audiencia de Entra ID. Sin token responde **401** antes de llegar a la EC2. La colección de Postman está en [`postman/`](postman/).

## Correr en tu computador

```bash
cp .env.example .env                                               # ENTRA_*, RABBITMQ_*, S3 y AWS
docker network create cloudnative-net                              # solo la primera vez
docker compose -f deploy/compose.rabbit.yml --env-file .env up -d  # RabbitMQ (panel: http://localhost:15672)
docker compose up -d mysql-compras                                 # MySQL local
```

Luego ejecuta `MsComprasApplication` (8081) y `MsResumenesApplication` (8082) desde el IDE. Las variables se leen del `.env`. Las 3 credenciales de AWS van como variables de entorno de la ejecución.

## Despliegue (GitHub Actions)

Cada push a `main` ejecuta 3 jobs:

1. **tests:** `mvn verify` de los 2 microservicios.
2. **docker:** construye las imágenes y las sube a Docker Hub.
3. **deploy-ec2:** levanta RabbitMQ y los microservicios en la EC2 y prueba `/salud`.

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
