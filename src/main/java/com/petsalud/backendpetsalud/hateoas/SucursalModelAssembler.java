package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.InventarioController;
import com.petsalud.backendpetsalud.entity.Sucursal;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Sucursal con enlaces a su inventario y al listado de sucursales. */
@Component
public class SucursalModelAssembler implements RepresentationModelAssembler<Sucursal, EntityModel<Sucursal>> {

    @Override
    public EntityModel<Sucursal> toModel(Sucursal sucursal) {
        return EntityModel.of(sucursal,
                linkTo(methodOn(InventarioController.class).obtenerSucursal(sucursal.getId())).withSelfRel(),
                linkTo(methodOn(InventarioController.class).stockPorSucursal(sucursal.getId()))
                        .withRel("stock").withTitle("Stock de la sucursal"),
                linkTo(methodOn(InventarioController.class).listarSucursales()).withRel("sucursales"));
    }
}
