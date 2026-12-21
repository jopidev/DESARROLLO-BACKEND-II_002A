package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.InventarioController;
import com.petsalud.backendpetsalud.controller.ProductoController;
import com.petsalud.backendpetsalud.controller.RecompensaController;
import com.petsalud.backendpetsalud.controller.UsuarioController;
import com.petsalud.backendpetsalud.controller.VentaController;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Venta con enlaces al cliente, a cada producto vendido y a las recompensas del cliente. */
@Component
public class VentaModelAssembler implements RepresentationModelAssembler<Venta, EntityModel<Venta>> {

    private final AuthorizationService authz;

    public VentaModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Venta> toModel(Venta venta) {
        EntityModel<Venta> modelo = EntityModel.of(venta,
                linkTo(methodOn(VentaController.class).obtenerVentaPorId(venta.getId())).withSelfRel());

        if (venta.getUsuario() != null) {
            Long usuarioId = venta.getUsuario().getId();
            modelo.add(linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(usuarioId)).withRel("cliente"));
            modelo.add(linkTo(methodOn(VentaController.class).listarVentasPorUsuario(usuarioId)).withRel("ventas-cliente"));
            modelo.add(linkTo(methodOn(RecompensaController.class).listarRecompensasPorUsuario(usuarioId))
                    .withRel("recompensas").withTitle("Puntos acumulados por el cliente"));
        }
        if (venta.getProductos() != null) {
            for (Producto producto : venta.getProductos()) {
                modelo.add(linkTo(methodOn(ProductoController.class).obtenerProductoPorId(producto.getId()))
                        .withRel("producto").withTitle(producto.getNombre()));
            }
        }
        if (authz.tieneRol(Rol.GERENTE)) {
            modelo.add(linkTo(methodOn(VentaController.class).listarTodasLasVentas())
                    .withRel("ventas").withTitle("Reporte de todas las ventas (GERENTE)"));
        }
        if (venta.getSucursal() != null && authz.esStaff()) {
            modelo.add(linkTo(methodOn(InventarioController.class).obtenerSucursal(venta.getSucursal().getId()))
                    .withRel("sucursal").withTitle(venta.getSucursal().getNombre()));
        }
        return modelo;
    }
}
