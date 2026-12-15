package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.hateoas.ExpedienteModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.ExpedienteMedicoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/expedientes")
@Tag(name = "Expedientes medicos")
public class ExpedienteMedicoController {

    private final ExpedienteMedicoService expedienteMedicoService;
    private final ExpedienteModelAssembler assembler;

    public ExpedienteMedicoController(ExpedienteMedicoService expedienteMedicoService, ExpedienteModelAssembler assembler) {
        this.expedienteMedicoService = expedienteMedicoService;
        this.assembler = assembler;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Listar todos los expedientes medicos",
            description = "Registros clinicos de todas las mascotas. Solo EMPLEADO y GERENTE (datos sensibles).")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de expedientes",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON,
                    examples = @ExampleObject(name = "expedientes", value = EjemplosOpenApi.EXPEDIENTES))))
    public ResponseEntity<CollectionModel<EntityModel<ExpedienteMedico>>> listarTodosLosRegistros() {
        return ResponseEntity.ok(coleccion(expedienteMedicoService.listarTodosLosRegistros(),
                linkTo(methodOn(ExpedienteMedicoController.class).listarTodosLosRegistros()).withSelfRel()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Agregar un registro al expediente medico",
            description = "Registra diagnostico, tratamiento y observaciones de una atencion. La fecha la asigna el servidor.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos clinicos del registro", required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ExpedienteMedico.class),
                    examples = @ExampleObject(value = """
                            { "descripcion": "Control post operatorio", "diagnostico": "Evolucion favorable",
                              "tratamiento": "Curaciones cada 48 horas" }""")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Registro creado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = ExpedienteMedico.class),
                            examples = @ExampleObject(name = "expediente", value = EjemplosOpenApi.EXPEDIENTE))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos o mascota/veterinario inexistente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<ExpedienteMedico>> agregarRegistro(
            @Parameter(description = "ID de la mascota", example = "1") @RequestParam Long mascotaId,
            @Parameter(description = "ID del veterinario", example = "2") @RequestParam Long veterinarioId,
            @Valid @RequestBody ExpedienteMedico registro) {
        EntityModel<ExpedienteMedico> modelo = assembler.toModel(
                expedienteMedicoService.agregarRegistro(mascotaId, veterinarioId, registro));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoExpediente(#id)")
    @Operation(summary = "Obtener un registro del expediente",
            description = "Incluye enlaces a la mascota, su historial completo, sus citas y el veterinario tratante.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Registro encontrado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = ExpedienteMedico.class),
                            examples = @ExampleObject(name = "expediente", value = EjemplosOpenApi.EXPEDIENTE))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<ExpedienteMedico>> obtenerRegistroPorId(
            @Parameter(description = "ID del registro", example = "1") @PathVariable Long id) {
        return expedienteMedicoService.obtenerRegistroPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/mascota/{mascotaId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoMascota(#mascotaId)")
    @Operation(summary = "Historial clinico de una mascota", description = "El CLIENTE solo puede ver el historial de sus mascotas.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de registros",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<ExpedienteMedico>>> listarRegistrosPorMascota(
            @Parameter(description = "ID de la mascota", example = "1") @PathVariable Long mascotaId) {
        return ResponseEntity.ok(coleccion(expedienteMedicoService.listarRegistrosPorMascota(mascotaId),
                linkTo(methodOn(ExpedienteMedicoController.class).listarRegistrosPorMascota(mascotaId)).withSelfRel(),
                linkTo(methodOn(MascotaController.class).obtenerMascotaPorId(mascotaId)).withRel("mascota"),
                linkTo(methodOn(CitaController.class).listarCitasPorMascota(mascotaId)).withRel("citas")));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Eliminar un registro clinico", description = "Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Eliminado", content = @Content))
    public ResponseEntity<Void> eliminarRegistro(@Parameter(description = "ID del registro", example = "1") @PathVariable Long id) {
        expedienteMedicoService.eliminarRegistro(id);
        return ResponseEntity.noContent().build();
    }

    private CollectionModel<EntityModel<ExpedienteMedico>> coleccion(List<ExpedienteMedico> registros, Link... enlaces) {
        return CollectionModel.of(registros.stream().map(assembler::toModel).toList(), enlaces);
    }
}
