package pe.agendaconsultorios.comun.validacion;

import pe.agendaconsultorios.paciente.TipoDocumento;

/**
 * Objeto que tiene un documento de identidad, para validarlo con {@link DocumentoValido}.
 */
public interface DocumentoIdentidad {

    TipoDocumento tipoDocumento();

    String numeroDocumento();
}
