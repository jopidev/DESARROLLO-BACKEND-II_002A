package com.petsalud.backendpetsalud.dto;

import com.petsalud.backendpetsalud.validation.SafeText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Campana masiva: promociones, campanas de adopcion o eventos especiales. */
public record CampanaRequest(
        @Schema(allowableValues = {"Promocion", "Adopcion", "Evento"}, example = "Promocion")
        @NotBlank @Pattern(regexp = "Promocion|Adopcion|Evento", message = "tipo debe ser Promocion, Adopcion o Evento")
        String tipo,
        @Schema(example = "20% de descuento en alimentos Royal Canin hasta el domingo")
        @NotBlank @SafeText @Size(max = 500)
        String mensaje) {
}
