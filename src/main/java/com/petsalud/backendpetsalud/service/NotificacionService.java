package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Usuario;

import java.util.List;
import java.util.Optional;

public interface NotificacionService {
    Notificacion enviarNotificacion(Long usuarioId, Notificacion notificacion);
    Optional<Notificacion> obtenerNotificacionPorId(Long id);
    List<Notificacion> listarNotificacionesPorUsuario(Long usuarioId);
    List<Notificacion> listarNotificacionesNoLeidas(Long usuarioId);
    void marcarComoLeida(Long id);
    void eliminarNotificacion(Long id);

    /** Crea una notificacion para un usuario (usada por los procesos automaticos). */
    Notificacion notificar(Usuario usuario, String tipo, String mensaje);

    /**
     * Envia una campana (promocion, adopcion o evento) a todos los clientes activos
     * que aceptaron recibir comunicaciones comerciales.
     * @return cantidad de clientes notificados
     */
    int enviarCampana(String tipo, String mensaje);
}
