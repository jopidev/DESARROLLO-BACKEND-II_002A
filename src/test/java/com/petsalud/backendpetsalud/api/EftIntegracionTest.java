package com.petsalud.backendpetsalud.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.PedidoProveedorRepository;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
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

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integracion de las funcionalidades de la EFT: inventario por sucursal, pedidos automaticos,
 * puntos, recordatorios, campanas, reportes, privacidad, reservas y salud del servicio.
 * Ejecutan la aplicacion completa (seguridad JWT + JPA/H2 + HATEOAS) con MockMvc.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EftIntegracionTest {

    private static final String GERENTE = "gerente@petsalud.cl";
    private static final String EMPLEADO = "empleado@petsalud.cl";
    private static final String CLIENTE = "cliente@petsalud.cl";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper om;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private SucursalRepository sucursalRepository;
    @Autowired private StockSucursalRepository stockRepository;
    @Autowired private PedidoProveedorRepository pedidoRepository;
    @Autowired private NotificacionRepository notificacionRepository;
    @Autowired private MascotaRepository mascotaRepository;
    @Autowired private CitaRepository citaRepository;

    // ----------------------------------------------------------------- utilidades

    private String bearer(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + om.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }

    private String bearer(String email) throws Exception {
        return bearer(email, switch (email) {
            case GERENTE -> "Gerente#2025";
            case EMPLEADO -> "Empleado#2025";
            default -> "Cliente#2025";
        });
    }

    private JsonNode json(MvcResult r) throws Exception {
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Long idUsuario(String email) {
        return usuarioRepository.findByEmail(email).orElseThrow().getId();
    }

    private Producto producto(String nombre) {
        return productoRepository.findByNombre(nombre).orElseThrow();
    }

    private Sucursal sucursal(String nombre) {
        return sucursalRepository.findAll().stream().filter(s -> s.getNombre().equals(nombre)).findFirst().orElseThrow();
    }

    private int stock(Producto p, Sucursal s) {
        return stockRepository.findByProductoIdAndSucursalId(p.getId(), s.getId()).orElseThrow().getCantidad();
    }

    // ======================================================= inventario y ventas

    @Test
    @DisplayName("EFT-01 Inventario por sucursal: solo personal; muestra stock critico y enlaces HATEOAS")
    void inventarioPorRol() throws Exception {
        mvc.perform(get("/api/inventario/sucursales").header(HttpHeaders.AUTHORIZATION, bearer(CLIENTE)))
                .andExpect(status().isForbidden());
        String empleado = bearer(EMPLEADO);
        mvc.perform(get("/api/inventario/sucursales").header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.sucursales", hasSize(4)))
                .andExpect(jsonPath("$._embedded.sucursales[0]._links.stock.href").exists());
        Long bravecto = producto("Bravecto Perro 10-20kg").getId();
        mvc.perform(get("/api/inventario/productos/" + bravecto).header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.stock", hasSize(4)))
                .andExpect(jsonPath("$._embedded.stock[?(@.critico == true)]", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$._embedded.stock[0]._links.ajustar.href").exists())
                .andExpect(jsonPath("$._links.producto.href").exists());
    }

    @Test
    @DisplayName("EFT-02 Venta en sucursal: descuenta stock local, otorga puntos y genera pedido automatico; "
            + "recibir el pedido repone el stock y no puede repetirse (409)")
    void ventaConReposicionAutomatica() throws Exception {
        Producto alimento = producto("Alimento Premium Perro 15kg");
        Sucursal providencia = sucursal("Providencia");
        int stockAntes = stock(alimento, providencia);
        int totalAntes = alimento.getStock();

        mvc.perform(post("/api/ventas").header(HttpHeaders.AUTHORIZATION, bearer(CLIENTE))
                        .param("usuarioId", idUsuario(CLIENTE).toString())
                        .param("sucursalId", providencia.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("[" + alimento.getId() + "]"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.puntosOtorgados").value(399))
                .andExpect(jsonPath("$.sucursal.nombre").value("Providencia"));

        assertThat(stock(alimento, providencia)).isEqualTo(stockAntes - 1);
        assertThat(producto("Alimento Premium Perro 15kg").getStock()).isEqualTo(totalAntes - 1);

        // Providencia queda en el umbral (5): debe existir un pedido pendiente al proveedor
        PedidoProveedor pedido = pedidoRepository.findByEstadoOrderByFechaCreacionDesc(EstadoPedido.PENDIENTE).stream()
                .filter(p -> p.getProducto().getId().equals(alimento.getId())
                        && p.getSucursal().getId().equals(providencia.getId()))
                .findFirst().orElseThrow();
        assertThat(pedido.getProveedor().getNombre()).contains("Royal Canin");

        String empleado = bearer(EMPLEADO);
        mvc.perform(get("/api/inventario/pedidos/" + pedido.getId()).header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.recibir.href").exists());
        int antesDeRecibir = stock(alimento, providencia);
        mvc.perform(put("/api/inventario/pedidos/" + pedido.getId() + "/recibir").header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECIBIDO"))
                .andExpect(jsonPath("$._links.recibir").doesNotExist());
        assertThat(stock(alimento, providencia)).isEqualTo(antesDeRecibir + pedido.getCantidad());
        mvc.perform(put("/api/inventario/pedidos/" + pedido.getId() + "/recibir").header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("EFT-03 Revision de stock (GERENTE) genera pedidos para todo el stock critico; EMPLEADO recibe 403")
    void revisionDeStock() throws Exception {
        mvc.perform(post("/api/inventario/revision-stock").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/inventario/revision-stock").header(HttpHeaders.AUTHORIZATION, bearer(GERENTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidosGenerados").isNumber());
        Sucursal vina = sucursal("Vina del Mar");
        assertThat(pedidoRepository.existsByProductoIdAndSucursalIdAndEstado(
                producto("Bravecto Perro 10-20kg").getId(), vina.getId(), EstadoPedido.PENDIENTE)).isTrue();
    }

    @Test
    @DisplayName("EFT-04 Ajuste de stock: ingreso valido actualiza el total; merma que deja negativo responde 400")
    void ajusteDeStock() throws Exception {
        String empleado = bearer(EMPLEADO);
        Producto collar = producto("Collar Antipulgas");
        Sucursal providencia = sucursal("Providencia");
        int totalAntes = collar.getStock();
        String ruta = "/api/inventario/productos/" + collar.getId() + "/sucursales/" + providencia.getId();
        mvc.perform(put(ruta).param("delta", "10").param("umbralMinimo", "2").header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(10))
                .andExpect(jsonPath("$.critico").value(false));
        assertThat(producto("Collar Antipulgas").getStock()).isEqualTo(totalAntes + 10);
        mvc.perform(put(ruta).param("delta", "-50").header(HttpHeaders.AUTHORIZATION, empleado))
                .andExpect(status().isBadRequest());
    }

    // ======================================================= citas

    @Test
    @DisplayName("EFT-05 Integridad de reservas: el mismo veterinario no puede tener dos citas a la misma hora (409)")
    void reservaDoble() throws Exception {
        Long firulais = mascotaRepository.findByPropietarioId(idUsuario(CLIENTE)).get(0).getId();
        String fecha = citaRepository.findByMascotaId(firulais).get(0).getFechaHora().toString();
        mvc.perform(post("/api/citas").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO))
                        .param("mascotaId", firulais.toString())
                        .param("veterinarioId", idUsuario(EMPLEADO).toString())
                        .param("fechaHora", fecha)
                        .param("motivo", "Segunda reserva en el mismo horario"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("El veterinario ya tiene una cita agendada en ese horario"));
    }

    // ======================================================= notificaciones automaticas

    @Test
    @DisplayName("EFT-06 Recordatorios automaticos: notifican citas (48 h) y controles (7 dias) una sola vez")
    void recordatorios() throws Exception {
        String gerente = bearer(GERENTE);
        mvc.perform(post("/api/notificaciones/recordatorios").header(HttpHeaders.AUTHORIZATION, gerente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citas").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.controles").value(greaterThanOrEqualTo(2)));
        Long cliente2 = idUsuario("cliente2@petsalud.cl");
        assertThat(notificacionRepository.findByUsuarioId(cliente2))
                .anyMatch(n -> n.getMensaje().contains("Luna tiene cita"))
                .anyMatch(n -> n.getMensaje().contains("desparasitacion"));
        // segunda ejecucion: no repite avisos ya enviados
        mvc.perform(post("/api/notificaciones/recordatorios").header(HttpHeaders.AUTHORIZATION, gerente))
                .andExpect(jsonPath("$.citas").value(0))
                .andExpect(jsonPath("$.controles").value(0));
        mvc.perform(post("/api/notificaciones/recordatorios").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("EFT-07 Campanas: solo llegan a clientes con consentimiento comercial; tipo invalido 400")
    void campanas() throws Exception {
        String gerente = bearer(GERENTE);
        mvc.perform(post("/api/notificaciones/campanas").header(HttpHeaders.AUTHORIZATION, gerente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"Adopcion\",\"mensaje\":\"Jornada de adopcion el sabado\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.destinatarios").value(greaterThanOrEqualTo(1)));
        assertThat(notificacionRepository.findByUsuarioId(idUsuario(CLIENTE)))
                .anyMatch(n -> "Adopcion".equals(n.getTipo()));
        assertThat(notificacionRepository.findByUsuarioId(idUsuario("cliente2@petsalud.cl")))
                .as("cliente2 no dio consentimiento comercial")
                .noneMatch(n -> "Adopcion".equals(n.getTipo()));
        mvc.perform(post("/api/notificaciones/campanas").header(HttpHeaders.AUTHORIZATION, gerente)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tipo\":\"Spam\",\"mensaje\":\"hola\"}"))
                .andExpect(status().isBadRequest());
    }

    // ======================================================= reportes

    @Test
    @DisplayName("EFT-08 Reportes de gestion: indice HATEOAS y rankings solo para GERENTE")
    void reportes() throws Exception {
        mvc.perform(get("/api/reportes").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isForbidden());
        String gerente = bearer(GERENTE);
        JsonNode indice = json(mvc.perform(get("/api/reportes").header(HttpHeaders.AUTHORIZATION, gerente))
                .andExpect(status().isOk()).andReturn());
        String top = indice.path("_links").path("productos-mas-vendidos").path("href").asText();
        assertThat(top).contains("/api/reportes/productos-mas-vendidos");
        mvc.perform(get(top).header(HttpHeaders.AUTHORIZATION, gerente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.productos[0].unidades").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$._links.reportes.href").exists());
        mvc.perform(get("/api/reportes/ventas-mensuales").header(HttpHeaders.AUTHORIZATION, gerente))
                .andExpect(jsonPath("$._embedded.meses", hasSize(greaterThanOrEqualTo(1))));
        mvc.perform(get("/api/reportes/servicios").header(HttpHeaders.AUTHORIZATION, gerente))
                .andExpect(jsonPath("$._embedded.servicios[0].servicio").exists());
    }

    // ======================================================= privacidad

    @Test
    @DisplayName("EFT-09 Registro exige aceptar la politica de privacidad")
    void registroSinConsentimiento() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sin.consentimiento@petsalud.cl\",\"password\":\"Segura#2025\",\"nombre\":\"Sin\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.aceptaPoliticaPrivacidad").exists());
    }

    @Test
    @DisplayName("EFT-10 Derechos del titular: exporta sus datos, revoca consentimiento y suprime su cuenta; "
            + "luego no puede iniciar sesion y su token deja de ser valido")
    void derechosDelTitular() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"titular@petsalud.cl\",\"password\":\"Titular#2025\",\"nombre\":\"Tita\","
                                + "\"telefono\":\"+56 9 5555 1234\",\"aceptaPoliticaPrivacidad\":true,\"aceptaMarketing\":true}"))
                .andExpect(status().isCreated());
        String titular = bearer("titular@petsalud.cl", "Titular#2025");

        mvc.perform(get("/api/privacidad/mis-datos").header(HttpHeaders.AUTHORIZATION, titular))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("titular@petsalud.cl"))
                .andExpect(jsonPath("$.consentimientoDatos").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$._links['suprimir-cuenta'].href").exists());
        mvc.perform(put("/api/privacidad/consentimiento").param("marketing", "false").header(HttpHeaders.AUTHORIZATION, titular))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentimientoMarketing").value(false));

        mvc.perform(delete("/api/privacidad/mi-cuenta").header(HttpHeaders.AUTHORIZATION, titular))
                .andExpect(status().isNoContent());
        assertThat(usuarioRepository.findByEmail("titular@petsalud.cl")).isEmpty();
        mvc.perform(get("/api/privacidad/mis-datos").header(HttpHeaders.AUTHORIZATION, titular))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"titular@petsalud.cl\",\"password\":\"Titular#2025\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("EFT-11 El personal no puede usar el endpoint de supresion de cuentas de clientes (403)")
    void supresionSoloCliente() throws Exception {
        mvc.perform(delete("/api/privacidad/mi-cuenta").header(HttpHeaders.AUTHORIZATION, bearer(EMPLEADO)))
                .andExpect(status().isForbidden());
    }

    // ======================================================= integracion / despliegue

    @Test
    @DisplayName("EFT-12 /actuator/health responde UP sin token y sin detalles internos")
    void salud() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    @DisplayName("EFT-13 El contrato OpenAPI documenta los nuevos modulos (inventario, reportes, privacidad)")
    void contratoIncluyeNuevosModulos() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.version").value("v2.0.0"))
                .andExpect(jsonPath("$.paths['/api/inventario/pedidos/{id}/recibir'].put.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/reportes/productos-mas-vendidos'].get.summary").exists())
                .andExpect(jsonPath("$.paths['/api/privacidad/mi-cuenta'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/notificaciones/campanas'].post.responses['201']").exists());
    }
}
