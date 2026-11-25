package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Cita - programación, estados y relación con usuarios")
class CitaServiceImplTest {

    @Mock
    private CitaRepository citaRepository;
    @Mock
    private MascotaRepository mascotaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private CitaServiceImpl citaService;

    private Usuario cliente;
    private Usuario veterinario;
    private Mascota mascota;
    private LocalDateTime fechaFutura;

    @BeforeEach
    void setUp() {
        cliente = Usuario.builder().id(1L).email("cliente@petsalud.cl").rol(Rol.CLIENTE).build();
        veterinario = Usuario.builder().id(2L).email("vet@petsalud.cl").rol(Rol.VETERINARIO).build();
        mascota = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").propietario(cliente).build();
        fechaFutura = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0);
    }

    private Cita citaEnEstado(String estado) {
        return Cita.builder().id(100L).mascota(mascota).veterinario(veterinario)
                .fechaHora(fechaFutura).motivo("Control").estado(estado).build();
    }

    @Nested
    @DisplayName("Programación de citas")
    class Programacion {

        @Test
        @DisplayName("Agenda una cita válida con estado inicial 'Agendada' y la vincula a mascota y veterinario")
        void agendarCita_exitoso() {
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita cita = citaService.agendarCita(10L, 2L, fechaFutura, "Vacunación");

            assertThat(cita.getEstado()).isEqualTo("Agendada");
            assertThat(cita.getMascota()).isSameAs(mascota);
            assertThat(cita.getVeterinario()).isSameAs(veterinario);
            assertThat(cita.getMascota().getPropietario()).isSameAs(cliente);
            assertThat(cita.getFechaHora()).isEqualTo(fechaFutura);
            assertThat(cita.getMotivo()).isEqualTo("Vacunación");
            verify(citaRepository).save(any(Cita.class));
        }

        @Test
        @DisplayName("Error: la mascota no existe")
        void agendarCita_mascotaNoExiste() {
            when(mascotaRepository.findById(99L)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(99L, 2L, fechaFutura, "Control"));

            assertThat(ex.getMessage()).contains("Mascota no encontrada");
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Error: el veterinario no existe")
        void agendarCita_veterinarioNoExiste() {
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 99L, fechaFutura, "Control"));

            assertThat(ex.getMessage()).contains("Veterinario no encontrado");
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Error: el usuario asignado no tiene rol VETERINARIO")
        void agendarCita_usuarioNoEsVeterinario() {
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 1L, fechaFutura, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Caso límite: no se puede agendar en una fecha pasada")
        void agendarCita_fechaPasada() {
            LocalDateTime ayer = LocalDateTime.now().minusDays(1);

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 2L, ayer, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Caso límite: la fecha de la cita es obligatoria")
        void agendarCita_fechaNula() {
            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 2L, null, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Control de horarios: rechaza una cita que se cruza con otra del mismo veterinario")
        void agendarCita_horarioOcupado() {
            Cita existente = citaEnEstado("Agendada");
            existente.setFechaHora(fechaFutura.plusMinutes(15));
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(existente));

            assertThrows(IllegalStateException.class,
                    () -> citaService.agendarCita(10L, 2L, fechaFutura, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Control de horarios: una cita cancelada libera el horario")
        void agendarCita_horarioLiberadoPorCancelacion() {
            Cita cancelada = citaEnEstado("Cancelada");
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(cancelada));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita cita = citaService.agendarCita(10L, 2L, fechaFutura, "Control");

            assertThat(cita.getEstado()).isEqualTo("Agendada");
        }
    }

    @Nested
    @DisplayName("Cambio de estados")
    class Estados {

        @ParameterizedTest(name = "Agendada -> {0}")
        @ValueSource(strings = {"Completada", "Cancelada"})
        @DisplayName("Transiciones válidas desde 'Agendada'")
        void actualizarEstado_transicionValida(String nuevoEstado) {
            when(citaRepository.findById(100L)).thenReturn(Optional.of(citaEnEstado("Agendada")));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita actualizada = citaService.actualizarEstadoCita(100L, nuevoEstado);

            assertThat(actualizada.getEstado()).isEqualTo(nuevoEstado);
        }

        @ParameterizedTest(name = "Estado inválido: \"{0}\"")
        @ValueSource(strings = {"Perdida", "", "   ", "EnCurso"})
        @DisplayName("Error: rechaza estados que no existen en el dominio")
        void actualizarEstado_estadoInvalido(String estadoInvalido) {
            when(citaRepository.findById(100L)).thenReturn(Optional.of(citaEnEstado("Agendada")));

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.actualizarEstadoCita(100L, estadoInvalido));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Error: una cita cancelada no puede pasar a 'Completada'")
        void actualizarEstado_canceladaACompletada() {
            when(citaRepository.findById(100L)).thenReturn(Optional.of(citaEnEstado("Cancelada")));

            assertThrows(IllegalStateException.class,
                    () -> citaService.actualizarEstadoCita(100L, "Completada"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Error: una cita completada no puede volver a 'Agendada'")
        void actualizarEstado_completadaAAgendada() {
            when(citaRepository.findById(100L)).thenReturn(Optional.of(citaEnEstado("Completada")));

            assertThrows(IllegalStateException.class,
                    () -> citaService.actualizarEstadoCita(100L, "Agendada"));
        }

        @Test
        @DisplayName("Error: actualizar una cita inexistente")
        void actualizarEstado_citaNoExiste() {
            when(citaRepository.findById(404L)).thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.actualizarEstadoCita(404L, "Completada"));
        }

        @Test
        @DisplayName("Cancelar conserva la cita con estado 'Cancelada' (no la borra del historial)")
        void cancelarCita_cambiaEstado() {
            when(citaRepository.findById(100L)).thenReturn(Optional.of(citaEnEstado("Agendada")));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            citaService.cancelarCita(100L);

            ArgumentCaptor<Cita> captor = ArgumentCaptor.forClass(Cita.class);
            verify(citaRepository).save(captor.capture());
            assertThat(captor.getValue().getEstado()).isEqualTo("Cancelada");
            verify(citaRepository, never()).deleteById(any());
        }

        @Test
        @DisplayName("Error: cancelar una cita inexistente")
        void cancelarCita_noExiste() {
            when(citaRepository.findById(404L)).thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class, () -> citaService.cancelarCita(404L));
        }
    }

    @Nested
    @DisplayName("Consultas")
    class Consultas {

        @Test
        @DisplayName("Obtiene una cita existente por id")
        void obtenerCitaPorId_existe() {
            when(citaRepository.findById(100L)).thenReturn(Optional.of(citaEnEstado("Agendada")));

            assertThat(citaService.obtenerCitaPorId(100L)).isPresent();
        }

        @Test
        @DisplayName("Devuelve vacío si la cita no existe")
        void obtenerCitaPorId_noExiste() {
            when(citaRepository.findById(404L)).thenReturn(Optional.empty());

            assertThat(citaService.obtenerCitaPorId(404L)).isEmpty();
        }

        @Test
        @DisplayName("Lista citas por mascota")
        void listarPorMascota() {
            when(citaRepository.findByMascotaId(10L)).thenReturn(List.of(citaEnEstado("Agendada")));

            assertThat(citaService.listarCitasPorMascota(10L)).hasSize(1)
                    .allMatch(c -> c.getMascota().getId().equals(10L));
        }

        @Test
        @DisplayName("Lista citas por veterinario")
        void listarPorVeterinario() {
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(citaEnEstado("Agendada")));

            assertThat(citaService.listarCitasPorVeterinario(2L)).hasSize(1)
                    .allMatch(c -> c.getVeterinario().getRol() == Rol.VETERINARIO);
        }

        @Test
        @DisplayName("Lista citas entre fechas")
        void listarEntreFechas() {
            LocalDateTime inicio = fechaFutura.minusDays(1);
            LocalDateTime fin = fechaFutura.plusDays(1);
            when(citaRepository.findByFechaHoraBetween(inicio, fin)).thenReturn(List.of(citaEnEstado("Agendada")));

            assertThat(citaService.listarCitasEntreFechas(inicio, fin)).hasSize(1);
        }

        @Test
        @DisplayName("Caso límite: rango de fechas invertido")
        void listarEntreFechas_rangoInvertido() {
            assertThrows(IllegalArgumentException.class,
                    () -> citaService.listarCitasEntreFechas(fechaFutura.plusDays(1), fechaFutura));
        }
    }
}
