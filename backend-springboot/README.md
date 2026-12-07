# Backend (Spring Boot)

API REST de la agenda.

- Java 21 y Maven
- Spring Security + JWT para el inicio de sesión
- Tarea programada `@Scheduled` cada 15 minutos que busca las citas de las próximas 24 horas y dispara los recordatorios
- Módulo de notificaciones separado (paquete `notificaciones`) con un canal por servicio: WhatsApp Cloud API, correo (Gmail SMTP) y Telegram

> Estado: pendiente. Aquí se generará el proyecto Spring Boot.
