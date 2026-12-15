package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.hateoas.RecompensaModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.RecompensaService;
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
@RequestMapping("/api/recompensas")
@Tag(name = "Recompensas")
public class RecompensaController {

    private final RecompensaService recompensaService;
    private final RecompensaModelAssembler assembler;

    public RecompensaController(RecompensaService recompensaService, RecompensaModelAssembler assembler) {
        this.recompensaService = recompensaService;
        this.assembler = assembler;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Listar todas las recompensas", description = "Solo EMPLEADO y GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de recompensas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Recompensa>>> listarTodasLasRecompensas() {
        return ResponseEntity.ok(coleccion(recompensaService.listarTodasLasRecompensas(),
                linkTo(methodOn(RecompensaController.class).listarTodasLasRecompensas()).withSelfRel()));
    }

    @PostMapping("/usuario/{usuarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Otorgar puntos a un cliente", description = "Solo EMPLEADO y GERENTE. La fecha la asigna el servidor.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Recompensa.class),
                    examples = @ExampleObject(value = "{ \"puntos\": 120, \"descripcion\": \"Puntos por compra\" }")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Recompensa registrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Recompensa.class),
                            examples = @ExampleObject(name = "recompensa", value = EjemplosOpenApi.RECOMPENSA))),
            @ApiResponse(responseCode = "400", description = "Puntos invalidos o usuario inexistente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Recompensa>> agregarRecompensa(
            @Parameter(description = "ID del cliente", example = "3") @PathVariable Long usuarioId,
            @Valid @RequestBody Recompensa recompensa) {
        EntityModel<Recompensa> modelo = assembler.toModel(recompensaService.agregarRecompensa(usuarioId, recompensa));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoRecompensa(#id)")
    @Operation(summary = "Obtener una recompensa")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recompensa encontrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Recompensa.class),
                            examples = @ExampleObject(name = "recompensa", value = EjemplosOpenApi.RECOMPENSA))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Recompensa>> obtenerRecompensaPorId(
            @Parameter(description = "ID de la recompensa", example = "1") @PathVariable Long id) {
        return recompensaService.obtenerRecompensaPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/usuario/{usuarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#usuarioId)")
    @Operation(summary = "Listar puntos de un cliente")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de recompensas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Recompensa>>> listarRecompensasPorUsuario(
            @Parameter(description = "ID del cliente", example = "3") @PathVariable Long usuarioId) {
        return ResponseEntity.ok(coleccion(recompensaService.listarRecompensasPorUsuario(usuarioId),
                linkTo(methodOn(RecompensaController.class).listarRecompensasPorUsuario(usuarioId)).withSelfRel(),
                linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(usuarioId)).withRel("cliente"),
                linkTo(methodOn(VentaController.class).listarVentasPorUsuario(usuarioId)).withRel("ventas-cliente")));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Eliminar una recompensa", description = "Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Eliminada", content = @Content))
    public ResponseEntity<Void> eliminarRecompensa(@Parameter(description = "ID de la recompensa", example = "1") @PathVariable Long id) {
        recompensaService.eliminarRecompensa(id);
        return ResponseEntity.noContent().build();
    }

    private CollectionModel<EntityModel<Recompensa>> coleccion(List<Recompensa> recompensas, Link... enlaces) {
        return CollectionModel.of(recompensas.stream().map(assembler::toModel).toList(), enlaces);
    }
}
