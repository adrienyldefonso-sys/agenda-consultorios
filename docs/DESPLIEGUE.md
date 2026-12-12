# Despliegue gratuito

Guía paso a paso para publicar la Agenda en internet sin pagar nada, con servicios vigentes a diciembre de 2026.

| Pieza | Servicio | Plan gratuito |
|---|---|---|
| Base de datos MySQL | [Railway](https://railway.com) | 5 USD de uso al mes, suficiente para una base pequeña |
| Backend Spring Boot | [Render](https://render.com) | Web service con Docker; se duerme tras 15 minutos sin tráfico |
| Frontend React | [Vercel](https://vercel.com) | Hobby, sitio estático con HTTPS y CDN |

```mermaid
flowchart LR
    U[Navegador] -->|HTTPS| V[Vercel<br/>React + Vite]
    V -->|"/api/v1 (CORS)"| R[Render<br/>Spring Boot en Docker]
    R -->|JDBC| M[(Railway<br/>MySQL)]
    R -->|recordatorios| W[WhatsApp Cloud API]
    P[cron-job.org] -.->|"ping cada 10 min"| R
```

¿Por qué esta combinación? Aiven retiró su MySQL gratuito en noviembre de 2026, Render solo regala PostgreSQL (y lo borra a los 30 días) y TiDB no admite triggers, que este proyecto usa para impedir citas cruzadas. Railway sí da MySQL real con usuario root, así que la migración V2 crea su trigger sin problemas.

> Nunca subas contraseñas ni tokens a GitHub. Todos los secretos van en las variables de entorno de cada servicio.

---

## 1. Base de datos en Railway

1. Entra a Railway con tu cuenta de GitHub.
2. **New Project → Database → MySQL**. Espera a que el servicio diga *Active*.
3. Abre el servicio MySQL → pestaña **Variables** y anota `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER` (es `root`), `MYSQLPASSWORD` y `MYSQLDATABASE` (es `railway`). Para conectarte desde fuera usa los datos públicos de **Settings → Networking → TCP Proxy** (algo como `xxxx.proxy.rlwy.net:12345`).
4. Arma la URL JDBC con el host y el puerto **públicos**:

   ```
   jdbc:mysql://xxxx.proxy.rlwy.net:12345/railway?connectionTimeZone=America/Lima&characterEncoding=UTF-8
   ```

   `connectionTimeZone=America/Lima` es importante: el servidor de Railway está en UTC y las citas se guardan en hora de Lima.

No crees las tablas a mano: el backend las crea con Flyway (V1, V2 y V3) la primera vez que arranca.

## 2. Backend en Render

1. Entra a Render con GitHub y dale acceso al repositorio `agenda-consultorios`.
2. **New → Blueprint** y elige el repositorio. Render lee [`render.yaml`](../render.yaml) y propone el servicio `agenda-backend` (Docker, plan Free).
3. Completa las variables que pide:

   | Variable | Valor |
   |---|---|
   | `DB_URL` | La URL JDBC del paso 1 |
   | `DB_USER` | `root` |
   | `DB_PASSWORD` | El `MYSQLPASSWORD` de Railway |
   | `CORS_ORIGENES` | Déjala en `http://localhost:5173` por ahora; se cambia en el paso 4 |
   | `WHATSAPP_*` | Vacías por ahora (ver paso 6) |

   `JWT_SECRETO` la genera Render sola con un valor aleatorio.
4. **Apply**. La primera compilación tarda unos 5 a 8 minutos. Cuando termine, abre `https://agenda-backend-xxxx.onrender.com/actuator/health`: debe responder `{"status":"UP"}`.
5. Swagger queda en `https://agenda-backend-xxxx.onrender.com/swagger-ui.html`.

Si el log muestra `Public Key Retrieval is not allowed`, agrega `&allowPublicKeyRetrieval=true` al final de `DB_URL`.

## 3. Cargar los datos demo

Con el backend ya arrancado una vez (las tablas existen), abre MySQL Workbench o DBeaver:

1. Nueva conexión con el host y el puerto públicos de Railway, usuario `root`, la contraseña de Railway y la base `railway`.
2. Abre [`database-mysql/semillas/datos_demo.sql`](../database-mysql/semillas/datos_demo.sql) y ejecútalo completo (el rayo ⚡ en Workbench).

Usuarios demo (contraseña `Demo1234!`): `admin@consultoriodemo.pe`, `dra.quispe@consultoriodemo.pe` y `recepcion@consultoriodemo.pe`. Las citas demo se generan con fechas relativas al día en que se cargó el script.

## 4. Frontend en Vercel

1. Entra a Vercel con GitHub → **Add New → Project** → importa `agenda-consultorios`.
2. **Root Directory:** `frontend-react`. Vercel detecta Vite solo (además está [`vercel.json`](../frontend-react/vercel.json), que hace que las rutas como `/agenda` no den 404 al recargar).
3. **Environment Variables:**

   | Variable | Valor |
   |---|---|
   | `VITE_API_URL` | `https://agenda-backend-xxxx.onrender.com` (sin `/` al final) |
   | `VITE_MODO_DEMO` | `true` si quieres que el login muestre el usuario demo |

4. **Deploy**. Te da una URL como `https://agenda-consultorios.vercel.app`.
5. Vuelve a Render → `agenda-backend` → **Environment** y cambia `CORS_ORIGENES` a esa URL exacta (sin `/` al final). Si quieres permitir varias, sepáralas con comas. Guarda: Render se vuelve a desplegar solo.

Las variables `VITE_*` se leen al compilar, así que si cambias alguna en Vercel hay que hacer **Redeploy**.

## 5. Mantener despierto el backend

El plan gratuito de Render apaga el servicio tras 15 minutos sin visitas y tarda cerca de un minuto en volver (el login muestra el aviso "El servidor está despertando"). Mientras duerme, el programador de recordatorios tampoco corre. Para evitarlo:

1. Crea una cuenta gratis en [cron-job.org](https://cron-job.org) (o UptimeRobot).
2. Nuevo cron job: URL `https://agenda-backend-xxxx.onrender.com/actuator/health`, cada **10 minutos**.

Un solo servicio despierto todo el mes usa unas 744 de las 750 horas gratuitas de Render.

## 6. WhatsApp Cloud API (cuando esté lista la app de Meta)

En Render → **Environment** agrega:

| Variable | Dónde se obtiene |
|---|---|
| `WHATSAPP_HABILITADO` | `true` |
| `WHATSAPP_PHONE_NUMBER_ID` | Meta for Developers → WhatsApp → Configuración de la API |
| `WHATSAPP_TOKEN` | Token de acceso (el temporal dura 24 horas; para algo estable crea un usuario del sistema) |
| `WHATSAPP_TOKEN_VERIFICACION` | Una palabra secreta que inventas tú |
| `WHATSAPP_SECRETO_APP` | Configuración de la app → Básica → Clave secreta de la app |
| `WHATSAPP_PLANTILLA` | Nombre de la plantilla aprobada (por defecto `recordatorio_cita`) |

Luego, en Meta → WhatsApp → Configuración → **Webhook**:

- URL de devolución de llamada: `https://agenda-backend-xxxx.onrender.com/api/v1/webhooks/whatsapp`
- Token de verificación: el mismo valor de `WHATSAPP_TOKEN_VERIFICACION`
- Suscríbete al campo `messages`.

Correo (Gmail) y Telegram se activan igual con `CORREO_HABILITADO`, `SMTP_USUARIO`, `SMTP_PASSWORD`, `CORREO_REMITENTE`, `TELEGRAM_HABILITADO` y `TELEGRAM_TOKEN`.

---

## Integración continua

Cada push y Pull Request a `main` ejecuta [`.github/workflows/ci.yml`](../.github/workflows/ci.yml):

- **Backend:** `./mvnw verify` con Java 21, incluidas las pruebas de integración con MySQL real en Testcontainers.
- **Frontend:** `npm ci`, lint con oxlint, pruebas con Vitest y build de producción.
- **Imágenes Docker:** compila las imágenes del backend y del frontend para comprobar que los Dockerfile funcionan.

Render y Vercel despliegan solos cuando cambia `main`.

## Probar la imagen en local

Antes de publicar, puedes levantar el sistema completo en contenedores (ver [`docker/README.md`](../docker/README.md)):

```powershell
cd docker
docker compose --profile completo up -d --build
```

## Problemas frecuentes

| Síntoma | Causa y solución |
|---|---|
| El login dice que no se pudo conectar | El backend está despertando (espera un minuto) o `VITE_API_URL` está mal escrita. |
| Error de CORS en la consola del navegador | `CORS_ORIGENES` en Render no coincide exactamente con la URL de Vercel. |
| El backend no arranca: `JWT_SECRETO` | Falta la variable; en el blueprint se genera sola. |
| Flyway falla al crear el trigger | El usuario de la base no es `root`. Usa `root` en Railway. |
| `/agenda` da 404 al recargar | El Root Directory de Vercel no es `frontend-react`, así que no lee `vercel.json`. |
