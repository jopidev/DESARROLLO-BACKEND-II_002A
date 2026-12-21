package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.exception.ConflictoNegocioException;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class CitaServiceImpl implements CitaService {

    public static final String AGENDADA = "Agendada";
    public static final String CONFIRMADA = "Confirmada";
    public static final String CANCELADA = "Cancelada";
    public static final String COMPLETADA = "Completada";
    static final Set<String> ESTADOS = Set.of(AGENDADA, CONFIRMADA, CANCELADA, COMPLETADA);

    /** Puntos de fidelizacion por cada atencion veterinaria completada. */
    static final int PUNTOS_POR_SERVICIO = 50;

    private final CitaRepository citaRepository;
    private final MascotaRepository mascotaRepository;
    private final UsuarioRepository usuarioRepository;
    private final RecompensaService recompensaService;

    public CitaServiceImpl(CitaRepository citaRepository, MascotaRepository mascotaRepository,
                           UsuarioRepository usuarioRepository, RecompensaService recompensaService) {
        this.citaRepository = citaRepository;
        this.mascotaRepository = mascotaRepository;
        this.usuarioRepository = usuarioRepository;
        this.recompensaService = recompensaService;
    }

    @Override
    @Transactional
    public Cita agendarCita(Long mascotaId, Long veterinarioId, LocalDateTime fechaHora, String motivo) {
        Mascota mascota = mascotaRepository.findById(mascotaId)
                .orElseThrow(() -> new IllegalArgumentException("Mascota no encontrada"));
        Usuario veterinario = usuarioRepository.findById(veterinarioId)
                .orElseThrow(() -> new IllegalArgumentException("Veterinario no encontrado"));
        if (veterinario.getRol() != Rol.EMPLEADO) {
            throw new IllegalArgumentException("El usuario indicado no es un veterinario/empleado");
        }
        if (fechaHora.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("La fecha de la cita debe ser futura");
        }
        // Integridad de reservas: un veterinario no puede tener dos citas vigentes a la misma hora
        if (citaRepository.existsByVeterinarioIdAndFechaHoraAndEstadoNot(veterinarioId, fechaHora, CANCELADA)) {
            throw new ConflictoNegocioException("El veterinario ya tiene una cita agendada en ese horario");
        }
        return citaRepository.save(Cita.builder()
                .mascota(mascota)
                .veterinario(veterinario)
                .fechaHora(fechaHora)
                .motivo(motivo)
                .estado(AGENDADA)
                .recordatorioEnviado(false)
                .build());
    }

    @Override
    public Optional<Cita> obtenerCitaPorId(Long id) {
        return citaRepository.findById(id);
    }

    @Override
    @Transactional
    public Cita actualizarEstadoCita(Long id, String nuevoEstado) {
        if (!ESTADOS.contains(nuevoEstado)) {
            throw new IllegalArgumentException("Estado no permitido: " + nuevoEstado);
        }
        Cita cita = citaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Cita no encontrada"));
        if (COMPLETADA.equals(cita.getEstado()) || CANCELADA.equals(cita.getEstado())) {
            throw new ConflictoNegocioException("La cita ya esta " + cita.getEstado().toLowerCase()
                    + " y no puede cambiar de estado");
        }
        cita.setEstado(nuevoEstado);
        Cita guardada = citaRepository.save(cita);
        // Fidelizacion: los servicios veterinarios completados tambien suman puntos
        if (COMPLETADA.equals(nuevoEstado) && cita.getMascota() != null) {
            recompensaService.otorgarPuntos(cita.getMascota().getPropietario(), PUNTOS_POR_SERVICIO,
                    "Puntos por atencion veterinaria (cita #" + cita.getId() + ")");
        }
        return guardada;
    }

    @Override
    public void cancelarCita(Long id) {
        citaRepository.deleteById(id);
    }

    @Override
    public List<Cita> listarCitasPorMascota(Long mascotaId) {
        return citaRepository.findByMascotaId(mascotaId);
    }

    @Override
    public List<Cita> listarCitasPorVeterinario(Long veterinarioId) {
        return citaRepository.findByVeterinarioId(veterinarioId);
    }

    @Override
    public List<Cita> listarCitasEntreFechas(LocalDateTime inicio, LocalDateTime fin) {
        if (fin.isBefore(inicio)) {
            throw new IllegalArgumentException("La fecha de fin debe ser posterior a la de inicio");
        }
        return citaRepository.findByFechaHoraBetween(inicio, fin);
    }

    @Override
    public List<Cita> listarTodasLasCitas() {
        return citaRepository.findAll();
    }
}
