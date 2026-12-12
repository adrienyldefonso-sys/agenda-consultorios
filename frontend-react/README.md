# Frontend (React)

Interfaz web de la agenda, pensada para la recepcionista que la usa todo el día: calendario por doctor, registro de pacientes, consentimientos y seguimiento de los recordatorios de WhatsApp.

## Stack

| Tema | Elección |
|---|---|
| Base | React 19 + TypeScript + Vite |
| Estilos | Tailwind CSS 4 (sin librería de componentes; diálogos con `<dialog>` nativo) |
| Calendario | FullCalendar 6: vistas día, semana, mes y lista; arrastrar o estirar una cita para reprogramarla |
| Datos del servidor | TanStack Query (caché, recarga al volver a la pestaña, invalidación tras cada cambio) |
| Rutas | React Router 7, con cada página cargada bajo demanda (`lazy`) |
| Pruebas | Vitest + Testing Library + jsdom |
| Lint | oxlint |

## Cómo ejecutarlo

Con el backend corriendo en `http://localhost:8080` (ver `../backend-springboot/README.md`):

```powershell
cd frontend-react
npm install
npm run dev
```

Abre http://localhost:5173 e inicia sesión con un usuario demo, por ejemplo `recepcion@consultoriodemo.pe` / `Demo1234!` (también `admin@` y `dra.quispe@`).

En desarrollo, Vite reenvía `/api` al backend, así que el navegador ve un solo origen y no hace falta CORS. En producción la URL del backend se define en `VITE_API_URL` (ver `.env.example`).

**Si el puerto 8080 está ocupado** por otro programa (pasa con Oracle Database XE, Jenkins o Tomcat), el login falla o el navegador pide un usuario y contraseña que no son de la agenda. Para averiguar qué programa es, corre `netstat -ano | findstr :8080` y luego `tasklist /FI "PID eq <número>"`. Para usar otro puerto, levanta el backend y el frontend así:

```powershell
# Terminal 1 (backend-springboot)
$env:PORT="8081"; .\mvnw.cmd spring-boot:run
# Terminal 2 (frontend-react)
$env:BACKEND_URL="http://localhost:8081"; npm run dev
```

| Comando | Qué hace |
|---|---|
| `npm run dev` | Servidor de desarrollo con recarga en caliente |
| `npm test` | Pruebas (17) |
| `npm run lint` | Revisión de código con oxlint |
| `npm run build` | Revisión de tipos y build de producción en `dist/` |

## Pantallas

- **Login**: recupera la sesión al recargar la página sin volver a pedir la contraseña.
- **Agenda**: calendario por doctor (o todos). Seleccionar un horario libre abre el formulario de cita; arrastrar una cita pide confirmación y la reprograma (la original queda cancelada y enlazada a la nueva, como en FHIR). Si el horario está fuera de la disponibilidad, se muestran los motivos y se puede registrar como sobrecupo autorizado. Las canceladas y las inasistencias se ven tachadas.
- **Detalle de cita**: confirmar (indicando el medio), registrar llegada, atender, cancelar, marcar inasistencia o anular, según el estado y el rol. Muestra el seguimiento de los recordatorios: canal, enviado, entregado, leído, reintentos y si el paciente confirmó o canceló desde WhatsApp.
- **Pacientes**: búsqueda por nombre, DNI o celular con paginación, registro y edición con validación en el navegador (DNI de 8 dígitos, celular peruano).
- **Ficha del paciente**: datos de contacto, consentimientos vigentes con su historial, y registro de aceptación o revocación con medio y evidencia (Ley 29733).

Los botones y pantallas se adaptan al rol del token: el doctor solo ve su agenda, y solo administración y recepción agendan o registran consentimientos.

## Decisiones técnicas

- **Tokens.** El de acceso (15 min) vive solo en memoria y el de refresco en `localStorage`, para no pedir la contraseña al recargar. Si una llamada responde `401`, el cliente renueva los tokens y la repite.
- **Refresco de un solo vuelo.** Si varias llamadas reciben `401` a la vez, comparten una misma renovación. Es necesario porque el backend detecta la reutilización de un token de refresco y, si se usara dos veces, cerraría todas las sesiones del usuario.
- **Errores claros.** Los `ProblemDetail` del backend se muestran con su detalle, los campos inválidos debajo de cada input y los motivos de disponibilidad en lista.
- **Hora de Lima.** La API trabaja con hora local sin zona (`2026-12-15T10:30:00`); el frontend convierte con la hora local del equipo, sin pasar por UTC.
- **Peso inicial.** FullCalendar es la mitad del código: solo se descarga al abrir la agenda.

```
src/
├── api/          Cliente HTTP (tokens y errores), tipos y llamadas a la API
├── sesion/       Contexto de sesión y recuperación al abrir la página
├── componentes/  Layout, formularios, detalle de cita, consentimientos, UI base
├── paginas/      Login, Agenda, Pacientes, ficha del paciente
├── util/         Fechas, etiquetas en español, validaciones
└── pruebas/      Configuración de Vitest
```
