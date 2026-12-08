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

import pe.agendaconsultorios.paciente.TipoDocumento;

/**
 * Valida el número de documento según su tipo:
 * DNI = 8 dígitos; carné de extranjería = 9 a 12 dígitos; pasaporte = 6 a 15 letras o números.
 */
@Documented
@Constraint(validatedBy = DocumentoValido.Validador.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface DocumentoValido {

    String message() default "el número de documento no tiene el formato correcto para su tipo";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<DocumentoValido, DocumentoIdentidad> {

        @Override
        public boolean isValid(DocumentoIdentidad documento, ConstraintValidatorContext contexto) {
            if (documento == null || documento.tipoDocumento() == null || documento.numeroDocumento() == null) {
                return true; // @NotNull / @NotBlank de cada campo se encargan
            }
            String numero = documento.numeroDocumento().trim();
            boolean valido = formatoValido(documento.tipoDocumento(), numero);
            if (!valido) {
                contexto.disableDefaultConstraintViolation();
                contexto.buildConstraintViolationWithTemplate(mensajePara(documento.tipoDocumento()))
                        .addPropertyNode("numeroDocumento")
                        .addConstraintViolation();
            }
            return valido;
        }

        static boolean formatoValido(TipoDocumento tipo, String numero) {
            return switch (tipo) {
                case DNI -> numero.matches("^\\d{8}$");
                case CE -> numero.matches("^\\d{9,12}$");
                case PASAPORTE -> numero.matches("^[A-Za-z0-9]{6,15}$");
            };
        }

        private static String mensajePara(TipoDocumento tipo) {
            return switch (tipo) {
                case DNI -> "el DNI debe tener exactamente 8 dígitos";
                case CE -> "el carné de extranjería debe tener entre 9 y 12 dígitos";
                case PASAPORTE -> "el pasaporte debe tener entre 6 y 15 letras o números";
            };
        }
    }
}
