package pe.agendaconsultorios.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentación OpenAPI 3. Swagger UI queda en /swagger-ui.html; el botón "Authorize"
 * recibe el token de acceso que devuelve /api/v1/auth/login.
 */
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA = "jwt";

    @Bean
    public OpenAPI agendaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Agenda para Consultorios - API")
                        .version("v1")
                        .description("""
                                API REST para gestionar pacientes y citas de consultorios en Perú, \
                                con recordatorios automáticos por WhatsApp, correo y Telegram.

                                Inicia sesión en POST /api/v1/auth/login (usuarios demo con contraseña \
                                Demo1234!: admin@, recepcion@ y dra.quispe@consultoriodemo.pe) y pega \
                                el tokenAcceso en "Authorize".

                                Los estados de cita siguen HL7 FHIR R5 (Appointment.status). \
                                Los errores se devuelven como Problem Details (RFC 9457).""")
                        .contact(new Contact().name("Becker y Sheila"))
                        .license(new License().name("Todos los derechos reservados")))
                .components(new Components().addSecuritySchemes(ESQUEMA, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA));
    }
}
