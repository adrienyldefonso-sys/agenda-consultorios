package pe.agendaconsultorios.comun.validacion;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * El valor debe ser un celular peruano (9 dígitos que empiezan en 9, con o sin +51).
 * Un valor nulo se considera válido: combinar con {@code @NotBlank} si es obligatorio.
 */
@Documented
@Constraint(validatedBy = TelefonoPeruano.Validador.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface TelefonoPeruano {

    String message() default "debe ser un celular peruano de 9 dígitos que empiece en 9 (por ejemplo 987654321 o +51987654321)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<TelefonoPeruano, String> {
        @Override
        public boolean isValid(String valor, ConstraintValidatorContext contexto) {
            return valor == null || valor.isBlank() || TelefonoPeru.esValido(valor);
        }
    }
}
