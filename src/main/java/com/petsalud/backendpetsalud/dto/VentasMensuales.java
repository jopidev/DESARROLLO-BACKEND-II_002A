package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.hateoas.server.core.Relation;

import java.math.BigDecimal;

/** Fila del reporte de tendencias de compra por mes. */
@Relation(itemRelation = "mes", collectionRelation = "meses")
public record VentasMensuales(
        @Schema(example = "2026-12") String mes,
        @Schema(example = "4") long cantidadVentas,
        @Schema(example = "175940") BigDecimal total,
        @Schema(description = "Ticket promedio", example = "43985") BigDecimal ticketPromedio) {
}
