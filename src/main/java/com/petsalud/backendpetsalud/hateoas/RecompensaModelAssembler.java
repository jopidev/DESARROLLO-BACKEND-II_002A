package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.RecompensaController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.controller.VentaController;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Recompensa con enlaces al cliente, a su historial de puntos y a sus compras. */
@Component
public class RecompensaModelAssembler implements RepresentationModelAssembler<Recompensa, EntityModel<Recompensa>> {

    private final AuthorizationService authz;

    public RecompensaModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Recompensa> toModel(Recompensa recompensa) {
        EntityModel<Recompensa> modelo = EntityModel.of(recompensa,
                linkTo(methodOn(RecompensaController.class).obtenerRecompensaPorId(recompensa.getId())).withSelfRel());

        if (recompensa.getUsuario() != null) {
            Long usuarioId = recompensa.getUsuario().getId();
            modelo.add(linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(usuarioId)).withRel("cliente"));
            modelo.add(linkTo(methodOn(RecompensaController.class).listarRecompensasPorUsuario(usuarioId))
                    .withRel("recompensas-cliente"));
            modelo.add(linkTo(methodOn(VentaController.class).listarVentasPorUsuario(usuarioId)).withRel("ventas-cliente"));
        }
        if (authz.esStaff()) {
            modelo.add(linkTo(methodOn(RecompensaController.class).listarTodasLasRecompensas()).withRel("recompensas"));
        }
        if (authz.tieneRol(Rol.GERENTE)) {
            modelo.add(linkTo(methodOn(RecompensaController.class).eliminarRecompensa(recompensa.getId()))
                    .withRel("eliminar").withTitle("DELETE - eliminar recompensa (solo GERENTE)"));
        }
        return modelo;
    }
}
