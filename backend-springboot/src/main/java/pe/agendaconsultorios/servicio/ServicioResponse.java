package pe.agendaconsultorios.servicio;

import java.math.BigDecimal;

public record ServicioResponse(
        Long id,
        String nombre,
        String descripcion,
        Integer duracionMin,
        BigDecimal precio,
        String color,
        String instruccionesPaciente) {

    public static ServicioResponse de(Servicio servicio) {
        return new ServicioResponse(servicio.getId(), servicio.getNombre(), servicio.getDescripcion(),
                servicio.getDuracionMin(), servicio.getPrecio(), servicio.getColor(),
                servicio.getInstruccionesPaciente());
    }
}
