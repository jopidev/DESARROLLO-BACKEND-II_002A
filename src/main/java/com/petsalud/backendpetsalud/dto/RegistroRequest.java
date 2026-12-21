package com.petsalud.backendpetsalud.dto;

import com.petsalud.backendpetsalud.validation.SafeText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Registro publico: siempre crea un usuario con rol CLIENTE (el rol no es parte del contrato).
 */
public record RegistroRequest(
        @NotBlank @Email @Size(max = 120) String email,
        @NotBlank
        @Pattern(regexp = PoliticaPassword.REGEX, message = PoliticaPassword.MENSAJE)
        String password,
        @NotBlank @SafeText @Size(max = 60) String nombre,
        @SafeText @Size(max = 60) String apellido,
        @Size(max = 20) @Pattern(regexp = "^[+0-9 ]*$", message = "solo digitos, espacios y '+'") String telefono,
        @SafeText @Size(max = 150) String direccion,
        @Schema(description = "Consentimiento obligatorio para el tratamiento de datos personales y medicos de la mascota",
                example = "true")
        @NotNull(message = "debe aceptar la politica de privacidad")
        @AssertTrue(message = "debe aceptar la politica de privacidad") Boolean aceptaPoliticaPrivacidad,
        @Schema(description = "Consentimiento opcional para recibir promociones y campanas", example = "true")
        Boolean aceptaMarketing) {
}
