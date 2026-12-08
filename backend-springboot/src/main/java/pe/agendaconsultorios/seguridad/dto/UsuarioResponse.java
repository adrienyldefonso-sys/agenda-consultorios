package pe.agendaconsultorios.seguridad.dto;

import pe.agendaconsultorios.seguridad.Rol;

public record UsuarioResponse(
        Long id,
        String nombreCompleto,
        String email,
        Rol rol,
        Long consultorioId,
        Long doctorId) {
}
