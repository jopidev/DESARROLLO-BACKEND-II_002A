package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.CitaController;
import com.petsalud.backendpetsalud.controller.ExpedienteMedicoController;
import com.petsalud.backendpetsalud.controller.MascotaController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Convierte una Cita en un recurso HAL con enlaces a su mascota, expedientes, veterinario
 * y a las acciones permitidas segun el estado de la cita y el rol del usuario.
 */
@Component
public class CitaModelAssembler implements RepresentationModelAssembler<Cita, EntityModel<Cita>> {

    private final AuthorizationService authz;

    public CitaModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Cita> toModel(Cita cita) {
        EntityModel<Cita> modelo = EntityModel.of(cita,
                linkTo(methodOn(CitaController.class).obtenerCitaPorId(cita.getId())).withSelfRel());

        if (cita.getMascota() != null) {
            Long mascotaId = cita.getMascota().getId();
            modelo.add(linkTo(methodOn(MascotaController.class).obtenerMascotaPorId(mascotaId)).withRel("mascota"));
            modelo.add(linkTo(methodOn(ExpedienteMedicoController.class).listarRegistrosPorMascota(mascotaId))
                    .withRel("expedientes").withTitle("Historial clinico de la mascota"));
            modelo.add(linkTo(methodOn(CitaController.class).listarCitasPorMascota(mascotaId)).withRel("citas-mascota"));
        }
        if (cita.getVeterinario() != null) {
            modelo.add(linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(cita.getVeterinario().getId()))
                    .withRel("veterinario"));
        }
        // Enlaces de accion dinamicos: dependen del estado de la cita y del rol
        if (estaVigente(cita)) {
            modelo.add(linkTo(methodOn(CitaController.class).cancelarCita(cita.getId()))
                    .withRel("cancelar").withTitle("DELETE - cancelar la cita"));
        }
        if (authz.esStaff()) {
            if (estaVigente(cita)) {
                modelo.add(linkTo(methodOn(CitaController.class).actualizarEstadoCita(cita.getId(), null))
                        .withRel("actualizar-estado").withTitle("PUT - cambiar estado (solo EMPLEADO/GERENTE)"));
            }
            modelo.add(linkTo(methodOn(CitaController.class).listarTodasLasCitas()).withRel("citas"));
        }
        return modelo;
    }

    private boolean estaVigente(Cita cita) {
        String estado = cita.getEstado();
        return estado == null || !(estado.equalsIgnoreCase("Cancelada") || estado.equalsIgnoreCase("Completada"));
    }
}
