package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Resultado del envio de una campana. */
public record ResultadoCampana(
        @Schema(example = "Promocion") String tipo,
        @Schema(description = "Clientes con consentimiento comercial notificados", example = "1") int destinatarios) {
}
