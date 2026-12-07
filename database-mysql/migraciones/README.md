# Migraciones

Scripts SQL de creación y cambios de tablas, en orden, con el formato de Flyway: `V<número>__<descripción>.sql`.

- `V1__esquema_inicial.sql`: tablas consultorios, usuarios, doctores, pacientes, citas y recordatorios.
- `V2__modelo_profesional.sql`: estados FHIR, servicios, horarios, bloqueos, feriados, trigger contra cruces de citas, consentimientos, auditoría, tokens de refresco y seguimiento de WhatsApp.

Una migración ya subida no se edita: cualquier cambio va en un archivo nuevo (`V3__...`).

La V2 crea triggers: si la ejecuta un usuario sin privilegio `SUPER`, MySQL necesita `log_bin_trust_function_creators = 1`.
