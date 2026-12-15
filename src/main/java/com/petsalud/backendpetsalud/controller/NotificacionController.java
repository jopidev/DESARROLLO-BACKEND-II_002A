package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.hateoas.NotificacionModelAssembler;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.NotificacionService;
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
@RequestMapping("/api/notificaciones")
@Tag(name = "Notificaciones")
public class NotificacionController {

    private final NotificacionService notificacionService;
    private final NotificacionModelAssembler assembler;

    public NotificacionController(NotificacionService notificacionService, NotificacionModelAssembler assembler) {
        this.notificacionService = notificacionService;
        this.assembler = assembler;
    }

    @PostMapping("/usuario/{usuarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Enviar una notificacion a un usuario", description = "Solo EMPLEADO y GERENTE.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Notificacion.class),
                    examples = @ExampleObject(value = "{ \"mensaje\": \"Su mascota tiene vacuna pendiente\", \"tipo\": \"Recordatorio\" }")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Notificacion enviada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Notificacion.class))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Notificacion>> enviarNotificacion(
            @Parameter(description = "ID del destinatario", example = "3") @PathVariable Long usuarioId,
            @Valid @RequestBody Notificacion notificacion) {
        EntityModel<Notificacion> modelo = assembler.toModel(notificacionService.enviarNotificacion(usuarioId, notificacion));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoNotificacion(#id)")
    @Operation(summary = "Obtener una notificacion",
            description = "El enlace 'marcar-leida' aparece solo si la notificacion aun no fue leida.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notificacion encontrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Notificacion.class))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Notificacion>> obtenerNotificacionPorId(
            @Parameter(description = "ID de la notificacion", example = "1") @PathVariable Long id) {
        return notificacionService.obtenerNotificacionPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/usuario/{usuarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#usuarioId)")
    @Operation(summary = "Listar notificaciones de un usuario")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de notificaciones",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Notificacion>>> listarNotificacionesPorUsuario(
            @Parameter(description = "ID del usuario", example = "3") @PathVariable Long usuarioId) {
        return ResponseEntity.ok(coleccion(notificacionService.listarNotificacionesPorUsuario(usuarioId),
                linkTo(methodOn(NotificacionController.class).listarNotificacionesPorUsuario(usuarioId)).withSelfRel(),
                linkTo(methodOn(NotificacionController.class).listarNotificacionesNoLeidas(usuarioId)).withRel("no-leidas")));
    }

    @GetMapping("/usuario/{usuarioId}/no-leidas")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#usuarioId)")
    @Operation(summary = "Listar notificaciones no leidas")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de notificaciones",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Notificacion>>> listarNotificacionesNoLeidas(
            @Parameter(description = "ID del usuario", example = "3") @PathVariable Long usuarioId) {
        return ResponseEntity.ok(coleccion(notificacionService.listarNotificacionesNoLeidas(usuarioId),
                linkTo(methodOn(NotificacionController.class).listarNotificacionesNoLeidas(usuarioId)).withSelfRel(),
                linkTo(methodOn(NotificacionController.class).listarNotificacionesPorUsuario(usuarioId)).withRel("todas")));
    }

    @PutMapping("/{id}/leida")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoNotificacion(#id)")
    @Operation(summary = "Marcar una notificacion como leida")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Marcada como leida", content = @Content))
    public ResponseEntity<Void> marcarComoLeida(@Parameter(description = "ID de la notificacion", example = "1") @PathVariable Long id) {
        notificacionService.marcarComoLeida(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Eliminar una notificacion", description = "Solo EMPLEADO y GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Eliminada", content = @Content))
    public ResponseEntity<Void> eliminarNotificacion(@Parameter(description = "ID de la notificacion", example = "1") @PathVariable Long id) {
        notificacionService.eliminarNotificacion(id);
        return ResponseEntity.noContent().build();
    }

    private CollectionModel<EntityModel<Notificacion>> coleccion(List<Notificacion> notificaciones, Link... enlaces) {
        return CollectionModel.of(notificaciones.stream().map(assembler::toModel).toList(), enlaces);
    }
}
