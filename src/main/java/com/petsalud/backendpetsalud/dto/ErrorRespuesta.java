package com.petsalud.backendpetsalud.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Contrato de las respuestas de error de la API (401, 403, 400, 404, 409, 429, 500).
 * Lo generan GlobalExceptionHandler, RestAuthenticationEntryPoint y RestAccessDeniedHandler.
 */
@Schema(name = "ErrorRespuesta", description = "Formato uniforme de error de la API PetSalud")
public record ErrorRespuesta(
        @Schema(description = "Fecha y hora UTC del error", example = "2026-12-14T23:10:05.123Z") String fecha,
        @Schema(description = "Codigo HTTP", example = "403") int status,
        @Schema(description = "Descripcion corta del estado", example = "Prohibido") String error,
        @Schema(description = "Mensaje para el cliente (sin detalles internos)", example = "No tiene permisos para este recurso") String mensaje,
        @Schema(description = "Ruta solicitada", example = "/api/ventas") String ruta,
        @Schema(description = "Errores de validacion por campo (solo en 400)", example = "{\"nombre\": \"no debe estar vacio\"}") Map<String, String> errores) {
}
