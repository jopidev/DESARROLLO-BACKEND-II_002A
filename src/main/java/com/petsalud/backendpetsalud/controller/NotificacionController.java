package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.CampanaRequest;
import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.dto.ResultadoCampana;
import com.petsalud.backendpetsalud.dto.ResumenRecordatorios;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.hateoas.NotificacionModelAssembler;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.NotificacionService;
import com.petsalud.backendpetsalud.service.RecordatorioService;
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
import org.springframework.http.HttpStatus;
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
    private final RecordatorioService recordatorioService;

    public NotificacionController(NotificacionService notificacionService, NotificacionModelAssembler assembler,
                                  RecordatorioService recordatorioService) {
        this.notificacionService = notificacionService;
        this.assembler = assembler;
        this.recordatorioService = recordatorioService;
    }

    @PostMapping("/campanas")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Enviar una campana masiva",
            description = "Promociones, campanas de adopcion o eventos especiales. Solo llega a clientes activos que "
                    + "aceptaron comunicaciones comerciales (consentimiento, Ley de Proteccion de Datos). Solo GERENTE.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CampanaRequest.class),
                    examples = @ExampleObject(value = "{ \"tipo\": \"Adopcion\", \"mensaje\": \"Jornada de adopcion este sabado en sucursal Providencia\" }")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Campana enviada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = ResultadoCampana.class))),
            @ApiResponse(responseCode = "400", description = "Tipo no permitido o mensaje con HTML",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<ResultadoCampana>> enviarCampana(@Valid @RequestBody CampanaRequest campana) {
        int destinatarios = notificacionService.enviarCampana(campana.tipo(), campana.mensaje());
        return ResponseEntity.status(HttpStatus.CREATED).body(EntityModel.of(
                new ResultadoCampana(campana.tipo(), destinatarios),
                linkTo(methodOn(NotificacionController.class).enviarCampana(null)).withSelfRel()));
    }

    @PostMapping("/recordatorios")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Ejecutar los recordatorios automaticos",
            description = "El proceso corre todos los dias a las 08:00; este endpoint lo ejecuta en el momento. "
                    + "Notifica citas de las proximas 48 h y vacunas/controles de los proximos 7 dias (una sola vez). Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Resumen de recordatorios enviados",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = ResumenRecordatorios.class))))
    public ResponseEntity<EntityModel<ResumenRecordatorios>> ejecutarRecordatorios() {
        return ResponseEntity.ok(EntityModel.of(recordatorioService.generarRecordatorios(),
                linkTo(methodOn(NotificacionController.class).ejecutarRecordatorios()).withSelfRel()));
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
