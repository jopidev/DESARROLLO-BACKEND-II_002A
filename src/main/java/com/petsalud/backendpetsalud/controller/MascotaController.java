package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.hateoas.MascotaModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.MascotaService;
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
@RequestMapping("/api/mascotas")
@Tag(name = "Mascotas")
public class MascotaController {

    private static final String EJEMPLO_ENTRADA = """
            { "nombre": "Firulais", "especie": "Perro", "raza": "Mestizo", "fechaNacimiento": "2020-05-10", "sexo": "M" }""";

    private final MascotaService mascotaService;
    private final MascotaModelAssembler assembler;

    public MascotaController(MascotaService mascotaService, MascotaModelAssembler assembler) {
        this.mascotaService = mascotaService;
        this.assembler = assembler;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Listar todas las mascotas", description = "Solo EMPLEADO y GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de mascotas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Mascota>>> listarTodasLasMascotas() {
        return ResponseEntity.ok(coleccion(mascotaService.listarTodasLasMascotas(),
                linkTo(methodOn(MascotaController.class).listarTodasLasMascotas()).withSelfRel()));
    }

    @PostMapping("/propietario/{propietarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#propietarioId)")
    @Operation(summary = "Registrar una mascota", description = "El CLIENTE solo puede registrar mascotas a su nombre.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Mascota.class),
                    examples = @ExampleObject(value = EJEMPLO_ENTRADA)))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Mascota registrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Mascota.class),
                            examples = @ExampleObject(name = "mascota", value = EjemplosOpenApi.MASCOTA))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos o propietario inexistente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Mascota>> registrarMascota(
            @Parameter(description = "ID del propietario", example = "3") @PathVariable Long propietarioId,
            @Valid @RequestBody Mascota mascota) {
        EntityModel<Mascota> modelo = assembler.toModel(mascotaService.registrarMascota(mascota, propietarioId));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoMascota(#id)")
    @Operation(summary = "Obtener una mascota",
            description = "Incluye enlaces al propietario, citas, historial clinico y a la accion de agendar una cita.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Mascota encontrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Mascota.class),
                            examples = @ExampleObject(name = "mascota", value = EjemplosOpenApi.MASCOTA))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Mascota>> obtenerMascotaPorId(
            @Parameter(description = "ID de la mascota", example = "1") @PathVariable Long id) {
        return mascotaService.obtenerMascotaPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoMascota(#id)")
    @Operation(summary = "Actualizar una mascota")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Mascota.class),
                    examples = @ExampleObject(value = EJEMPLO_ENTRADA)))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Mascota actualizada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Mascota.class))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Mascota>> actualizarMascota(
            @Parameter(description = "ID de la mascota", example = "1") @PathVariable Long id,
            @Valid @RequestBody Mascota mascota) {
        return ResponseEntity.ok(assembler.toModel(mascotaService.actualizarMascota(id, mascota)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Eliminar una mascota", description = "Solo EMPLEADO y GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Eliminada", content = @Content))
    public ResponseEntity<Void> eliminarMascota(@Parameter(description = "ID de la mascota", example = "1") @PathVariable Long id) {
        mascotaService.eliminarMascota(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/propietario/{propietarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#propietarioId)")
    @Operation(summary = "Listar mascotas de un propietario")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de mascotas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Mascota>>> listarMascotasPorPropietario(
            @Parameter(description = "ID del propietario", example = "3") @PathVariable Long propietarioId) {
        return ResponseEntity.ok(coleccion(mascotaService.listarMascotasPorPropietario(propietarioId),
                linkTo(methodOn(MascotaController.class).listarMascotasPorPropietario(propietarioId)).withSelfRel(),
                linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(propietarioId)).withRel("propietario"),
                linkTo(methodOn(MascotaController.class).registrarMascota(propietarioId, null))
                        .withRel("registrar").withTitle("POST - registrar una nueva mascota")));
    }

    private CollectionModel<EntityModel<Mascota>> coleccion(List<Mascota> mascotas, Link... enlaces) {
        return CollectionModel.of(mascotas.stream().map(assembler::toModel).toList(), enlaces);
    }
}
