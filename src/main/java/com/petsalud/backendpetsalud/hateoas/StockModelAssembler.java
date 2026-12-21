package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.InventarioController;
import com.petsalud.backendpetsalud.controller.ProductoController;
import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Stock de un producto en una sucursal. Si el stock es critico agrega el enlace
 * "pedidos-pendientes" para revisar la reposicion en curso.
 */
@Component
public class StockModelAssembler implements RepresentationModelAssembler<StockSucursal, EntityModel<StockSucursal>> {

    @Override
    public EntityModel<StockSucursal> toModel(StockSucursal stock) {
        Long productoId = stock.getProducto().getId();
        Long sucursalId = stock.getSucursal().getId();
        EntityModel<StockSucursal> modelo = EntityModel.of(stock,
                linkTo(methodOn(InventarioController.class).stockPorProducto(productoId)).withSelfRel(),
                linkTo(methodOn(ProductoController.class).obtenerProductoPorId(productoId)).withRel("producto"),
                linkTo(methodOn(InventarioController.class).obtenerSucursal(sucursalId)).withRel("sucursal"),
                linkTo(methodOn(InventarioController.class).ajustarStock(productoId, sucursalId, null, null))
                        .withRel("ajustar").withTitle("PUT - ingreso (+) o merma (-) de stock"));
        if (stock.esCritico()) {
            modelo.add(linkTo(methodOn(InventarioController.class).listarPedidos(EstadoPedido.PENDIENTE))
                    .withRel("pedidos-pendientes").withTitle("Stock bajo el umbral: reposicion en curso"));
        }
        return modelo;
    }
}
