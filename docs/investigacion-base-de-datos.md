# Investigación para el diseño de la base de datos

Este documento resume la investigación que respalda el esquema de la Agenda para Consultorios: qué dicen los estándares de salud, la ley peruana y las plataformas de mensajería, y qué decisión de diseño se tomó en cada caso. Las decisiones se aplican en la migración [`V2__modelo_profesional.sql`](../database-mysql/migraciones/V2__modelo_profesional.sql).

> Nota: el resumen legal es una guía técnica para el diseño, no asesoría legal. Antes de vender el sistema conviene validarlo con un abogado especializado en protección de datos.

---

## 1. Estándar de interoperabilidad en salud: HL7 FHIR R5

FHIR es el estándar internacional de HL7 para intercambiar información clínica. Su recurso **Appointment** describe una cita y su recurso **Schedule/Slot** describe la disponibilidad de un profesional. Modelar la base parecida a FHIR permite, en el futuro, exponer una API FHIR o integrarse con historias clínicas electrónicas sin rediseñar.

### 1.1 Estados de la cita (Appointment.status)

FHIR R5 define estos estados: `proposed`, `pending`, `booked`, `arrived`, `fulfilled`, `cancelled`, `noshow`, `entered-in-error`, `checked-in` y `waitlist`.

| FHIR R5 | Estado en la BD | Uso en el consultorio |
|---|---|---|
| pending | `PENDIENTE` | Reservada, el paciente aún no confirma |
| booked | `CONFIRMADA` | El paciente confirmó (por ejemplo, con el botón de WhatsApp) |
| arrived / checked-in | `EN_ESPERA` | El paciente llegó y espera en sala |
| fulfilled | `ATENDIDA` | Se realizó la atención |
| cancelled | `CANCELADA` | Cancelada por el paciente o por el consultorio |
| noshow | `NO_ASISTIO` | El paciente no vino |
| entered-in-error | `REGISTRO_ERRONEO` | Se creó por error; no cuenta en reportes ni ocupa horario |

**Decisión**: se agregaron `EN_ESPERA` y `REGISTRO_ERRONEO`. No se usan `proposed` ni `waitlist` porque un consultorio pequeño no negocia horarios con varios participantes ni maneja lista de espera en esta versión.

### 1.2 Otros elementos de Appointment

| Elemento FHIR | Qué es | Columna en la BD |
|---|---|---|
| `cancellationReason`, `cancellationDate` | Motivo y fecha de la última cancelación | `citas.cancelada_por_tipo`, `citas.motivo_cancelacion`, `citas.cancelada_en`, `citas.cancelada_por` |
| `serviceType` | Servicio que se presta | Tabla `servicios` y `citas.servicio_id` |
| `previousAppointment` | Cita anterior relacionada | `citas.cita_anterior_id` (reprogramaciones) |
| `patientInstruction` | Indicaciones para el paciente (ayuno, qué traer) | `servicios.instrucciones_paciente` |
| `participant` (actor, status) | Participantes y si aceptaron | `citas.doctor_id`, `citas.paciente_id`, `citas.confirmada_en`, `citas.confirmada_via` |
| `created` | Fecha de creación | `citas.creado_en`, `citas.creado_por` |

**Decisión**: una restricción `CHECK` exige que toda cita `CANCELADA` tenga fecha y tipo de cancelación, y que toda cita `CONFIRMADA` tenga fecha de confirmación. Así los reportes de cancelaciones e inasistencias siempre tienen datos completos.

### 1.3 Disponibilidad: Schedule y Slot

En FHIR, un **Schedule** agrupa la disponibilidad de un profesional y cada **Slot** es un bloque de tiempo con estado `free`, `busy`, `busy-unavailable`, `busy-tentative` o `entered-in-error`. FHIR menciona como ejemplo un horario semanal de lunes a viernes con 8 citas de 1 hora: un Schedule con 40 Slots.

**Decisión**: guardar un Slot por cada bloque crece sin límite y obliga a regenerarlos cuando cambia el horario. En su lugar se guardan las **reglas** y los espacios libres se calculan al consultar:

```
espacios libres = horarios_doctor (reglas semanales)
                − feriados
                − bloqueos_agenda   (equivale a Slot busy-unavailable)
                − citas activas     (equivale a Slot busy)
```

- `horarios_doctor`: día de la semana (ISO-8601, 1 = lunes, igual que `java.time.DayOfWeek`), hora de inicio y fin, y vigencia. Permite turnos partidos (mañana y tarde) y cambios de horario sin perder el historial.
- `bloqueos_agenda`: vacaciones, capacitaciones o mantenimiento. Si `doctor_id` es NULL bloquea a todo el consultorio.
- `feriados`: con `consultorio_id` NULL son nacionales; con valor son días propios del consultorio. La migración carga los feriados nacionales de 2026 y 2027 publicados en gob.pe.

---

## 2. Prevención de cruces de citas

PostgreSQL tiene restricciones de exclusión (`EXCLUDE USING gist`) que impiden rangos de tiempo superpuestos directamente en la base. **MySQL no tiene un equivalente.** Validar solo en el backend con un `SELECT` y luego un `INSERT` no es seguro: el manual de MySQL explica que una lectura normal no protege contra otra transacción que inserta entre ambos pasos, y recomienda lecturas con bloqueo (`FOR UPDATE` / `FOR SHARE`).

**Decisión**: dos triggers (`trg_citas_sin_cruce_ins` y `trg_citas_sin_cruce_upd`) que, antes de guardar una cita activa:

1. Bloquean la fila del doctor con `SELECT ... FOR UPDATE`, así las reservas de un mismo doctor se procesan una tras otra.
2. Buscan cruces con `LOCK IN SHARE MODE`, que lee siempre lo último confirmado aunque la transacción haya leído antes.
3. Si hay cruce, lanzan el error `45000` con el texto `CITA_CRUZADA`, que el backend convierte en un mensaje amigable.

Dos rangos `[a, b)` y `[c, d)` se cruzan si `a < d AND c < b`, así que una cita de 10:00 a 10:30 y otra de 10:30 a 11:00 **no** se cruzan. Las citas `CANCELADA`, `NO_ASISTIO` y `REGISTRO_ERRONEO` liberan el horario.

**Prueba realizada**: con dos sesiones simultáneas en MySQL 8.0.46, ambas abren una transacción, leen la tabla y luego intentan reservar el mismo horario. La segunda espera a que la primera confirme y recibe `CITA_CRUZADA`; solo queda una cita guardada.

Feriados, bloqueos y horario de atención **no** se validan en el trigger, sino en el servicio de disponibilidad del backend, porque recepción a veces necesita registrar una cita fuera de horario (una urgencia, un sobrecupo autorizado).

---

## 3. Multi-consultorio (multi-tenant)

Hay tres formas habituales de separar a los clientes de un SaaS: una base por cliente, un esquema por cliente o una columna `tenant_id` compartida. Para consultorios pequeños, la columna compartida es la más barata de operar (una sola base en Railway o Render) y la más simple de migrar.

**Decisión**: columna `consultorio_id` en las tablas principales, y además **llaves foráneas compuestas** `(doctor_id, consultorio_id)` y `(paciente_id, consultorio_id)` en `citas`. Así la base rechaza una cita que mezcle un doctor o paciente de otro consultorio, aunque el backend tenga un error. Probado: el `INSERT` falla con el error 1452.

En el backend, todas las consultas deben filtrar por el `consultorio_id` del usuario del JWT (por ejemplo, con un filtro de Hibernate).

---

## 4. Ley 29733 de Protección de Datos Personales (Perú)

### 4.1 Lo que dice la norma

- La información de salud es un **dato sensible**. Para tratar datos sensibles, el consentimiento debe darse **por escrito** (art. 13.6) y ser **previo, informado, expreso e inequívoco** (art. 13.5).
- Según la Autoridad Nacional de Protección de Datos Personales, el consentimiento escrito puede ser **digital**: firma manuscrita, firma digital o cualquier mecanismo que identifique al titular, incluido aceptar un texto con un clic cuando hay una forma de identificarlo.
- El art. 14 exceptúa del consentimiento el tratamiento de datos de salud necesario para la prevención, el diagnóstico o el tratamiento, cuando lo hacen establecimientos o profesionales de salud con secreto profesional. Otros usos, como la publicidad, sí requieren consentimiento.
- El nuevo Reglamento (D.S. 016-2024-JUS, publicado el 30 de noviembre de 2024 y vigente desde el 30 de marzo de 2025) agrega, entre otros:
  - Notificar a la Autoridad y a los afectados un incidente de seguridad dentro de **48 horas**.
  - Designar un **Oficial de Datos Personales** cuando se tratan datos sensibles como actividad principal, con plazos de 1 a 4 años según el tamaño de la empresa.
  - Derecho a la **portabilidad**: entregar los datos en un formato estructurado y legible por máquina.

### 4.2 Decisiones de diseño

| Requisito | Decisión |
|---|---|
| Consentimiento escrito, con prueba | Tabla `consentimientos` de **solo inserción**: cada aceptación o revocación es una fila con medio, versión del texto informativo, evidencia (PDF firmado o id del mensaje), IP, usuario y fecha. El estado vigente es la última fila por paciente y tipo. |
| Consentimientos separados por finalidad | Tipos distintos: `TRATAMIENTO_DATOS`, `RECORDATORIOS_WHATSAPP`, `RECORDATORIOS_EMAIL`, `RECORDATORIOS_TELEGRAM` y `PUBLICIDAD`. Los recordatorios de la cita no dependen de aceptar publicidad. |
| Revocación en cualquier momento | Se inserta una fila con `otorgado = FALSE`. El backend actualiza `pacientes.acepta_recordatorios` en la misma transacción para que el scheduler no tenga que recalcular el historial. |
| Trazabilidad y detección de incidentes | Tabla `auditoria` con usuario, acción (incluye `VER` y `EXPORTAR`), entidad, cambios en JSON, IP y hora con milisegundos. Sirve para saber quién vio o cambió la ficha de un paciente y para investigar un incidente dentro de las 48 horas. |
| No borrar datos clínicos por accidente | Borrado lógico (`eliminado_en`) y llaves foráneas `RESTRICT`. |
| Portabilidad | El modelo relacional permite exportar todo lo de un paciente con consultas simples por `paciente_id`. |
| Minimización en los mensajes | Regla para el backend: el recordatorio dice fecha, hora, consultorio y doctor, pero **no** el motivo ni el diagnóstico, porque el mensaje pasa por servidores de terceros (Meta, Google, Telegram). |

### 4.3 Historia clínica electrónica (referencia)

La Ley 30024 define la **trazabilidad** como poder vincular cada acción sobre la información con una persona, dejando registro de cada acceso, y da al paciente el derecho de saber quién vio su historia, cuándo y desde qué establecimiento. Este sistema es una agenda, no una historia clínica, pero la tabla `auditoria` sigue el mismo principio para que el producto pueda crecer en esa dirección.

---

## 5. WhatsApp Cloud API: opt-in y categorías de mensaje

- Meta exige que, antes de escribirle a una persona, la empresa obtenga su **opt-in**: debe indicar claramente que la persona acepta recibir mensajes y **el nombre de la empresa** que se los enviará. Se puede recoger por web, en persona, en papel o por teléfono, y no tiene que ser específico de WhatsApp. Meta recomienda explicar cómo darse de baja y respetarlo.
- Un mensaje es de categoría **utility** (más barata que marketing) si no tiene intención promocional y es específico de una transacción del usuario. Un recordatorio que solo da fecha, hora y lugar entra en esa categoría; si se le agrega una promoción, pasa a ser **marketing**.
- El webhook de WhatsApp informa los estados `sent`, `delivered`, `read` y `failed` de cada mensaje, identificado por su `wamid`.

**Decisiones**:

| Requisito | Decisión |
|---|---|
| Opt-in con nombre de la empresa | `consentimientos` con tipo `RECORDATORIOS_WHATSAPP` y `version_texto`, que apunta al texto exacto que vio el paciente (debe incluir el nombre del consultorio). |
| Baja por WhatsApp | Medio `RESPUESTA_WHATSAPP`, con el `wamid` como evidencia. |
| Estados del webhook | `recordatorios.estado` suma `ENTREGADO` y `LEIDO`, con `entregado_en` y `leido_en`. `id_mensaje_externo` es único para encontrar el recordatorio cuando llega el webhook. |
| Confirmar o cancelar con botón | `recordatorios.respuesta` (`CONFIRMA`, `CANCELA`, `REPROGRAMAR`) y `respondido_en`; la cita guarda `confirmada_via = 'WHATSAPP'`. |
| Plantillas aprobadas | `recordatorios.plantilla` guarda el nombre de la plantilla utility usada. |
| Reintentos sin saturar la API | `intentos` y `proximo_intento_en` para reintentar con espera creciente, con el índice `(estado, proximo_intento_en)`. |

---

## 6. Auditoría, borrado lógico y concurrencia

- **Quién y cuándo**: `creado_en`, `actualizado_en`, `creado_por` y `actualizado_por` en las tablas principales. El backend llena `*_por` con el usuario del JWT (por ejemplo, con `AuditorAware` de Spring Data JPA).
- **Borrado lógico**: `eliminado_en` en consultorios, usuarios, doctores y pacientes. Las consultas normales filtran `eliminado_en IS NULL` (por ejemplo, con `@SQLRestriction` de Hibernate). Si se "elimina" un paciente y vuelve, se restaura en vez de crear otro, porque su documento sigue siendo único.
- **Bloqueo optimista**: columna `version` en `citas` y `pacientes` para `@Version` de JPA. Si dos recepcionistas editan la misma cita a la vez, la segunda recibe un aviso en vez de pisar los cambios de la primera.
- **Seguridad de cuentas**: `usuarios.intentos_fallidos` y `bloqueado_hasta` para frenar ataques de fuerza bruta, y la tabla `tokens_refresco`, que guarda solo el hash SHA-256 del token de refresco para poder cerrar sesiones.

---

## 7. Zona horaria America/Lima

Perú usa UTC-5 todo el año y no tiene horario de verano. Por eso se decidió guardar las fechas como `DATETIME` en **hora local de Lima**:

- Lo que se guarda es lo que ve el usuario, sin conversiones en reportes ni en el scheduler.
- MySQL arranca con `--default-time-zone=-05:00`, así `NOW()` coincide con la hora de Lima.
- En el backend se usará `LocalDateTime` y la conexión JDBC con `connectionTimeZone=America/Lima`.
- `consultorios.zona_horaria` queda guardada por si algún día el sistema se usa fuera de Perú. En ese caso habría que migrar a UTC, y la columna dice desde qué zona convertir.

---

## 8. Detalles técnicos de MySQL

- **Triggers y binlog**: con el binlog activo (lo normal en MySQL 8), un usuario sin privilegio `SUPER` no puede crear triggers salvo que `log_bin_trust_function_creators = 1`. Se comprobó: la V2 falla con el error 1419 como usuario normal y funciona con la opción. El `docker-compose.yml` ya la activa; en Railway o Render hay que activarla también.
- **Las migraciones DDL no se revierten**: si una migración falla a la mitad, MySQL no deshace los `ALTER TABLE` ya hechos. En local se arregla con `docker compose down -v`; en producción, siempre se prueba antes en una copia.
- **Restricciones de MySQL que se respetaron**: un `CHECK` no puede usar una columna `AUTO_INCREMENT`, y una llave foránea sobre la columna base de una columna generada no puede usar `CASCADE` ni `SET NULL`.
- **Compatibilidad**: los scripts se probaron en **MySQL 8.0.46** y **MariaDB 10.11**.

---

## Fuentes

**Estándares de salud**
- HL7 FHIR R5, AppointmentStatus: https://www.hl7.org/fhir/codesystem-appointmentstatus.html
- HL7 FHIR R5, definiciones de Appointment: https://www.hl7.org/fhir/appointment-definitions.html
- HL7 FHIR R5, Slot: https://www.hl7.org/fhir/slot.html

**Normativa peruana**
- Ley 29733, texto (El Peruano): https://diariooficial.elperuano.pe/Normas/obtenerDocumento?idNorma=23
- Autoridad Nacional de Protección de Datos Personales, opinión sobre el consentimiento para datos sensibles: https://cdn.www.gob.pe/uploads/document/file/4412575/Sobre%20consentimiento%20para%20el%20tratamiento%20de%20datos%20personales%20sensibles.pdf
- D.S. 016-2024-JUS, nuevo Reglamento: https://www.gob.pe/institucion/anpd/normas-legales/6554453-16-2024-jus
- El Peruano, cambios del nuevo Reglamento: https://elperuano.pe/noticia/258993-proteccion-de-datos-personales-ejecutivo-aprueba-nuevo-reglamento-de-la-ley-n-29733
- Pérez-Llorca, resumen del nuevo Reglamento: https://www.perezllorca.com/es-pe/actualidad/articulos/se-aprueba-nuevo-reglamento-de-la-ley-de-proteccion-de-datos-personales/
- Ley 30024, Registro Nacional de Historias Clínicas Electrónicas: https://www.congreso.gob.pe/Docs/DGP/DIDP/files/ley_30024.pdf
- Feriados 2026 (gob.pe): https://www.gob.pe/feriados/53-fiestas-patrias
- Feriados 2026, lista completa (El Comercio): https://elcomercio.pe/respuestas/cuando/feriados-2026-en-peru-calendario-completo-con-todos-los-feriados-tdpe-noticia/

**WhatsApp**
- Meta, Get opt-in for WhatsApp: https://developers.facebook.com/documentation/business-messaging/whatsapp/getting-opt-in
- Meta, Template categorization: https://developers.facebook.com/documentation/business-messaging/whatsapp/templates/template-categorization

**Base de datos**
- MySQL 8.0, Locking Reads: https://dev.mysql.com/doc/refman/8.0/en/innodb-locking-reads.html
- SQL for Devs, rangos de tiempo sin superposición (PostgreSQL vs MySQL): https://sqlfordevs.com/non-overlapping-time-ranges
- Redgate, modelo de datos para citas y horarios: https://www.red-gate.com/blog/a-database-model-to-manage-appointments-and-organize-schedules/
