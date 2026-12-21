package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.dto.ResumenRecordatorios;
import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;

/**
 * Recordatorios automaticos de controles medicos, vacunas, desparasitaciones y citas.
 * Se ejecuta a diario (ver TareasProgramadas) y tambien puede lanzarse manualmente.
 * Cada recordatorio se envia una sola vez (marca recordatorioEnviado).
 */
@Service
public class RecordatorioService {

    private static final Logger log = LoggerFactory.getLogger(RecordatorioService.class);
    static final int HORAS_ANTICIPACION_CITA = 48;
    static final int DIAS_ANTICIPACION_CONTROL = 7;
    private static final Set<String> ESTADOS_VIGENTES = Set.of(CitaServiceImpl.AGENDADA, CitaServiceImpl.CONFIRMADA);
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final CitaRepository citaRepository;
    private final ExpedienteMedicoRepository expedienteRepository;
    private final NotificacionService notificacionService;
    private final Clock reloj;

    public RecordatorioService(CitaRepository citaRepository, ExpedienteMedicoRepository expedienteRepository,
                               NotificacionService notificacionService, Clock reloj) {
        this.citaRepository = citaRepository;
        this.expedienteRepository = expedienteRepository;
        this.notificacionService = notificacionService;
        this.reloj = reloj;
    }

    @Transactional
    public ResumenRecordatorios generarRecordatorios() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        int citas = recordarCitas(ahora);
        int controles = recordarControles(ahora.toLocalDate());
        ResumenRecordatorios resumen = new ResumenRecordatorios(ahora, citas, controles);
        log.info("Recordatorios enviados: citas={} controles={}", citas, controles);
        return resumen;
    }

    private int recordarCitas(LocalDateTime ahora) {
        int enviados = 0;
        for (Cita cita : citaRepository.findByFechaHoraBetween(ahora, ahora.plusHours(HORAS_ANTICIPACION_CITA))) {
            Usuario dueno = cita.getMascota() == null ? null : cita.getMascota().getPropietario();
            if (dueno == null || !ESTADOS_VIGENTES.contains(cita.getEstado())
                    || Boolean.TRUE.equals(cita.getRecordatorioEnviado())) {
                continue;
            }
            notificacionService.notificar(dueno, "Recordatorio",
                    "Recordatorio: " + cita.getMascota().getNombre() + " tiene cita el "
                            + cita.getFechaHora().format(FECHA_HORA) + " (" + cita.getMotivo() + ")");
            cita.setRecordatorioEnviado(true);
            citaRepository.save(cita);
            enviados++;
        }
        return enviados;
    }

    private int recordarControles(LocalDate hoy) {
        int enviados = 0;
        for (ExpedienteMedico registro : expedienteRepository.findByProximoControlBetween(hoy,
                hoy.plusDays(DIAS_ANTICIPACION_CONTROL))) {
            Usuario dueno = registro.getMascota() == null ? null : registro.getMascota().getPropietario();
            if (dueno == null || Boolean.TRUE.equals(registro.getRecordatorioEnviado())) {
                continue;
            }
            String tipo = registro.getTipo() == null ? "control" : registro.getTipo().name().toLowerCase();
            notificacionService.notificar(dueno, "Recordatorio",
                    "Recordatorio: " + registro.getMascota().getNombre() + " tiene " + tipo
                            + " programado para el " + registro.getProximoControl().format(FECHA));
            registro.setRecordatorioEnviado(true);
            expedienteRepository.save(registro);
            enviados++;
        }
        return enviados;
    }
}
