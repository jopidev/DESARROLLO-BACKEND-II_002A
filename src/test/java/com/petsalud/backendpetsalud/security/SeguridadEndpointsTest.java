package com.petsalud.backendpetsalud.security;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.service.CitaService;
import com.petsalud.backendpetsalud.service.ExpedienteMedicoService;
import com.petsalud.backendpetsalud.service.MascotaService;
import com.petsalud.backendpetsalud.service.NotificacionService;
import com.petsalud.backendpetsalud.service.ProductoService;
import com.petsalud.backendpetsalud.service.RecompensaService;
import com.petsalud.backendpetsalud.service.UsuarioService;
import com.petsalud.backendpetsalud.service.VentaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Valida la autenticación (usuario/contraseña con HTTP Basic) y la autorización por rol
 * sobre los endpoints reales del backend. Los servicios se simulan con Mockito, por lo que
 * solo se evalúa la capa web + Spring Security.
 */
@WebMvcTest
@Import(SecurityConfig.class)
@DisplayName("Seguridad - autenticación y autorización por rol")
class SeguridadEndpointsTest {

    @Autowired
    private MockMvc mvc;

    @MockBean private UsuarioDetailsService usuarioDetailsService;
    @MockBean private CitaService citaService;
    @MockBean private ExpedienteMedicoService expedienteMedicoService;
    @MockBean private MascotaService mascotaService;
    @MockBean private VentaService ventaService;
    @MockBean private ProductoService productoService;
    @MockBean private UsuarioService usuarioService;
    @MockBean private NotificacionService notificacionService;
    @MockBean private RecompensaService recompensaService;

    @Nested
    @DisplayName("Autenticación con usuario y contraseña")
    class Autenticacion {

        @Test
        @DisplayName("Sin credenciales -> 401")
        void sinCredenciales() throws Exception {
            mvc.perform(get("/api/citas/1")).andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Credenciales válidas -> acceso concedido")
        void credencialesValidas() throws Exception {
            mockUsuarioReal("vet@petsalud.cl", "clave123", Rol.VETERINARIO);
            when(citaService.obtenerCitaPorId(1L)).thenReturn(Optional.of(new Cita()));

            mvc.perform(get("/api/citas/1").with(httpBasic("vet@petsalud.cl", "clave123")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Contraseña incorrecta -> 401")
        void passwordIncorrecta() throws Exception {
            mockUsuarioReal("vet@petsalud.cl", "clave123", Rol.VETERINARIO);

            mvc.perform(get("/api/citas/1").with(httpBasic("vet@petsalud.cl", "otraClave")))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("El registro de usuarios es público (sin login ni token CSRF)")
        void registroPublico() throws Exception {
            when(usuarioService.registrarUsuario(any(Usuario.class))).thenReturn(new Usuario());

            mvc.perform(post("/api/usuarios/registro").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"nuevo@petsalud.cl\",\"password\":\"clave123\"}"))
                    .andExpect(status().isOk());
        }

        private void mockUsuarioReal(String email, String password, Rol rol) {
            Usuario u = Usuario.builder().email(email)
                    .password(new BCryptPasswordEncoder().encode(password)).rol(rol).build();
            when(usuarioDetailsService.loadUserByUsername(email)).thenReturn(new UsuarioDetails(u));
        }
    }

    @Nested
    @DisplayName("Expedientes médicos: solo VETERINARIO o ADMIN")
    class Expedientes {

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede leer fichas clínicas -> 403")
        void clienteNoLee() throws Exception {
            mvc.perform(get("/api/expedientes/1")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede crear fichas clínicas -> 403")
        void clienteNoCrea() throws Exception {
            mvc.perform(post("/api/expedientes").param("mascotaId", "1").param("veterinarioId", "2")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"diagnostico\":\"x\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "VETERINARIO")
        @DisplayName("VETERINARIO lee fichas clínicas -> 200")
        void veterinarioLee() throws Exception {
            when(expedienteMedicoService.obtenerRegistroPorId(1L)).thenReturn(Optional.of(new ExpedienteMedico()));

            mvc.perform(get("/api/expedientes/1")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "VETERINARIO")
        @DisplayName("VETERINARIO registra una atención -> 200")
        void veterinarioCrea() throws Exception {
            when(expedienteMedicoService.agregarRegistro(eq(1L), eq(2L), any(ExpedienteMedico.class)))
                    .thenReturn(new ExpedienteMedico());

            mvc.perform(post("/api/expedientes").param("mascotaId", "1").param("veterinarioId", "2")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"diagnostico\":\"Otitis\"}"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "ADMIN")
        @DisplayName("ADMIN consulta el historial de una mascota -> 200")
        void adminLeeHistorial() throws Exception {
            when(expedienteMedicoService.listarRegistrosPorMascota(1L)).thenReturn(List.of());

            mvc.perform(get("/api/expedientes/mascota/1")).andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Citas")
    class Citas {

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE agenda una cita -> 200")
        void clienteAgenda() throws Exception {
            when(citaService.agendarCita(anyLong(), anyLong(), any(LocalDateTime.class), anyString())).thenReturn(new Cita());

            mvc.perform(post("/api/citas").param("mascotaId", "1").param("veterinarioId", "2")
                            .param("fechaHora", "2030-01-15T10:00:00").param("motivo", "Control"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede marcar una cita como completada -> 403")
        void clienteNoCambiaEstado() throws Exception {
            mvc.perform(put("/api/citas/1/estado").param("estado", "Completada"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "VETERINARIO")
        @DisplayName("VETERINARIO cambia el estado de una cita -> 200")
        void veterinarioCambiaEstado() throws Exception {
            when(citaService.actualizarEstadoCita(1L, "Completada")).thenReturn(new Cita());

            mvc.perform(put("/api/citas/1/estado").param("estado", "Completada"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no ve la agenda completa de un veterinario -> 403")
        void clienteNoVeAgendaVeterinario() throws Exception {
            mvc.perform(get("/api/citas/veterinario/2")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("Un error de negocio responde 400 con mensaje (no 500)")
        void errorDeNegocio_400() throws Exception {
            when(citaService.agendarCita(anyLong(), anyLong(), any(LocalDateTime.class), anyString()))
                    .thenThrow(new IllegalArgumentException("Mascota no encontrada"));

            mvc.perform(post("/api/citas").param("mascotaId", "99").param("veterinarioId", "2")
                            .param("fechaHora", "2030-01-15T10:00:00").param("motivo", "Control"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(authorities = "VETERINARIO")
        @DisplayName("Un conflicto de estado/horario responde 409")
        void conflicto_409() throws Exception {
            when(citaService.actualizarEstadoCita(1L, "Completada"))
                    .thenThrow(new IllegalStateException("Transición no permitida"));

            mvc.perform(put("/api/citas/1/estado").param("estado", "Completada"))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("Usuarios, productos y ventas")
    class Administracion {

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no lista todos los usuarios -> 403")
        void clienteNoListaUsuarios() throws Exception {
            mvc.perform(get("/api/usuarios")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no elimina usuarios -> 403")
        void clienteNoEliminaUsuarios() throws Exception {
            mvc.perform(delete("/api/usuarios/5")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "ADMIN")
        @DisplayName("ADMIN lista usuarios -> 200")
        void adminListaUsuarios() throws Exception {
            when(usuarioService.listarUsuarios()).thenReturn(List.of());

            mvc.perform(get("/api/usuarios")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE consulta el catálogo de productos -> 200")
        void clienteVeCatalogo() throws Exception {
            when(productoService.listarProductos()).thenReturn(List.of());

            mvc.perform(get("/api/productos")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no crea productos -> 403")
        void clienteNoCreaProducto() throws Exception {
            mvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"x\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "ADMIN")
        @DisplayName("ADMIN crea productos -> 200")
        void adminCreaProducto() throws Exception {
            when(productoService.agregarProducto(any(Producto.class))).thenReturn(new Producto());

            mvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Collar\"}"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE realiza una compra -> 200")
        void clienteCompra() throws Exception {
            when(ventaService.realizarVenta(eq(1L), anyList())).thenReturn(new Venta());

            mvc.perform(post("/api/ventas").param("usuarioId", "1")
                            .contentType(MediaType.APPLICATION_JSON).content("[1,2]"))
                    .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no ve el listado global de ventas -> 403")
        void clienteNoVeTodasLasVentas() throws Exception {
            mvc.perform(get("/api/ventas")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "ADMIN")
        @DisplayName("ADMIN ve el listado global de ventas -> 200")
        void adminVeTodasLasVentas() throws Exception {
            when(ventaService.listarTodasLasVentas()).thenReturn(List.of());

            mvc.perform(get("/api/ventas")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede regalarse puntos de recompensa -> 403")
        void clienteNoAsignaPuntos() throws Exception {
            mvc.perform(post("/api/recompensas/usuario/1").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"puntos\":99999}"))
                    .andExpect(status().isForbidden());
        }
    }
}
