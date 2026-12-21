package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Resultado de la revision de stock critico. */
public record ResultadoRevisionStock(
        @Schema(description = "Pedidos automaticos generados en esta revision", example = "2") int pedidosGenerados) {
}
