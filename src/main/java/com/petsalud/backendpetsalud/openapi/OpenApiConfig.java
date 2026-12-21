package com.petsalud.backendpetsalud.openapi;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuracion global del contrato OpenAPI 3 (OAS) del backend PetSalud.
 * - Metadatos (titulo, version, contacto, licencia).
 * - Esquema de seguridad "bearerAuth" (JWT) aplicado por defecto a todas las operaciones.
 * - Etiquetas (tags) ordenadas por dominio.
 * - Respuestas de error comunes (401, 403, 500) agregadas de forma consistente a cada operacion.
 */
@Configuration
public class OpenApiConfig {

    public static final String SEGURIDAD_JWT = "bearerAuth";
    public static final String HAL_JSON = "application/hal+json";

    @Bean
    public OpenAPI petSaludOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("API Backend Clinica Veterinaria PetSalud")
                        .version("v2.0.0")
                        .description("""
                                API REST de la Clinica Veterinaria PetSalud: mascotas, citas, expedientes medicos, \
                                productos, inventario por sucursal, pedidos a proveedores, ventas, recompensas, \
                                notificaciones, reportes y derechos de privacidad del titular.

                                **Procesos automaticos:** recordatorios diarios de citas, vacunas y controles; \
                                revision horaria de stock con pedidos automaticos a proveedores; puntos de \
                                fidelizacion por compras y servicios.

                                **Autenticacion:** obtenga un token con `POST /api/auth/login` y presione **Authorize** \
                                para enviarlo como `Bearer <token>`.

                                **HATEOAS:** las respuestas usan HAL (`application/hal+json`). Cada recurso incluye \
                                `_links` con su URL (`self`), los recursos relacionados y las acciones disponibles \
                                segun el rol del usuario. Las colecciones devuelven los elementos en `_embedded`.

                                **Roles:** CLIENTE (solo sus datos), EMPLEADO (atencion e inventario) y GERENTE \
                                (administracion, reportes y auditoria).""")
                        .contact(new Contact().name("Grupo PetSalud - Desarrollo Backend II")
                                .url("https://github.com/jopidev/DESARROLLO-BACKEND-II_002A"))
                        .license(new License().name("Uso academico - Duoc UC")))
                .externalDocs(new ExternalDocumentation()
                        .description("Especificacion HAL (Hypertext Application Language)")
                        .url("https://stateless.group/hal_specification.html"))
                .components(new Components()
                        .addSecuritySchemes(SEGURIDAD_JWT, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token JWT obtenido en POST /api/auth/login (vigencia 15 minutos)")))
                .addSecurityItem(new SecurityRequirement().addList(SEGURIDAD_JWT))
                .tags(List.of(
                        new Tag().name("Autenticacion").description("Login y registro publico de clientes"),
                        new Tag().name("Mascotas").description("Gestion de mascotas y su propietario"),
                        new Tag().name("Citas").description("Agendamiento y seguimiento de citas medicas"),
                        new Tag().name("Expedientes medicos").description("Diagnosticos, tratamientos y observaciones"),
                        new Tag().name("Productos").description("Catalogo e inventario de productos"),
                        new Tag().name("Inventario").description("Stock por sucursal en tiempo real y pedidos automaticos a proveedores"),
                        new Tag().name("Ventas").description("Registro de ventas y detalle de productos"),
                        new Tag().name("Recompensas").description("Puntos de fidelizacion acumulados"),
                        new Tag().name("Notificaciones").description("Mensajes personalizados para clientes"),
                        new Tag().name("Usuarios").description("Perfiles y administracion de usuarios"),
                        new Tag().name("Privacidad").description("Derechos del titular: acceso, consentimiento y supresion (Ley 19.628 / 21.719)"),
                        new Tag().name("Reportes").description("Productos y servicios mas demandados y tendencias de compra (GERENTE)"),
                        new Tag().name("Auditoria").description("Monitoreo de eventos de seguridad (GERENTE)")));
    }

    /**
     * Agrega a todas las operaciones protegidas las respuestas de error estandar (si el metodo no las declaro)
     * y registra el esquema ErrorRespuesta. Asi el contrato es consistente en toda la API.
     */
    @Bean
    public OpenApiCustomizer respuestasDeErrorComunes() {
        return openApi -> {
            Map<String, Schema> esquemas = ModelConverters.getInstance().read(ErrorRespuesta.class);
            esquemas.forEach((nombre, esquema) -> openApi.getComponents().addSchemas(nombre, esquema));
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((ruta, item) -> item.readOperations().forEach(operacion -> {
                ApiResponses respuestas = operacion.getResponses();
                if (respuestas == null) {
                    respuestas = new ApiResponses();
                    operacion.setResponses(respuestas);
                }
                if (!ruta.startsWith("/api/auth")) {
                    agregar(respuestas, "401", "No autenticado: falta el token JWT o es invalido/expirado");
                    agregar(respuestas, "403", "Prohibido: el rol del usuario no permite la operacion o el recurso no le pertenece");
                }
                agregar(respuestas, "500", "Error interno (sin detalles tecnicos)");
                // Ejemplo propio para cada codigo de error (evita que todos muestren el mismo ejemplo del esquema)
                respuestas.forEach((codigo, respuesta) -> asignarEjemploDeError(ruta, codigo, respuesta));
            }));
        };
    }

    private static final Map<String, String[]> ERRORES = Map.of(
            "400", new String[]{"Bad Request", "Datos de entrada invalidos"},
            "401", new String[]{"No autorizado", "Se requiere autenticacion"},
            "403", new String[]{"Prohibido", "No tiene permisos para este recurso"},
            "404", new String[]{"Not Found", "Recurso no encontrado"},
            "409", new String[]{"Conflict", "Conflicto de datos"},
            "429", new String[]{"Cuenta bloqueada temporalmente", "Demasiados intentos fallidos. Intente nuevamente en 15 minutos"},
            "500", new String[]{"Internal Server Error", "Error interno del servidor"});

    private static void asignarEjemploDeError(String ruta, String codigo, ApiResponse respuesta) {
        String[] datos = ERRORES.get(codigo);
        if (datos == null || respuesta.getContent() == null) {
            return;
        }
        MediaType json = respuesta.getContent().get("application/json");
        if (json == null || json.getExample() != null || (json.getExamples() != null && !json.getExamples().isEmpty())) {
            return;
        }
        Map<String, Object> ejemplo = new LinkedHashMap<>();
        ejemplo.put("fecha", "2026-12-14T23:10:05.123Z");
        ejemplo.put("status", Integer.parseInt(codigo));
        ejemplo.put("error", datos[0]);
        ejemplo.put("mensaje", "401".equals(codigo) && ruta.startsWith("/api/auth") ? "Credenciales invalidas" : datos[1]);
        ejemplo.put("ruta", ruta);
        if ("400".equals(codigo)) {
            ejemplo.put("errores", Map.of("nombre", "no debe estar vacio"));
        }
        json.setExample(ejemplo);
    }

    private static void agregar(ApiResponses respuestas, String codigo, String descripcion) {
        if (!respuestas.containsKey(codigo)) {
            // Contenido nuevo por respuesta: cada una recibe luego su propio ejemplo
            Content errorJson = new Content().addMediaType("application/json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ErrorRespuesta")));
            respuestas.addApiResponse(codigo, new ApiResponse().description(descripcion).content(errorJson));
        }
    }
}