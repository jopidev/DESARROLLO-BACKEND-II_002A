package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.audit.SecurityAuditService;
import com.petsalud.backendpetsalud.audit.TipoEventoSeguridad;
import com.petsalud.backendpetsalud.dto.DatosPersonales;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.hateoas.UsuarioModelAssembler;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.DatosPersonalesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Derechos del titular de datos personales (Ley 19.628 y Ley 21.719): acceso/portabilidad,
 * gestion del consentimiento y supresion. Cada operacion queda registrada en la auditoria.
 */
@RestController
@RequestMapping("/api/privacidad")
@Tag(name = "Privacidad")
public class PrivacidadController {

    private final DatosPersonalesService datosService;
    private final UsuarioModelAssembler usuarioAssembler;
    private final SecurityAuditService auditoria;

    public PrivacidadController(DatosPersonalesService datosService, UsuarioModelAssembler usuarioAssembler,
                                SecurityAuditService auditoria) {
        this.datosService = datosService;
        this.usuarioAssembler = usuarioAssembler;
        this.auditoria = auditoria;
    }

    @GetMapping("/mis-datos")
    @Operation(summary = "Exportar mis datos personales",
            description = "Derecho de acceso y portabilidad: perfil, consentimientos, mascotas con su historial clinico, "
                    + "compras y puntos del usuario autenticado. Nunca incluye la contrasena.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Datos personales del titular",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = DatosPersonales.class))))
    public ResponseEntity<EntityModel<DatosPersonales>> misDatos(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actual, HttpServletRequest http) {
        DatosPersonales datos = datosService.exportar(actual.getId());
        auditoria.registrar(TipoEventoSeguridad.DATOS_EXPORTADOS, actual.getUsername(), http.getRemoteAddr(),
                http.getRequestURI(), "exportacion de datos personales");
        EntityModel<DatosPersonales> modelo = EntityModel.of(datos,
                linkTo(methodOn(PrivacidadController.class).misDatos(null, null)).withSelfRel(),
                linkTo(methodOn(UsuarioController.class).miPerfil(null)).withRel("perfil"),
                linkTo(methodOn(PrivacidadController.class).actualizarConsentimiento(null, null, null))
                        .withRel("consentimiento").withTitle("PUT - aceptar o revocar comunicaciones comerciales"));
        if (actual.getRol() == Rol.CLIENTE) {
            modelo.add(linkTo(methodOn(PrivacidadController.class).suprimirCuenta(null, null))
                    .withRel("suprimir-cuenta").withTitle("DELETE - derecho de supresion (irreversible)"));
        }
        return ResponseEntity.ok(modelo);
    }

    @PutMapping("/consentimiento")
    @Operation(summary = "Aceptar o revocar comunicaciones comerciales",
            description = "Las campanas (promociones, adopcion, eventos) solo se envian a clientes con este consentimiento.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Consentimiento actualizado",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Usuario.class))))
    public ResponseEntity<EntityModel<Usuario>> actualizarConsentimiento(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actual,
            @Parameter(description = "true para aceptar, false para revocar", example = "false") @RequestParam Boolean marketing,
            HttpServletRequest http) {
        Usuario usuario = datosService.actualizarConsentimientoMarketing(actual.getId(), Boolean.TRUE.equals(marketing));
        auditoria.registrar(TipoEventoSeguridad.CONSENTIMIENTO_ACTUALIZADO, actual.getUsername(), http.getRemoteAddr(),
                http.getRequestURI(), "marketing=" + Boolean.TRUE.equals(marketing));
        return ResponseEntity.ok(usuarioAssembler.toModel(usuario));
    }

    @DeleteMapping("/mi-cuenta")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Suprimir mi cuenta (derecho de supresion)",
            description = "Anonimiza los datos de contacto, desactiva la cuenta e invalida los tokens emitidos. "
                    + "El historial clinico de la mascota se conserva sin datos que identifiquen al titular. Solo CLIENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Cuenta suprimida", content = @Content))
    public ResponseEntity<Void> suprimirCuenta(
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioDetails actual, HttpServletRequest http) {
        datosService.suprimirCuenta(actual.getId());
        auditoria.registrar(TipoEventoSeguridad.CUENTA_SUPRIMIDA, "usuario#" + actual.getId(), http.getRemoteAddr(),
                http.getRequestURI(), "derecho de supresion ejercido");
        return ResponseEntity.noContent().build();
    }
}
