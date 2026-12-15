package com.petsalud.backendpetsalud.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la documentacion OpenAPI (springdoc) y de los enlaces HATEOAS (HAL).
 * Ademas exporta el contrato a docs/openapi.json para importarlo en Postman.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HateoasOpenApiIntegracionTest {

    private static final String GERENTE = "gerente@petsalud.cl";
    private static final String EMPLEADO = "empleado@petsalud.cl";
    private static final String CLIENTE = "cliente@petsalud.cl";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper om;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private MascotaRepository mascotaRepository;
    @Autowired private CitaRepository citaRepository;
    @Autowired private NotificacionRepository notificacionRepository;

    // ----------------------------------------------------------------- utilidades

    private String bearer(String email) throws Exception {
        String pw = switch (email) {
            case GERENTE -> "Gerente#2025";
            case EMPLEADO -> "Empleado#2025";
            default -> "Cliente#2025";
        };
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("email", email, "password", pw))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + om.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode getJson(String url, String token) throws Exception {
        MvcResult r = mvc.perform(get(URI.create(url)).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String href(JsonNode recurso, String rel) {
        JsonNode link = recurso.path("_links").path(rel);
        assertThat(link.isMissingNode()).as("enlace '%s' presente", rel).isFalse();
        return link.isArray() ? link.get(0).path("href").asText() : link.path("href").asText();
    }

    private Long idCliente() {
        return usuarioRepository.findByEmail(CLIENTE).orElseThrow().getId();
    }

    private Long idMascotaCliente() {
        return mascotaRepository.findByPropietarioId(idCliente()).get(0).getId();
    }

    private Long idCitaCliente() {
        return citaRepository.findByMascotaId(idMascotaCliente()).get(0).getId();
    }

    // ======================================================= OpenAPI

    @Test
    @DisplayName("OAS-01 /v3/api-docs publica un contrato OpenAPI 3 valido y se exporta a docs/openapi.json")
    void contratoOpenApi() throws Exception {
        MvcResult r = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi", startsWith("3.")))
                .andExpect(jsonPath("$.info.title").value("API Backend Clinica Veterinaria PetSalud"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.components.schemas.ErrorRespuesta").exists())
                .andExpect(jsonPath("$.paths['/api/citas'].get.summary").value("Listar todas las citas"))
                .andExpect(jsonPath("$.paths['/api/citas'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/citas/{id}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/citas/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/ventas'].get.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/expedientes'].get.responses['401']").exists())
                // cada codigo de error tiene su propio ejemplo coherente
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['429'].content['application/json'].example.status").value(429))
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['401'].content['application/json'].example.mensaje").value("Credenciales invalidas"))
                .andExpect(jsonPath("$.paths['/api/citas'].get.responses['401'].content['application/json'].example.status").value(401))
                .andExpect(jsonPath("$.paths['/api/citas'].get.responses['403'].content['application/json'].example.status").value(403))
                .andReturn();

        // Exporta el contrato (formateado) para importarlo en Postman y versionarlo junto al codigo
        JsonNode contrato = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        Path destino = Path.of("docs", "openapi.json");
        Files.createDirectories(destino.getParent());
        Files.writeString(destino, om.copy().enable(SerializationFeature.INDENT_OUTPUT).writeValueAsString(contrato),
                StandardCharsets.UTF_8);
        assertThat(destino).exists();
    }

    @Test
    @DisplayName("OAS-02 Todas las operaciones /api/** tienen resumen, respuesta 2xx y respuestas de error documentadas")
    void todasLasOperacionesDocumentadas() throws Exception {
        MvcResult r = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        JsonNode paths = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("paths");
        List<String> sinDocumentar = new ArrayList<>();
        int operaciones = 0;
        Iterator<Map.Entry<String, JsonNode>> rutas = paths.fields();
        while (rutas.hasNext()) {
            Map.Entry<String, JsonNode> ruta = rutas.next();
            Iterator<Map.Entry<String, JsonNode>> metodos = ruta.getValue().fields();
            while (metodos.hasNext()) {
                Map.Entry<String, JsonNode> metodo = metodos.next();
                operaciones++;
                JsonNode op = metodo.getValue();
                boolean tiene2xx = false;
                Iterator<String> codigos = op.path("responses").fieldNames();
                while (codigos.hasNext()) {
                    if (codigos.next().startsWith("2")) {
                        tiene2xx = true;
                    }
                }
                boolean errores = op.path("responses").has("500")
                        && (ruta.getKey().startsWith("/api/auth") || op.path("responses").has("401"));
                if (op.path("summary").asText().isBlank() || !tiene2xx || !errores) {
                    sinDocumentar.add(metodo.getKey().toUpperCase() + " " + ruta.getKey());
                }
            }
        }
        assertThat(operaciones).isGreaterThanOrEqualTo(40);
        assertThat(sinDocumentar).as("operaciones sin documentacion completa").isEmpty();
    }

    @Test
    @DisplayName("OAS-03 Swagger UI es accesible sin token y la API de negocio sigue protegida")
    void swaggerUiAccesible() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/api/citas")).andExpect(status().isUnauthorized());
    }

    // ======================================================= HATEOAS

    @Test
    @DisplayName("HAT-01 GET /api/citas devuelve coleccion HAL con enlaces por cita y enlaces de la coleccion")
    void coleccionDeCitas() throws Exception {
        mvc.perform(get("/api/citas").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("application/hal+json")))
                .andExpect(jsonPath("$._embedded.citas", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$._embedded.citas[0]._links.self.href", containsString("/api/citas/")))
                .andExpect(jsonPath("$._embedded.citas[0]._links.mascota.href", containsString("/api/mascotas/")))
                .andExpect(jsonPath("$._embedded.citas[0]._links.expedientes.href", containsString("/api/expedientes/mascota/")))
                .andExpect(jsonPath("$._embedded.citas[0]._links.veterinario.href", containsString("/api/usuarios/")))
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/citas")))
                .andExpect(jsonPath("$._links.agendar.href", containsString("/api/citas")));
    }

    @Test
    @DisplayName("HAT-02 Enlaces dinamicos segun rol: actualizar-estado solo aparece para el personal")
    void enlacesSegunRol() throws Exception {
        String url = "/api/citas/" + idCitaCliente();
        mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(CLIENTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href", endsWith(url)))
                .andExpect(jsonPath("$._links.mascota").exists())
                .andExpect(jsonPath("$._links.expedientes").exists())
                .andExpect(jsonPath("$._links.cancelar").exists())
                .andExpect(jsonPath("$._links['actualizar-estado']").doesNotExist())
                .andExpect(jsonPath("$._links.citas").doesNotExist());
        mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links['actualizar-estado'].href", containsString("/estado")))
                .andExpect(jsonPath("$._links.citas.href", endsWith("/api/citas")));
    }

    @Test
    @DisplayName("HAT-03 Navegacion: cita -> mascota -> propietario y cita -> expedientes siguiendo solo los enlaces")
    void navegacionSiguiendoEnlaces() throws Exception {
        String token = bearer(CLIENTE);
        JsonNode cita = getJson("/api/citas/" + idCitaCliente(), token);

        JsonNode mascota = getJson(href(cita, "mascota"), token);
        assertThat(mascota.path("nombre").asText()).isEqualTo("Firulais");

        JsonNode propietario = getJson(href(mascota, "propietario"), token);
        assertThat(propietario.path("email").asText()).isEqualTo(CLIENTE);
        assertThat(propietario.has("password")).isFalse();

        JsonNode historial = getJson(href(cita, "expedientes"), token);
        assertThat(historial.path("_embedded").path("expedientes").size()).isGreaterThanOrEqualTo(1);

        JsonNode citasMascota = getJson(href(mascota, "citas"), token);
        assertThat(citasMascota.path("_embedded").path("citas").size()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("HAT-04 Venta: un enlace 'producto' por cada producto vendido y enlaces al cliente")
    void enlacesDeVenta() throws Exception {
        String gerente = bearer(GERENTE);
        JsonNode ventas = getJson("/api/ventas", gerente);
        JsonNode venta = ventas.path("_embedded").path("ventas").get(0);
        assertThat(venta.path("_links").path("producto").isArray()).isTrue();
        assertThat(venta.path("_links").path("producto").size()).isEqualTo(2);
        JsonNode producto = getJson(href(venta, "producto"), gerente);
        assertThat(producto.path("_links").has("eliminar")).isTrue();

        String cliente = bearer(CLIENTE);
        JsonNode propias = getJson("/api/ventas/usuario/" + idCliente(), cliente);
        JsonNode ventaCliente = propias.path("_embedded").path("ventas").get(0);
        assertThat(ventaCliente.path("_links").has("cliente")).isTrue();
        assertThat(ventaCliente.path("_links").has("recompensas")).isTrue();
        assertThat(ventaCliente.path("_links").has("ventas")).as("reporte global solo para GERENTE").isFalse();
        getJson(href(ventaCliente, "recompensas"), cliente);
    }

    @Test
    @DisplayName("HAT-05 GET /api/expedientes: enlaces a mascota, historial y citas; protegido para CLIENTE")
    void coleccionDeExpedientes() throws Exception {
        mvc.perform(get("/api/expedientes").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.expedientes", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$._embedded.expedientes[0]._links.mascota").exists())
                .andExpect(jsonPath("$._embedded.expedientes[0]._links.historial").exists())
                .andExpect(jsonPath("$._embedded.expedientes[0]._links.citas").exists())
                .andExpect(jsonPath("$._links.self.href", endsWith("/api/expedientes")));
        mvc.perform(get("/api/expedientes").header(HttpHeaders.AUTHORIZATION, bearer(CLIENTE)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("HAT-06 POST /api/citas responde 201 con Location igual al enlace self, y el enlace funciona")
    void creacionConLocation() throws Exception {
        String token = bearer(CLIENTE);
        Long veterinarioId = usuarioRepository.findByEmail(EMPLEADO).orElseThrow().getId();
        MvcResult r = mvc.perform(post("/api/citas").header(HttpHeaders.AUTHORIZATION, token)
                        .param("mascotaId", idMascotaCliente().toString())
                        .param("veterinarioId", veterinarioId.toString())
                        .param("fechaHora", LocalDateTime.now().plusDays(10).withNano(0).toString())
                        .param("motivo", "Revision dental"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("Agendada"))
                .andExpect(jsonPath("$._links.self.href").exists())
                .andReturn();
        String location = r.getResponse().getHeader(HttpHeaders.LOCATION);
        JsonNode creada = om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(location).isEqualTo(href(creada, "self"));
        assertThat(getJson(location, token).path("motivo").asText()).isEqualTo("Revision dental");
    }

    @Test
    @DisplayName("HAT-07 Enlace segun estado: 'marcar-leida' desaparece cuando la notificacion ya fue leida")
    void enlaceSegunEstado() throws Exception {
        String token = bearer(CLIENTE);
        Long id = notificacionRepository.findByUsuarioId(idCliente()).get(0).getId();
        JsonNode antes = getJson("/api/notificaciones/" + id, token);
        String marcar = href(antes, "marcar-leida");
        mvc.perform(put(URI.create(marcar)).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isNoContent());
        JsonNode despues = getJson("/api/notificaciones/" + id, token);
        assertThat(despues.path("_links").has("marcar-leida")).isFalse();
        assertThat(despues.path("leida").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("HAT-08 Login y productos: enlaces de entrada y acciones de inventario solo para el personal")
    void enlacesDeEntradaYProductos() throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("email", CLIENTE, "password", "Cliente#2025"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$._links.perfil.href", endsWith("/api/usuarios/me")))
                .andExpect(jsonPath("$._links['mis-mascotas'].href", containsString("/api/mascotas/propietario/")))
                .andReturn();
        String token = "Bearer " + om.readTree(r.getResponse().getContentAsString()).get("token").asText();

        JsonNode catalogo = getJson("/api/productos", token);
        JsonNode producto = catalogo.path("_embedded").path("productos").get(0);
        assertThat(producto.path("_links").has("self")).isTrue();
        assertThat(producto.path("_links").has("categoria")).isTrue();
        assertThat(producto.path("_links").has("actualizar")).isFalse();
        assertThat(producto.path("_links").has("eliminar")).isFalse();
        getJson(href(producto, "categoria"), token);

        JsonNode perfil = getJson("/api/usuarios/me", token);
        assertThat(perfil.path("_links").has("mascotas")).isTrue();
        assertThat(perfil.path("_links").has("recompensas")).isTrue();
    }
}
