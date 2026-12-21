package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.InventarioController;
import com.petsalud.backendpetsalud.controller.ProductoController;
import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Pedido a proveedor. El enlace "recibir" solo aparece mientras el pedido esta PENDIENTE. */
@Component
public class PedidoModelAssembler implements RepresentationModelAssembler<PedidoProveedor, EntityModel<PedidoProveedor>> {

    @Override
    public EntityModel<PedidoProveedor> toModel(PedidoProveedor pedido) {
        EntityModel<PedidoProveedor> modelo = EntityModel.of(pedido,
                linkTo(methodOn(InventarioController.class).obtenerPedido(pedido.getId())).withSelfRel(),
                linkTo(methodOn(ProductoController.class).obtenerProductoPorId(pedido.getProducto().getId()))
                        .withRel("producto"),
                linkTo(methodOn(InventarioController.class).stockPorProducto(pedido.getProducto().getId()))
                        .withRel("stock"),
                linkTo(methodOn(InventarioController.class).listarPedidos(null)).withRel("pedidos"));
        if (pedido.getEstado() == EstadoPedido.PENDIENTE) {
            modelo.add(linkTo(methodOn(InventarioController.class).recibirPedido(pedido.getId()))
                    .withRel("recibir").withTitle("PUT - registrar la recepcion y sumar el stock"));
        }
        return modelo;
    }
}
