# Docker

Archivos para levantar el proyecto en local con Docker Compose. Hay dos modos:

| Modo | Comando | Qué levanta |
|---|---|---|
| Solo base de datos | `docker compose up -d` | MySQL 8 con el esquema y los datos demo. El backend y el frontend se corren aparte (IDE, `mvnw`, `npm run dev`). |
| Sistema completo | `docker compose --profile completo up -d --build` | MySQL + backend (imagen de `backend-springboot/Dockerfile`) + frontend servido por Nginx. |

## Levantar la base de datos

Desde PowerShell, dentro de `docker/`:

```powershell
Copy-Item .env.example .env
docker compose up -d
docker compose ps          # espera a que diga "healthy"
```

Al arrancar por primera vez, MySQL ejecuta en orden:

1. `database-mysql/migraciones/V1__esquema_inicial.sql` (crea las tablas base)
2. `database-mysql/migraciones/V2__modelo_profesional.sql` (modelo profesional: disponibilidad, consentimientos, auditoría, trigger contra cruces)
3. `database-mysql/semillas/datos_demo.sql` (carga los datos de prueba)

> Si ya levantaste la base con la versión anterior, los scripts nuevos no se ejecutan solos. Haz `docker compose down -v` y luego `docker compose up -d`.

## Conectarse

```powershell
docker exec -it agenda-mysql mysql -uagenda -pagenda_local_123 agenda_consultorios
```

O desde DBeaver / MySQL Workbench: `localhost:3306`, usuario `agenda`, contraseña `agenda_local_123`, base `agenda_consultorios`.

## Volver a cargar los scripts

Los scripts solo corren cuando el volumen está vacío. Para borrar todo y empezar de cero:

```powershell
docker compose down -v
docker compose up -d
```

## Levantar todo el sistema

Desde `docker/`, con el `.env` ya creado:

```powershell
docker compose --profile completo up -d --build
docker compose --profile completo ps     # espera a que backend diga "healthy" (1-2 minutos)
```

- Frontend: http://localhost:5173 (usuario `admin@consultoriodemo.pe`, contraseña `Demo1234!`)
- API y Swagger: http://localhost:8080/swagger-ui.html
- Salud del backend: http://localhost:8080/actuator/health

El frontend usa Nginx, que reenvía `/api` al contenedor del backend, así que no hay problemas de CORS. El backend arranca con el perfil `prod` y Flyway aplica solo la migración V3 (V1 y V2 ya las cargó MySQL al iniciar).

Si el 8080 o el 5173 están ocupados en tu PC, cámbialos en `.env`:

```
BACKEND_PORT=8081
FRONTEND_PORT=5174
```

Para apagar todo: `docker compose --profile completo down` (agrega `-v` para borrar también los datos).

> Para publicar el proyecto en internet (Render, Railway y Vercel) sigue [`docs/DESPLIEGUE.md`](../docs/DESPLIEGUE.md).
