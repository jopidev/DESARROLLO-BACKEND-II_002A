package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Usuario;

import java.util.List;
import java.util.Optional;

public interface RecompensaService {
    Recompensa agregarRecompensa(Long usuarioId, Recompensa recompensa);
    Optional<Recompensa> obtenerRecompensaPorId(Long id);
    List<Recompensa> listarRecompensasPorUsuario(Long usuarioId);
    void eliminarRecompensa(Long id);
    List<Recompensa> listarTodasLasRecompensas();

    /**
     * Otorga puntos de fidelizacion de forma automatica (compras y servicios).
     * @return la recompensa creada, o vacio si los puntos son 0
     */
    Optional<Recompensa> otorgarPuntos(Usuario usuario, int puntos, String descripcion);

    /** Total de puntos acumulados por un usuario. */
    int totalPuntos(Long usuarioId);
}
