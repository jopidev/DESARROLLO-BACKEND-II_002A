package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.audit.SecurityAuditService;
import com.petsalud.backendpetsalud.audit.TipoEventoSeguridad;
import com.petsalud.backendpetsalud.dto.AuthResponse;
import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.hateoas.UsuarioModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.hateoas.EntityModel;
import com.petsalud.backendpetsalud.dto.LoginRequest;
import com.petsalud.backendpetsalud.dto.RegistroRequest;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.security.JwtUtil;
import com.petsalud.backendpetsalud.security.LoginAttemptService;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticacion")
@SecurityRequirements // endpoints publicos: no requieren token
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final UsuarioService usuarioService;
    private final LoginAttemptService loginAttemptService;
    private final SecurityAuditService auditoria;
    private final UsuarioModelAssembler usuarioAssembler;

    public AuthController(AuthenticationManager authenticationManager, JwtUtil jwtUtil, UsuarioService usuarioService,
                          LoginAttemptService loginAttemptService, SecurityAuditService auditoria,
                          UsuarioModelAssembler usuarioAssembler) {
        this.usuarioAssembler = usuarioAssembler;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.usuarioService = usuarioService;
        this.loginAttemptService = loginAttemptService;
        this.auditoria = auditoria;
    }

    /** Autentica con email/password y entrega un JWT de corta duracion. */
    @PostMapping("/login")
    @Operation(summary = "Iniciar sesion y obtener un JWT",
            description = "Devuelve un token Bearer valido por 15 minutos y enlaces HATEOAS de entrada a la API "
                    + "(perfil, productos y, para clientes, sus mascotas y compras). Tras 5 intentos fallidos la cuenta se bloquea 15 minutos.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginRequest.class),
                    examples = {
                            @ExampleObject(name = "cliente", value = "{ \"email\": \"cliente@petsalud.cl\", \"password\": \"Cliente#2025\" }"),
                            @ExampleObject(name = "empleado", value = "{ \"email\": \"empleado@petsalud.cl\", \"password\": \"Empleado#2025\" }"),
                            @ExampleObject(name = "gerente", value = "{ \"email\": \"gerente@petsalud.cl\", \"password\": \"Gerente#2025\" }")
                    }))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Autenticado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = AuthResponse.class),
                            examples = @ExampleObject(name = "login", value = EjemplosOpenApi.LOGIN))),
            @ApiResponse(responseCode = "400", description = "Email o password con formato invalido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class))),
            @ApiResponse(responseCode = "401", description = "Credenciales invalidas (mensaje generico)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class))),
            @ApiResponse(responseCode = "429", description = "Cuenta bloqueada temporalmente por fuerza bruta",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String email = request.email().trim().toLowerCase();
        String ip = http.getRemoteAddr();

        if (loginAttemptService.estaBloqueado(email)) {
            auditoria.registrar(TipoEventoSeguridad.CUENTA_BLOQUEADA, email, ip, http.getRequestURI(),
                    "intento durante bloqueo");
            return error(HttpStatus.TOO_MANY_REQUESTS, "Cuenta bloqueada temporalmente",
                    "Demasiados intentos fallidos. Intente nuevamente en "
                            + LoginAttemptService.DURACION_BLOQUEO.toMinutes() + " minutos");
        }
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
            UsuarioDetails usuario = (UsuarioDetails) auth.getPrincipal();
            loginAttemptService.loginExitoso(email);
            auditoria.registrar(TipoEventoSeguridad.LOGIN_EXITOSO, email, ip, http.getRequestURI(), usuario.getRol().name());
            String token = jwtUtil.generarToken(usuario);
            EntityModel<AuthResponse> modelo = EntityModel.of(new AuthResponse(token, "Bearer",
                    jwtUtil.getExpiracionMs() / 1000, usuario.getUsername(), usuario.getRol().name()));
            modelo.add(linkTo(methodOn(UsuarioController.class).miPerfil(null)).withRel("perfil"));
            modelo.add(linkTo(methodOn(ProductoController.class).listarProductos()).withRel("productos"));
            if (usuario.getRol() == Rol.CLIENTE) {
                modelo.add(linkTo(methodOn(MascotaController.class).listarMascotasPorPropietario(usuario.getId()))
                        .withRel("mis-mascotas"));
                modelo.add(linkTo(methodOn(VentaController.class).listarVentasPorUsuario(usuario.getId()))
                        .withRel("mis-ventas"));
            } else {
                modelo.add(linkTo(methodOn(CitaController.class).listarTodasLasCitas()).withRel("citas"));
            }
            return ResponseEntity.ok(modelo);
        } catch (AuthenticationException e) {
            boolean bloqueada = loginAttemptService.loginFallido(email);
            auditoria.registrar(bloqueada ? TipoEventoSeguridad.CUENTA_BLOQUEADA : TipoEventoSeguridad.LOGIN_FALLIDO,
                    email, ip, http.getRequestURI(), e.getClass().getSimpleName());
            // Mensaje generico: no revela si el usuario existe (evita enumeracion de cuentas)
            return error(HttpStatus.UNAUTHORIZED, "No autorizado", "Credenciales invalidas");
        }
    }

    /** Registro publico de clientes. El rol se fuerza a CLIENTE (no se acepta desde el cliente). */
    @PostMapping("/registro")
    @Operation(summary = "Registro publico de clientes",
            description = "Crea siempre un usuario CLIENTE (el rol no se acepta desde el cliente). Password: 8+ caracteres con mayuscula, minuscula, numero y simbolo. "
                    + "Requiere aceptar la politica de privacidad (aceptaPoliticaPrivacidad=true); aceptaMarketing es opcional.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = RegistroRequest.class),
                    examples = @ExampleObject(name = "cliente", value = """
                            { "email": "nuevo@petsalud.cl", "password": "Segura#2025", "nombre": "Nuevo",
                              "apellido": "Cliente", "telefono": "+56 9 1234 5678", "direccion": "Av. Siempre Viva 123",
                              "aceptaPoliticaPrivacidad": true, "aceptaMarketing": true }""")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cliente registrado (sin password en la respuesta)",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Usuario.class))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos, password debil, HTML en campos o email duplicado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Usuario>> registro(@Valid @RequestBody RegistroRequest request) {
        Usuario usuario = Usuario.builder()
                .email(request.email())
                .password(request.password())
                .nombre(request.nombre())
                .apellido(request.apellido())
                .telefono(request.telefono())
                .direccion(request.direccion())
                .rol(Rol.CLIENTE)
                .consentimientoDatos(true)
                .consentimientoMarketing(Boolean.TRUE.equals(request.aceptaMarketing()))
                .fechaConsentimiento(LocalDateTime.now())
                .build();
        EntityModel<Usuario> modelo = usuarioAssembler.toModel(usuarioService.registrarUsuario(usuario));
        modelo.add(linkTo(methodOn(AuthController.class).login(null, null))
                .withRel("login").withTitle("POST - iniciar sesion con el nuevo usuario"));
        return ResponseEntity.status(HttpStatus.CREATED).body(modelo);
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String error, String mensaje) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("status", status.value());
        cuerpo.put("error", error);
        cuerpo.put("mensaje", mensaje);
        return ResponseEntity.status(status).body(cuerpo);
    }
}
