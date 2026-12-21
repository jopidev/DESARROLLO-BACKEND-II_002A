package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.hateoas.server.core.Relation;

import java.math.BigDecimal;

/** Fila del reporte de productos mas demandados. */
@Relation(itemRelation = "producto", collectionRelation = "productos")
public record ProductoVendido(
        @Schema(example = "1") Long productoId,
        @Schema(example = "Alimento Premium Perro 15kg") String nombre,
        @Schema(example = "Alimentos") String categoria,
        @Schema(description = "Unidades vendidas", example = "3") long unidades,
        @Schema(description = "Ingresos generados", example = "119970") BigDecimal ingresos) {
}
