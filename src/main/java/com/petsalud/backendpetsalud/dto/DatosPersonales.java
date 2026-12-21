package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Copia de los datos personales del titular (derecho de acceso y portabilidad,
 * Ley 19.628 y Ley 21.719). No incluye la contrasena ni datos de otros usuarios.
 */
@Schema(description = "Datos personales del titular")
public record DatosPersonales(
        Long id, String email, String nombre, String apellido, String telefono, String direccion, String rol,
        Boolean consentimientoDatos, Boolean consentimientoMarketing, LocalDateTime fechaConsentimiento,
        List<MascotaDatos> mascotas, List<CompraDatos> compras, int puntosAcumulados, long notificaciones,
        LocalDateTime generado) {

    public record MascotaDatos(Long id, String nombre, String especie, String raza, LocalDate fechaNacimiento,
                               List<RegistroClinicoDatos> historial) {
    }

    public record RegistroClinicoDatos(LocalDateTime fecha, String tipo, String diagnostico, String tratamiento,
                                       LocalDate proximoControl) {
    }

    public record CompraDatos(Long id, LocalDateTime fecha, BigDecimal total, Integer puntos) {
    }
}
