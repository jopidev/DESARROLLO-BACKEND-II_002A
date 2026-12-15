package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.NotificacionController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Notificacion con enlace "marcar-leida" solo cuando aun no ha sido leida (enlace dependiente del estado). */
@Component
public class NotificacionModelAssembler implements RepresentationModelAssembler<Notificacion, EntityModel<Notificacion>> {

    private final AuthorizationService authz;

    public NotificacionModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Notificacion> toModel(Notificacion notificacion) {
        Long id = notificacion.getId();
        EntityModel<Notificacion> modelo = EntityModel.of(notificacion,
                linkTo(methodOn(NotificacionController.class).obtenerNotificacionPorId(id)).withSelfRel());

        if (notificacion.getUsuario() != null) {
            Long usuarioId = notificacion.getUsuario().getId();
            modelo.add(linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(usuarioId)).withRel("destinatario"));
            modelo.add(linkTo(methodOn(NotificacionController.class).listarNotificacionesPorUsuario(usuarioId))
                    .withRel("notificaciones-usuario"));
            modelo.add(linkTo(methodOn(NotificacionController.class).listarNotificacionesNoLeidas(usuarioId))
                    .withRel("no-leidas"));
        }
        if (!Boolean.TRUE.equals(notificacion.getLeida())) {
            modelo.add(linkTo(methodOn(NotificacionController.class).marcarComoLeida(id))
                    .withRel("marcar-leida").withTitle("PUT - marcar como leida"));
        }
        if (authz.esStaff()) {
            modelo.add(linkTo(methodOn(NotificacionController.class).eliminarNotificacion(id))
                    .withRel("eliminar").withTitle("DELETE - eliminar notificacion (EMPLEADO/GERENTE)"));
        }
        return modelo;
    }
}
