package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.hateoas.CitaModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.CitaService;
import com.petsalud.backendpetsalud.validation.SafeText;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/citas")
@Tag(name = "Citas")
public class CitaController {

    private final CitaService citaService;
    private final CitaModelAssembler assembler;

    public CitaController(CitaService citaService, CitaModelAssembler assembler) {
        this.citaService = citaService;
        this.assembler = assembler;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Listar todas las citas",
            description = "Agenda completa de la clinica. Cada cita incluye enlaces a su mascota, expedientes y veterinario. Solo EMPLEADO y GERENTE.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Coleccion HAL de citas",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON,
                            examples = @ExampleObject(name = "citas", value = EjemplosOpenApi.CITAS)))
    })
    public ResponseEntity<CollectionModel<EntityModel<Cita>>> listarTodasLasCitas() {
        return ResponseEntity.ok(coleccion(citaService.listarTodasLasCitas(),
                linkTo(methodOn(CitaController.class).listarTodasLasCitas()).withSelfRel(),
                linkTo(methodOn(CitaController.class).agendarCita(null, null, null, null))
                        .withRel("agendar").withTitle("POST - agendar una cita")));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoMascota(#mascotaId)")
    @Operation(summary = "Agendar una cita",
            description = "Crea una cita en estado 'Agendada'. El CLIENTE solo puede agendar para sus propias mascotas. "
                    + "La fecha debe ser futura y el veterinario debe tener rol EMPLEADO.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cita creada; cabecera Location con la URL del recurso",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Cita.class),
                            examples = @ExampleObject(name = "cita", value = EjemplosOpenApi.CITA))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos (fecha pasada, mascota o veterinario inexistente, texto con HTML)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Cita>> agendarCita(
            @Parameter(description = "ID de la mascota", example = "1", required = true) @RequestParam Long mascotaId,
            @Parameter(description = "ID del veterinario (usuario EMPLEADO)", example = "2", required = true) @RequestParam Long veterinarioId,
            @Parameter(description = "Fecha y hora ISO-8601", example = "2026-12-28T10:30:00", required = true) @RequestParam String fechaHora,
            @Parameter(description = "Motivo de la consulta (max. 255, sin HTML)", example = "Control anual", required = true)
            @RequestParam @NotBlank @Size(max = 255) @SafeText String motivo) {
        Cita nuevaCita = citaService.agendarCita(mascotaId, veterinarioId, LocalDateTime.parse(fechaHora), motivo);
        EntityModel<Cita> modelo = assembler.toModel(nuevaCita);
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoCita(#id)")
    @Operation(summary = "Obtener una cita",
            description = "Devuelve la cita con enlaces HATEOAS: mascota, expedientes de la mascota, veterinario y acciones "
                    + "disponibles (cancelar si esta vigente; actualizar-estado solo para personal).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cita encontrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Cita.class),
                            examples = @ExampleObject(name = "cita", value = EjemplosOpenApi.CITA))),
            @ApiResponse(responseCode = "404", description = "La cita no existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Cita>> obtenerCitaPorId(
            @Parameter(description = "ID de la cita", example = "1") @PathVariable Long id) {
        return citaService.obtenerCitaPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/estado")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Actualizar el estado de una cita", description = "Solo EMPLEADO y GERENTE.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cita actualizada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Cita.class))),
            @ApiResponse(responseCode = "400", description = "Estado no permitido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Cita>> actualizarEstadoCita(
            @Parameter(description = "ID de la cita", example = "1") @PathVariable Long id,
            @Parameter(description = "Nuevo estado", example = "Confirmada",
                    schema = @Schema(allowableValues = {"Agendada", "Confirmada", "Cancelada", "Completada"}))
            @RequestParam @Pattern(regexp = "Agendada|Confirmada|Cancelada|Completada") String estado) {
        return ResponseEntity.ok(assembler.toModel(citaService.actualizarEstadoCita(id, estado)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoCita(#id)")
    @Operation(summary = "Cancelar (eliminar) una cita", description = "El CLIENTE solo puede cancelar citas de sus mascotas.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Cita cancelada", content = @Content))
    public ResponseEntity<Void> cancelarCita(@Parameter(description = "ID de la cita", example = "1") @PathVariable Long id) {
        citaService.cancelarCita(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mascota/{mascotaId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoMascota(#mascotaId)")
    @Operation(summary = "Listar citas de una mascota")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de citas de la mascota",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Cita>>> listarCitasPorMascota(
            @Parameter(description = "ID de la mascota", example = "1") @PathVariable Long mascotaId) {
        return ResponseEntity.ok(coleccion(citaService.listarCitasPorMascota(mascotaId),
                linkTo(methodOn(CitaController.class).listarCitasPorMascota(mascotaId)).withSelfRel(),
                linkTo(methodOn(MascotaController.class).obtenerMascotaPorId(mascotaId)).withRel("mascota")));
    }

    @GetMapping("/veterinario/{veterinarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Listar citas de un veterinario", description = "Agenda de un veterinario. Solo personal.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de citas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Cita>>> listarCitasPorVeterinario(
            @Parameter(description = "ID del veterinario", example = "2") @PathVariable Long veterinarioId) {
        return ResponseEntity.ok(coleccion(citaService.listarCitasPorVeterinario(veterinarioId),
                linkTo(methodOn(CitaController.class).listarCitasPorVeterinario(veterinarioId)).withSelfRel(),
                linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(veterinarioId)).withRel("veterinario")));
    }

    @GetMapping("/entre-fechas")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Listar citas entre dos fechas", description = "Fechas en formato ISO-8601. Solo personal.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Coleccion HAL de citas", content = @Content(mediaType = OpenApiConfig.HAL_JSON)),
            @ApiResponse(responseCode = "400", description = "Formato de fecha invalido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<CollectionModel<EntityModel<Cita>>> listarCitasEntreFechas(
            @Parameter(description = "Inicio", example = "2026-12-01T00:00:00") @RequestParam String inicio,
            @Parameter(description = "Fin", example = "2026-12-31T23:59:59") @RequestParam String fin) {
        List<Cita> citas = citaService.listarCitasEntreFechas(LocalDateTime.parse(inicio), LocalDateTime.parse(fin));
        return ResponseEntity.ok(coleccion(citas,
                linkTo(methodOn(CitaController.class).listarCitasEntreFechas(inicio, fin)).withSelfRel()));
    }

    private CollectionModel<EntityModel<Cita>> coleccion(List<Cita> citas, Link... enlaces) {
        return CollectionModel.of(citas.stream().map(assembler::toModel).toList(), enlaces);
    }
}
