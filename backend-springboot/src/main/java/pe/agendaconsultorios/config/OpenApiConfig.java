package pe.agendaconsultorios.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;

import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import pe.agendaconsultorios.comun.tenant.ConsultorioActual;

/**
 * Documentación OpenAPI 3. Swagger UI queda en /swagger-ui.html.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI agendaOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Agenda para Consultorios - API")
                .version("v1")
                .description("""
                        API REST para gestionar pacientes y citas de consultorios en Perú, \
                        con recordatorios automáticos por WhatsApp, correo y Telegram.

                        Los estados de cita siguen HL7 FHIR R5 (Appointment.status). \
                        Los errores se devuelven como Problem Details (RFC 9457).""")
                .contact(new Contact().name("Becker y Sheila"))
                .license(new License().name("Todos los derechos reservados")));
    }

    /**
     * Agrega la cabecera X-Consultorio-Id a todas las operaciones de /api.
     * En la rama de autenticación se reemplaza por el token JWT.
     */
    @Bean
    public GlobalOperationCustomizer cabeceraConsultorio() {
        return (operacion, metodo) -> {
            operacion.addParametersItem(new HeaderParameter()
                    .name(ConsultorioActual.CABECERA)
                    .description("Consultorio con el que se trabaja (temporal hasta tener JWT)")
                    .required(true)
                    .schema(new IntegerSchema().format("int64").example(1)));
            return operacion;
        };
    }
}
