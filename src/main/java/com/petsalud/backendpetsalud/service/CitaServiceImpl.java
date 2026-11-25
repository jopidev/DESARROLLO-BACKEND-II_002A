package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class CitaServiceImpl implements CitaService {

    public static final String AGENDADA = "Agendada";
    public static final String COMPLETADA = "Completada";
    public static final String CANCELADA = "Cancelada";

    /** Duración estándar de una atención, usada para detectar choques de horario. */
    static final long DURACION_CITA_MINUTOS = 30;

    /** Transiciones de estado permitidas: los estados finales no pueden cambiar. */
    private static final Map<String, Set<String>> TRANSICIONES = Map.of(
            AGENDADA, Set.of(COMPLETADA, CANCELADA),
            COMPLETADA, Set.of(),
            CANCELADA, Set.of()
    );

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Override
    public Cita agendarCita(Long mascotaId, Long veterinarioId, LocalDateTime fechaHora, String motivo) {
        if (fechaHora == null) {
            throw new IllegalArgumentException("La fecha y hora de la cita es obligatoria");
        }
        if (fechaHora.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("No se puede agendar una cita en una fecha pasada");
        }

        Mascota mascota = mascotaRepository.findById(mascotaId)
                .orElseThrow(() -> new IllegalArgumentException("Mascota no encontrada"));

        Usuario veterinario = usuarioRepository.findById(veterinarioId)
                .orElseThrow(() -> new IllegalArgumentException("Veterinario no encontrado"));

        if (veterinario.getRol() != Rol.VETERINARIO) {
            throw new IllegalArgumentException("El usuario asignado no es veterinario");
        }

        boolean horarioOcupado = citaRepository.findByVeterinarioId(veterinarioId).stream()
                .filter(c -> !CANCELADA.equals(c.getEstado()) && c.getFechaHora() != null)
                .anyMatch(c -> Math.abs(Duration.between(c.getFechaHora(), fechaHora).toMinutes()) < DURACION_CITA_MINUTOS);
        if (horarioOcupado) {
            throw new IllegalStateException("El veterinario ya tiene una cita en ese horario");
        }

        Cita cita = Cita.builder()
                .mascota(mascota)
                .veterinario(veterinario)
                .fechaHora(fechaHora)
                .motivo(motivo)
                .estado(AGENDADA)
                .build();

        return citaRepository.save(cita);
    }

    @Override
    public Optional<Cita> obtenerCitaPorId(Long id) {
        return citaRepository.findById(id);
    }

    @Override
    public Cita actualizarEstadoCita(Long id, String nuevoEstado) {
        Cita cita = citaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Cita no encontrada"));

        String estadoNormalizado = normalizarEstado(nuevoEstado);
        String estadoActual = cita.getEstado() == null ? AGENDADA : cita.getEstado();
        Set<String> permitidos = TRANSICIONES.getOrDefault(estadoActual, Set.of());
        if (!permitidos.contains(estadoNormalizado)) {
            throw new IllegalStateException("Transición no permitida: " + estadoActual + " -> " + estadoNormalizado);
        }

        cita.setEstado(estadoNormalizado);
        return citaRepository.save(cita);
    }

    @Override
    public void cancelarCita(Long id) {
        // Se conserva la cita en el historial con estado "Cancelada" en vez de borrarla
        actualizarEstadoCita(id, CANCELADA);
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
        if (inicio == null || fin == null || inicio.isAfter(fin)) {
            throw new IllegalArgumentException("Rango de fechas inválido");
        }
        return citaRepository.findByFechaHoraBetween(inicio, fin);
    }

    private String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            throw new IllegalArgumentException("El estado es obligatorio");
        }
        return TRANSICIONES.keySet().stream()
                .filter(e -> e.equalsIgnoreCase(estado.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estado de cita inválido: " + estado));
    }
}
