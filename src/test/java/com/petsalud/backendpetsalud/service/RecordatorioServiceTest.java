package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.dto.ResumenRecordatorios;
import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.TipoRegistroClinico;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de los recordatorios automaticos, con un reloj fijo (20-12-2026 08:00, Chile). */
@ExtendWith(MockitoExtension.class)
class RecordatorioServiceTest {

    private static final ZoneId CHILE = ZoneId.of("America/Santiago");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 20, 8, 0);

    @Mock private CitaRepository citaRepository;
    @Mock private ExpedienteMedicoRepository expedienteRepository;
    @Mock private NotificacionService notificacionService;

    private RecordatorioService servicio;
    private Usuario dueno;
    private Mascota luna;

    @BeforeEach
    void datos() {
        Clock reloj = Clock.fixed(AHORA.atZone(CHILE).toInstant(), CHILE);
        servicio = new RecordatorioService(citaRepository, expedienteRepository, notificacionService, reloj);
        dueno = Usuario.builder().id(4L).nombre("Carlos").build();
        luna = Mascota.builder().id(2L).nombre("Luna").propietario(dueno).build();
    }

    @Test
    @DisplayName("REC-U01 Notifica la cita de las proximas 48 h y la marca para no repetir el aviso")
    void recordatorioDeCita() {
        Cita cita = Cita.builder().id(1L).mascota(luna).estado("Confirmada").motivo("Bano")
                .fechaHora(AHORA.plusHours(25)).recordatorioEnviado(false).build();
        when(citaRepository.findByFechaHoraBetween(AHORA, AHORA.plusHours(48))).thenReturn(List.of(cita));
        when(expedienteRepository.findByProximoControlBetween(any(), any())).thenReturn(List.of());

        ResumenRecordatorios resumen = servicio.generarRecordatorios();

        assertThat(resumen.citas()).isEqualTo(1);
        assertThat(cita.getRecordatorioEnviado()).isTrue();
        verify(notificacionService).notificar(eq(dueno), eq("Recordatorio"), contains("Luna tiene cita el 21-12-2026 09:00"));
    }

    @Test
    @DisplayName("REC-U02 No notifica citas canceladas ni las que ya tuvieron recordatorio")
    void ignoraCanceladasYEnviadas() {
        Cita cancelada = Cita.builder().id(1L).mascota(luna).estado("Cancelada").fechaHora(AHORA.plusHours(5)).build();
        Cita yaAvisada = Cita.builder().id(2L).mascota(luna).estado("Agendada").fechaHora(AHORA.plusHours(6))
                .recordatorioEnviado(true).build();
        when(citaRepository.findByFechaHoraBetween(any(), any())).thenReturn(List.of(cancelada, yaAvisada));
        when(expedienteRepository.findByProximoControlBetween(any(), any())).thenReturn(List.of());

        assertThat(servicio.generarRecordatorios().total()).isZero();
        verify(notificacionService, never()).notificar(any(), anyString(), anyString());
    }

    @Test
    @DisplayName("REC-U03 Notifica vacunas/desparasitaciones de los proximos 7 dias")
    void recordatorioDeControl() {
        ExpedienteMedico registro = ExpedienteMedico.builder().id(9L).mascota(luna)
                .tipo(TipoRegistroClinico.DESPARASITACION).proximoControl(LocalDate.of(2026, 12, 23))
                .recordatorioEnviado(false).build();
        when(citaRepository.findByFechaHoraBetween(any(), any())).thenReturn(List.of());
        when(expedienteRepository.findByProximoControlBetween(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 27)))
                .thenReturn(List.of(registro));

        ResumenRecordatorios resumen = servicio.generarRecordatorios();

        assertThat(resumen.controles()).isEqualTo(1);
        assertThat(registro.getRecordatorioEnviado()).isTrue();
        verify(notificacionService).notificar(eq(dueno), eq("Recordatorio"),
                contains("desparasitacion programado para el 23-12-2026"));
    }

    @Test
    @DisplayName("REC-U04 El resumen registra la hora de ejecucion segun el reloj")
    void horaDeEjecucion() {
        when(citaRepository.findByFechaHoraBetween(any(), any())).thenReturn(List.of());
        when(expedienteRepository.findByProximoControlBetween(any(), any())).thenReturn(List.of());
        assertThat(servicio.generarRecordatorios().ejecutado()).isEqualTo(AHORA);
    }
}
