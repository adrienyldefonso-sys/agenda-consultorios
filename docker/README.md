# Docker

Archivos para levantar el proyecto en local. Por ahora solo incluye la base de datos (MySQL 8); el backend y el frontend se agregarán en sus ramas.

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

> Estado: base de datos lista. Backend y frontend pendientes.
