package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.exception.ConflictoNegocioException;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias del agendamiento: reglas de fecha, rol, reservas dobles y puntos por servicio. */
@ExtendWith(MockitoExtension.class)
class CitaServiceImplTest {

    @Mock private CitaRepository citaRepository;
    @Mock private MascotaRepository mascotaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private RecompensaService recompensaService;
    @InjectMocks private CitaServiceImpl servicio;

    private Usuario cliente;
    private Usuario veterinario;
    private Mascota firulais;
    private final LocalDateTime manana = LocalDateTime.now().plusDays(1).withNano(0);

    @BeforeEach
    void datos() {
        cliente = Usuario.builder().id(3L).rol(Rol.CLIENTE).build();
        veterinario = Usuario.builder().id(2L).rol(Rol.EMPLEADO).build();
        firulais = Mascota.builder().id(1L).nombre("Firulais").propietario(cliente).build();
    }

    @Test
    @DisplayName("CIT-U01 Agenda una cita futura en estado Agendada")
    void agendaCita() {
        when(mascotaRepository.findById(1L)).thenReturn(Optional.of(firulais));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
        when(citaRepository.existsByVeterinarioIdAndFechaHoraAndEstadoNot(2L, manana, "Cancelada")).thenReturn(false);
        when(citaRepository.save(any(Cita.class))).thenAnswer(i -> i.getArgument(0));

        Cita cita = servicio.agendarCita(1L, 2L, manana, "Control");

        assertThat(cita.getEstado()).isEqualTo("Agendada");
        assertThat(cita.getRecordatorioEnviado()).isFalse();
    }

    @Test
    @DisplayName("CIT-U02 Reserva doble: el veterinario ya tiene una cita a esa hora (409)")
    void reservaDoble() {
        when(mascotaRepository.findById(1L)).thenReturn(Optional.of(firulais));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
        when(citaRepository.existsByVeterinarioIdAndFechaHoraAndEstadoNot(2L, manana, "Cancelada")).thenReturn(true);

        assertThatThrownBy(() -> servicio.agendarCita(1L, 2L, manana, "Control"))
                .isInstanceOf(ConflictoNegocioException.class);
        verify(citaRepository, never()).save(any());
    }

    @Test
    @DisplayName("CIT-U03 Fecha pasada o usuario que no es veterinario: se rechaza")
    void validaciones() {
        when(mascotaRepository.findById(1L)).thenReturn(Optional.of(firulais));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
        assertThatThrownBy(() -> servicio.agendarCita(1L, 2L, LocalDateTime.now().minusDays(1), "x"))
                .hasMessageContaining("futura");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        assertThatThrownBy(() -> servicio.agendarCita(1L, 3L, manana, "x"))
                .hasMessageContaining("no es un veterinario");
    }

    @Test
    @DisplayName("CIT-U04 Completar una cita otorga 50 puntos al dueno de la mascota")
    void completarOtorgaPuntos() {
        Cita cita = Cita.builder().id(5L).estado("Confirmada").mascota(firulais).build();
        when(citaRepository.findById(5L)).thenReturn(Optional.of(cita));
        when(citaRepository.save(cita)).thenReturn(cita);

        servicio.actualizarEstadoCita(5L, "Completada");

        assertThat(cita.getEstado()).isEqualTo("Completada");
        verify(recompensaService).otorgarPuntos(eq(cliente), eq(CitaServiceImpl.PUNTOS_POR_SERVICIO), anyString());
    }

    @Test
    @DisplayName("CIT-U05 Una cita completada o cancelada ya no cambia de estado")
    void estadoFinal() {
        Cita cita = Cita.builder().id(5L).estado("Cancelada").mascota(firulais).build();
        when(citaRepository.findById(5L)).thenReturn(Optional.of(cita));

        assertThatThrownBy(() -> servicio.actualizarEstadoCita(5L, "Confirmada"))
                .isInstanceOf(ConflictoNegocioException.class);
        verify(recompensaService, never()).otorgarPuntos(any(), anyInt(), anyString());
    }

    @Test
    @DisplayName("CIT-U06 Estado desconocido o rango de fechas invertido se rechazan")
    void entradasInvalidas() {
        assertThatThrownBy(() -> servicio.actualizarEstadoCita(5L, "Borrada"))
                .hasMessageContaining("Estado no permitido");
        assertThatThrownBy(() -> servicio.listarCitasEntreFechas(manana, manana.minusDays(2)))
                .hasMessageContaining("posterior");
    }
}
