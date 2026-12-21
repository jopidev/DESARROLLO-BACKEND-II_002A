package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de campanas (con consentimiento) y del programa de puntos. */
@ExtendWith(MockitoExtension.class)
class NotificacionYRecompensaServiceTest {

    @Mock private NotificacionRepository notificacionRepository;
    @Mock private RecompensaRepository recompensaRepository;
    @Mock private UsuarioRepository usuarioRepository;

    @Test
    @DisplayName("NOT-U01 La campana solo llega a clientes activos con consentimiento comercial")
    void campanaConConsentimiento() {
        NotificacionServiceImpl servicio = new NotificacionServiceImpl(notificacionRepository, usuarioRepository);
        Usuario a = Usuario.builder().id(3L).rol(Rol.CLIENTE).build();
        Usuario b = Usuario.builder().id(6L).rol(Rol.CLIENTE).build();
        when(usuarioRepository.findByRolAndActivoTrueAndConsentimientoMarketingTrue(Rol.CLIENTE)).thenReturn(List.of(a, b));

        int enviados = servicio.enviarCampana("Adopcion", "Jornada de adopcion el sabado");

        assertThat(enviados).isEqualTo(2);
        ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificacionRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(n -> {
            assertThat(n.getTipo()).isEqualTo("Adopcion");
            assertThat(n.getLeida()).isFalse();
        });
    }

    @Test
    @DisplayName("REW-U01 Otorga puntos positivos y suma el total del cliente; 0 puntos no crea registro")
    void puntos() {
        RecompensaServiceImpl servicio = new RecompensaServiceImpl(recompensaRepository, usuarioRepository);
        Usuario cliente = Usuario.builder().id(3L).build();
        when(recompensaRepository.save(any(Recompensa.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.otorgarPuntos(cliente, 120, "compra")).isPresent();
        assertThat(servicio.otorgarPuntos(cliente, 0, "compra")).isEmpty();
        verify(recompensaRepository, times(1)).save(any());

        when(recompensaRepository.findByUsuarioId(3L)).thenReturn(List.of(
                Recompensa.builder().puntos(560).build(), Recompensa.builder().puntos(50).build()));
        assertThat(servicio.totalPuntos(3L)).isEqualTo(610);
    }

    @Test
    @DisplayName("REW-U02 Sin usuario no se otorgan puntos")
    void sinUsuario() {
        RecompensaServiceImpl servicio = new RecompensaServiceImpl(recompensaRepository, usuarioRepository);
        assertThat(servicio.otorgarPuntos(null, 100, "x")).isEmpty();
        verify(recompensaRepository, never()).save(any());
    }
}
