package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.audit.EventoSeguridad;
import com.petsalud.backendpetsalud.audit.SecurityAuditService;
import com.petsalud.backendpetsalud.audit.TipoEventoSeguridad;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Monitoreo basico de actividades sospechosas (solo GERENTE). */
@RestController
@Tag(name = "Auditoria")
@RequestMapping("/api/auditoria")
@PreAuthorize("hasRole('GERENTE')")
public class AuditoriaController {

    private final SecurityAuditService auditoria;

    public AuditoriaController(SecurityAuditService auditoria) {
        this.auditoria = auditoria;
    }

    @GetMapping("/eventos")
    @Operation(summary = "Ultimos eventos de seguridad",
            description = "Logins fallidos, tokens invalidos, accesos denegados, entradas rechazadas y alertas por IP. Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Lista de eventos (mas reciente primero)"))
    public ResponseEntity<List<EventoSeguridad>> eventos(
            @Parameter(description = "Cantidad maxima de eventos (1-500)", example = "50") @RequestParam(defaultValue = "100") int limite) {
        return ResponseEntity.ok(auditoria.ultimosEventos(Math.max(1, Math.min(limite, 500))));
    }

    @GetMapping("/resumen")
    @Operation(summary = "Conteo de eventos por tipo", description = "Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Mapa tipo de evento -> cantidad"))
    public ResponseEntity<Map<TipoEventoSeguridad, Long>> resumen() {
        return ResponseEntity.ok(auditoria.resumen());
    }
}
