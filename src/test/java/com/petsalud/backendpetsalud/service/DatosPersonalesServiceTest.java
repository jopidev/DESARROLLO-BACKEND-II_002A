package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.dto.DatosPersonales;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.exception.RecursoNoEncontradoException;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de los derechos del titular (Ley 19.628 / Ley 21.719). */
@ExtendWith(MockitoExtension.class)
class DatosPersonalesServiceTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private MascotaRepository mascotaRepository;
    @Mock private ExpedienteMedicoRepository expedienteRepository;
    @Mock private VentaRepository ventaRepository;
    @Mock private NotificacionRepository notificacionRepository;
    @Mock private RecompensaService recompensaService;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private DatosPersonalesService servicio;

    private Usuario cliente;

    @BeforeEach
    void datos() {
        cliente = Usuario.builder().id(3L).email("cliente@petsalud.cl").password("$2a$hash").nombre("Camila")
                .apellido("Cliente").telefono("+56 9 1111 2222").direccion("Calle 1").rol(Rol.CLIENTE)
                .activo(true).consentimientoDatos(true).consentimientoMarketing(true).build();
    }

    @Test
    @DisplayName("PRIV-U01 La exportacion incluye perfil, mascotas, compras y puntos del titular")
    void exportarDatos() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(mascotaRepository.findByPropietarioId(3L)).thenReturn(List.of(Mascota.builder().id(1L).nombre("Firulais").build()));
        when(expedienteRepository.findByMascotaId(1L)).thenReturn(List.of());
        when(ventaRepository.findByUsuarioId(3L)).thenReturn(List.of());
        when(notificacionRepository.findByUsuarioId(3L)).thenReturn(List.of());
        when(recompensaService.totalPuntos(3L)).thenReturn(560);

        DatosPersonales datos = servicio.exportar(3L);

        assertThat(datos.email()).isEqualTo("cliente@petsalud.cl");
        assertThat(datos.mascotas()).extracting(DatosPersonales.MascotaDatos::nombre).containsExactly("Firulais");
        assertThat(datos.puntosAcumulados()).isEqualTo(560);
        assertThat(datos.consentimientoMarketing()).isTrue();
    }

    @Test
    @DisplayName("PRIV-U02 La supresion anonimiza contacto, invalida la contrasena y desactiva la cuenta")
    void suprimirCuenta() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$aleatorio");

        servicio.suprimirCuenta(3L);

        assertThat(cliente.getEmail()).isEqualTo("eliminado-3@anonimo.petsalud.cl");
        assertThat(cliente.getTelefono()).isNull();
        assertThat(cliente.getDireccion()).isNull();
        assertThat(cliente.getNombre()).isEqualTo("Titular");
        assertThat(cliente.getPassword()).isEqualTo("$2a$aleatorio");
        assertThat(cliente.getActivo()).isFalse();
        assertThat(cliente.getConsentimientoMarketing()).isFalse();
        verify(usuarioRepository).save(cliente);
    }

    @Test
    @DisplayName("PRIV-U03 Revocar el consentimiento comercial registra la fecha del cambio")
    void revocarConsentimiento() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(usuarioRepository.save(cliente)).thenReturn(cliente);

        Usuario actualizado = servicio.actualizarConsentimientoMarketing(3L, false);

        assertThat(actualizado.getConsentimientoMarketing()).isFalse();
        assertThat(actualizado.getFechaConsentimiento()).isNotNull();
    }

    @Test
    @DisplayName("PRIV-U04 Titular inexistente responde 404")
    void titularInexistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.exportar(99L)).isInstanceOf(RecursoNoEncontradoException.class);
    }
}
