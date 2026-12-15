package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.CitaController;
import com.petsalud.backendpetsalud.controller.ExpedienteMedicoController;
import com.petsalud.backendpetsalud.controller.MascotaController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Mascota con enlaces a su propietario, citas, expedientes y acciones disponibles. */
@Component
public class MascotaModelAssembler implements RepresentationModelAssembler<Mascota, EntityModel<Mascota>> {

    private final AuthorizationService authz;

    public MascotaModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Mascota> toModel(Mascota mascota) {
        Long id = mascota.getId();
        EntityModel<Mascota> modelo = EntityModel.of(mascota,
                linkTo(methodOn(MascotaController.class).obtenerMascotaPorId(id)).withSelfRel());

        if (mascota.getPropietario() != null) {
            Long propietarioId = mascota.getPropietario().getId();
            modelo.add(linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(propietarioId)).withRel("propietario"));
            modelo.add(linkTo(methodOn(MascotaController.class).listarMascotasPorPropietario(propietarioId))
                    .withRel("mascotas-propietario"));
        }
        modelo.add(linkTo(methodOn(CitaController.class).listarCitasPorMascota(id)).withRel("citas"));
        modelo.add(linkTo(methodOn(ExpedienteMedicoController.class).listarRegistrosPorMascota(id)).withRel("expedientes"));
        modelo.add(linkTo(methodOn(CitaController.class).agendarCita(id, null, null, null))
                .withRel("agendar-cita").withTitle("POST - agendar una cita para esta mascota"));
        modelo.add(linkTo(methodOn(MascotaController.class).actualizarMascota(id, null))
                .withRel("actualizar").withTitle("PUT - actualizar datos de la mascota"));
        if (authz.esStaff()) {
            modelo.add(linkTo(methodOn(MascotaController.class).eliminarMascota(id))
                    .withRel("eliminar").withTitle("DELETE - eliminar mascota (solo EMPLEADO/GERENTE)"));
            modelo.add(linkTo(methodOn(MascotaController.class).listarTodasLasMascotas()).withRel("mascotas"));
        }
        return modelo;
    }
}
