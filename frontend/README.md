# frontend

Página web del sistema de eventos, hecha con **HTML y JavaScript** (sin framework). Inicia sesión con **Microsoft Entra ID** y llama solo al **BFF**: nunca a los microservicios directamente.

Se sirve con **nginx** en un contenedor Docker, en la ruta `/web/`.

[← Volver al README principal](../README.md)

## Archivos

| Archivo | Qué tiene |
|---|---|
| `web/index.html` | Las pantallas: login, eventos, compra, mis compras y panel de administración |
| `web/app.js` | Login con MSAL, llamadas al BFF y armado de las tablas |
| `web/config.js` | Tenant, client ID, scope y dirección del BFF |
| `web/img/` | Imágenes de los eventos |
| `Dockerfile` | Copia `web/` a nginx (`/usr/share/nginx/html/web/`) |

## Cómo funciona

1. **Login:** el botón *Entrar* usa MSAL (`loginRedirect`) y lleva al login de Microsoft.
2. **Token:** al volver, MSAL guarda la sesión y entrega el token con `acquireTokenSilent`. Si venció, lo renueva solo.
3. **Rol:** la página lee el claim `roles` del token y muestra las secciones de ese rol.
4. **Llamadas:** cada petición va al BFF (`/bff/...`) con el header `Authorization: Bearer <token>`.
5. **Errores:** si el BFF responde error, la página muestra el `mensaje` del JSON.

Mostrar u ocultar secciones según el rol es solo comodidad: la seguridad real la aplican el API Gateway, el BFF y los microservicios.

## Qué ve cada rol

| Rol | Puede |
|---|---|
| **CLIENTE** | Ver eventos, comprar entradas, ver sus compras, y subir y descargar el resumen de cada compra en S3 |
| **ADMIN** | Ver eventos, agregar eventos, ver todas las compras (también las desactivadas), subir y descargar resúmenes, procesar la cola 1 y ver las estadísticas por evento |

## Configuración (`web/config.js`)

| Campo | Valor |
|---|---|
| `tenantId` | ID del directorio de Entra ID |
| `clientId` | ID de la aplicación en Entra ID |
| `scope` | Permiso expuesto por la API (`api://<client-id>/datos.leer`) |
| `apiBase` | Dirección del BFF. Vacío = mismo dominio, porque el frontend y el BFF entran por el mismo API Gateway |

No son secretos: son datos públicos de la aplicación.

En Entra ID, la dirección de la página (`https://<api-gateway>/web/index.html`) tiene que estar registrada como **URI de redirección** de tipo **Aplicación de página única (SPA)**.

## Seguridad en el navegador

- Los datos se escriben con `textContent`, nunca con `innerHTML`, para que ningún dato se interprete como HTML.
- No hay secretos en el código: el login lo hace Microsoft y el token lo maneja MSAL.

## Correr con Docker

```bash
docker build -t eventos-frontend ./frontend
docker run -p 8090:80 eventos-frontend
```

Abre `http://localhost:8090/web/index.html`. Para llamar al BFF desde tu computador, la página y el BFF tienen que estar en el mismo dominio (el BFF no tiene CORS configurado). Por eso en la nube los dos entran por el mismo API Gateway.

En la EC2 lo levanta `deploy/compose.ec2.yml` en el puerto **8090**, y GitHub Actions revisa que `/web/index.html` responda después de desplegar.