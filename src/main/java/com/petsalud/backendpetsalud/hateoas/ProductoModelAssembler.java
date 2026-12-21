package com.petsalud.backendpetsalud.hateoas;

import com.petsalud.backendpetsalud.controller.InventarioController;
import com.petsalud.backendpetsalud.controller.ProductoController;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.security.AuthorizationService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Producto con enlaces al catalogo, a su categoria y a las acciones de inventario segun el rol. */
@Component
public class ProductoModelAssembler implements RepresentationModelAssembler<Producto, EntityModel<Producto>> {

    /** Umbral usado en el enlace de inventario "stock-bajo". */
    public static final int UMBRAL_STOCK_BAJO = 5;

    private final AuthorizationService authz;

    public ProductoModelAssembler(AuthorizationService authz) {
        this.authz = authz;
    }

    @Override
    public EntityModel<Producto> toModel(Producto producto) {
        Long id = producto.getId();
        EntityModel<Producto> modelo = EntityModel.of(producto,
                linkTo(methodOn(ProductoController.class).obtenerProductoPorId(id)).withSelfRel(),
                linkTo(methodOn(ProductoController.class).listarProductos()).withRel("productos"));

        if (producto.getCategoria() != null) {
            modelo.add(linkTo(methodOn(ProductoController.class).listarProductosPorCategoria(producto.getCategoria()))
                    .withRel("categoria").withTitle("Productos de la misma categoria"));
        }
        if (authz.esStaff()) {
            modelo.add(linkTo(methodOn(ProductoController.class).actualizarProducto(id, null))
                    .withRel("actualizar").withTitle("PUT - actualizar producto (EMPLEADO/GERENTE)"));
            modelo.add(linkTo(methodOn(ProductoController.class).listarProductosConStockBajo(UMBRAL_STOCK_BAJO))
                    .withRel("stock-bajo"));
            modelo.add(linkTo(methodOn(InventarioController.class).stockPorProducto(id))
                    .withRel("stock-sucursales").withTitle("Stock por sucursal en tiempo real"));
        }
        if (authz.tieneRol(Rol.GERENTE)) {
            modelo.add(linkTo(methodOn(ProductoController.class).eliminarProducto(id))
                    .withRel("eliminar").withTitle("DELETE - eliminar producto (solo GERENTE)"));
        }
        return modelo;
    }
}
