package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.CitaController;
import com.petsalud.backendpetsalud.controller.ExpedienteMedicoController;
import com.petsalud.backendpetsalud.controller.MascotaController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Expediente medico con enlaces a la mascota, su historial completo, sus citas y el veterinario. */
@Component
public class ExpedienteModelAssembler implements RepresentationModelAssembler<ExpedienteMedico, EntityModel<ExpedienteMedico>> {

    private final AuthorizationService authz;

    public ExpedienteModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<ExpedienteMedico> toModel(ExpedienteMedico expediente) {
        EntityModel<ExpedienteMedico> modelo = EntityModel.of(expediente,
                linkTo(methodOn(ExpedienteMedicoController.class).obtenerRegistroPorId(expediente.getId())).withSelfRel());

        if (expediente.getMascota() != null) {
            Long mascotaId = expediente.getMascota().getId();
            modelo.add(linkTo(methodOn(MascotaController.class).obtenerMascotaPorId(mascotaId)).withRel("mascota"));
            modelo.add(linkTo(methodOn(ExpedienteMedicoController.class).listarRegistrosPorMascota(mascotaId))
                    .withRel("historial").withTitle("Todos los registros clinicos de la mascota"));
            modelo.add(linkTo(methodOn(CitaController.class).listarCitasPorMascota(mascotaId)).withRel("citas"));
        }
        if (expediente.getVeterinario() != null) {
            modelo.add(linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(expediente.getVeterinario().getId()))
                    .withRel("veterinario"));
        }
        if (authz.esStaff()) {
            modelo.add(linkTo(methodOn(ExpedienteMedicoController.class).listarTodosLosRegistros()).withRel("expedientes"));
        }
        if (authz.tieneRol(Rol.GERENTE)) {
            modelo.add(linkTo(methodOn(ExpedienteMedicoController.class).eliminarRegistro(expediente.getId()))
                    .withRel("eliminar").withTitle("DELETE - eliminar registro (solo GERENTE)"));
        }
        return modelo;
    }
}
