package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.hateoas.server.core.Relation;

/** Fila del reporte de servicios veterinarios mas demandados. */
@Relation(itemRelation = "servicio", collectionRelation = "servicios")
public record ServicioDemandado(
        @Schema(example = "VACUNA") String servicio,
        @Schema(example = "5") long atenciones) {
}
