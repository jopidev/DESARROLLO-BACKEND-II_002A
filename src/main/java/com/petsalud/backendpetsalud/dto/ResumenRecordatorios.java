package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** Resultado de una ejecucion del proceso de recordatorios automaticos. */
@Schema(description = "Resumen de recordatorios enviados")
public record ResumenRecordatorios(
        @Schema(example = "2026-12-20T08:00:00") LocalDateTime ejecutado,
        @Schema(description = "Recordatorios de citas proximas (48 h)", example = "1") int citas,
        @Schema(description = "Recordatorios de vacunas/controles (7 dias)", example = "1") int controles) {

    public int total() {
        return citas + controles;
    }
}
