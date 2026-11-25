package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Notificaciones y recompensas")
class NotificacionYRecompensaServiceTest {

    @Mock
    private NotificacionRepository notificacionRepository;
    @Mock
    private RecompensaRepository recompensaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private NotificacionServiceImpl notificacionService;
    @InjectMocks
    private RecompensaServiceImpl recompensaService;

    private final Usuario usuario = Usuario.builder().id(1L).email("cliente@petsalud.cl").build();

    @Nested
    @DisplayName("Notificaciones")
    class Notificaciones {

        @Test
        @DisplayName("Envía una notificación no leída con fecha al usuario")
        void enviarNotificacion() {
            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
            when(notificacionRepository.save(any(Notificacion.class))).thenAnswer(inv -> inv.getArgument(0));

            Notificacion n = notificacionService.enviarNotificacion(1L,
                    Notificacion.builder().mensaje("Recordatorio de vacuna").tipo("Recordatorio").build());

            assertThat(n.getUsuario()).isSameAs(usuario);
            assertThat(n.getLeida()).isFalse();
            assertThat(n.getFecha()).isNotNull();
        }

        @Test
        @DisplayName("Error: usuario inexistente")
        void enviarNotificacion_usuarioNoExiste() {
            when(usuarioRepository.findById(9L)).thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class,
                    () -> notificacionService.enviarNotificacion(9L, new Notificacion()));
            verify(notificacionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Marca como leída y consulta no leídas")
        void marcarComoLeida() {
            Notificacion n = Notificacion.builder().id(5L).leida(false).build();
            when(notificacionRepository.findById(5L)).thenReturn(Optional.of(n));
            when(notificacionRepository.findByUsuarioId(1L)).thenReturn(List.of(n));
            when(notificacionRepository.findByLeidaFalseAndUsuarioId(1L)).thenReturn(List.of());

            notificacionService.marcarComoLeida(5L);

            assertThat(n.getLeida()).isTrue();
            verify(notificacionRepository).save(n);
            assertThat(notificacionService.obtenerNotificacionPorId(5L)).contains(n);
            assertThat(notificacionService.listarNotificacionesPorUsuario(1L)).hasSize(1);
            assertThat(notificacionService.listarNotificacionesNoLeidas(1L)).isEmpty();
            notificacionService.eliminarNotificacion(5L);
            verify(notificacionRepository).deleteById(5L);
        }
    }

    @Nested
    @DisplayName("Recompensas")
    class Recompensas {

        @Test
        @DisplayName("Agrega puntos al usuario con fecha de registro")
        void agregarRecompensa() {
            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
            when(recompensaRepository.save(any(Recompensa.class))).thenAnswer(inv -> inv.getArgument(0));

            Recompensa r = recompensaService.agregarRecompensa(1L,
                    Recompensa.builder().puntos(100).descripcion("Bienvenida").build());

            assertThat(r.getUsuario()).isSameAs(usuario);
            assertThat(r.getFecha()).isNotNull();
        }

        @Test
        @DisplayName("Error: usuario inexistente")
        void agregarRecompensa_usuarioNoExiste() {
            when(usuarioRepository.findById(9L)).thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class,
                    () -> recompensaService.agregarRecompensa(9L, new Recompensa()));
        }

        @Test
        @DisplayName("Consultas y eliminación")
        void consultas() {
            Recompensa r = Recompensa.builder().id(3L).puntos(50).build();
            when(recompensaRepository.findById(3L)).thenReturn(Optional.of(r));
            when(recompensaRepository.findByUsuarioId(1L)).thenReturn(List.of(r));

            assertThat(recompensaService.obtenerRecompensaPorId(3L)).contains(r);
            assertThat(recompensaService.listarRecompensasPorUsuario(1L)).hasSize(1);
            recompensaService.eliminarRecompensa(3L);
            verify(recompensaRepository).deleteById(3L);
        }
    }
}
