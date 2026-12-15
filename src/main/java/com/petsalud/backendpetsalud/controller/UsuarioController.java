package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ActualizarUsuarioRequest;
import com.petsalud.backendpetsalud.dto.CrearUsuarioRequest;
import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.hateoas.UsuarioModelAssembler;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final UsuarioModelAssembler assembler;

    public UsuarioController(UsuarioService usuarioService, UsuarioModelAssembler assembler) {
        this.usuarioService = usuarioService;
        this.assembler = assembler;
    }

    @GetMapping("/me")
    @Operation(summary = "Perfil del usuario autenticado",
            description = "Punto de entrada recomendado despues del login: los enlaces llevan a las mascotas, compras, puntos y notificaciones del usuario.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Perfil (sin password)",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Usuario.class))))
    public ResponseEntity<EntityModel<Usuario>> miPerfil(@Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actual) {
        return usuarioService.obtenerUsuarioPorId(actual.getId())
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Crear usuario con rol", description = "Alta de empleados, gerentes o clientes. Solo GERENTE.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuario creado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Usuario.class))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos, password debil o email duplicado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Usuario>> crearUsuario(@Valid @RequestBody CrearUsuarioRequest request) {
        Usuario usuario = Usuario.builder()
                .email(request.email())
                .password(request.password())
                .nombre(request.nombre())
                .apellido(request.apellido())
                .telefono(request.telefono())
                .direccion(request.direccion())
                .rol(request.rol())
                .build();
        EntityModel<Usuario> modelo = assembler.toModel(usuarioService.registrarUsuario(usuario));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#id)")
    @Operation(summary = "Obtener un usuario", description = "El CLIENTE solo puede ver su propio perfil.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuario encontrado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Usuario.class))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Usuario>> obtenerUsuarioPorId(
            @Parameter(description = "ID del usuario", example = "3") @PathVariable Long id) {
        return usuarioService.obtenerUsuarioPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE') or @authz.esUsuario(#id)")
    @Operation(summary = "Actualizar perfil", description = "Solo nombre, apellido, telefono y direccion (email, password y rol no se modifican aqui).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil actualizado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Usuario.class))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Usuario>> actualizarUsuario(
            @Parameter(description = "ID del usuario", example = "3") @PathVariable Long id,
            @Valid @RequestBody ActualizarUsuarioRequest request) {
        Usuario cambios = Usuario.builder()
                .nombre(request.nombre())
                .apellido(request.apellido())
                .telefono(request.telefono())
                .direccion(request.direccion())
                .build();
        return ResponseEntity.ok(assembler.toModel(usuarioService.actualizarUsuario(id, cambios)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Eliminar un usuario", description = "Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Eliminado", content = @Content))
    public ResponseEntity<Void> eliminarUsuario(@Parameter(description = "ID del usuario", example = "3") @PathVariable Long id) {
        usuarioService.eliminarUsuario(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Listar usuarios", description = "Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de usuarios",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Usuario>>> listarUsuarios() {
        return ResponseEntity.ok(CollectionModel.of(
                usuarioService.listarUsuarios().stream().map(assembler::toModel).toList(),
                linkTo(methodOn(UsuarioController.class).listarUsuarios()).withSelfRel(),
                linkTo(methodOn(UsuarioController.class).crearUsuario(null))
                        .withRel("crear").withTitle("POST - crear usuario con rol")));
    }
}
