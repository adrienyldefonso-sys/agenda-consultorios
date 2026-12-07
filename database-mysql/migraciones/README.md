# Migraciones

Scripts SQL de creación y cambios de tablas, en orden, con el formato de Flyway: `V<número>__<descripción>.sql`.

- `V1__esquema_inicial.sql`: tablas consultorios, usuarios, doctores, pacientes, citas y recordatorios.

Una migración ya subida no se edita: cualquier cambio va en un archivo nuevo (`V2__...`).
