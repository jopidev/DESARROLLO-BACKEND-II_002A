package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.MascotaController;
import com.petsalud.backendpetsalud.controller.NotificacionController;
import com.petsalud.backendpetsalud.controller.RecompensaController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.controller.VentaController;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Usuario (sin password) con enlaces a sus mascotas, compras, puntos y notificaciones. */
@Component
public class UsuarioModelAssembler implements RepresentationModelAssembler<Usuario, EntityModel<Usuario>> {

    private final AuthorizationService authz;

    public UsuarioModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Usuario> toModel(Usuario usuario) {
        Long id = usuario.getId();
        EntityModel<Usuario> modelo = EntityModel.of(usuario,
                linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(id)).withSelfRel());

        if (usuario.getRol() == Rol.CLIENTE) {
            modelo.add(linkTo(methodOn(MascotaController.class).listarMascotasPorPropietario(id)).withRel("mascotas"));
            modelo.add(linkTo(methodOn(VentaController.class).listarVentasPorUsuario(id)).withRel("ventas"));
            modelo.add(linkTo(methodOn(RecompensaController.class).listarRecompensasPorUsuario(id)).withRel("recompensas"));
        }
        modelo.add(linkTo(methodOn(NotificacionController.class).listarNotificacionesPorUsuario(id)).withRel("notificaciones"));
        modelo.add(linkTo(methodOn(UsuarioController.class).actualizarUsuario(id, null))
                .withRel("actualizar").withTitle("PUT - actualizar perfil"));
        if (authz.tieneRol(Rol.GERENTE)) {
            modelo.add(linkTo(methodOn(UsuarioController.class).listarUsuarios()).withRel("usuarios"));
            modelo.add(linkTo(methodOn(UsuarioController.class).eliminarUsuario(id))
                    .withRel("eliminar").withTitle("DELETE - eliminar usuario (solo GERENTE)"));
        }
        return modelo;
    }
}
