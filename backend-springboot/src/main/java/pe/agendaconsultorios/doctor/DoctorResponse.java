package pe.agendaconsultorios.doctor;

public record DoctorResponse(
        Long id,
        String nombres,
        String apellidos,
        String nombreCompleto,
        String especialidad,
        String numeroColegiatura,
        Integer duracionCitaMin) {

    public static DoctorResponse de(Doctor doctor) {
        return new DoctorResponse(doctor.getId(), doctor.getNombres(), doctor.getApellidos(),
                doctor.getNombreCompleto(), doctor.getEspecialidad(), doctor.getNumeroColegiatura(),
                doctor.getDuracionCitaMin());
    }
}
