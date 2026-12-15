package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.hateoas.ProductoModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.ProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/productos")
@Tag(name = "Productos")
public class ProductoController {

    private static final String EJEMPLO_ENTRADA = """
            { "nombre": "Shampoo Hipoalergenico", "descripcion": "Para piel sensible", "precio": 8990,
              "stock": 15, "categoria": "Higiene" }""";

    private final ProductoService productoService;
    private final ProductoModelAssembler assembler;

    public ProductoController(ProductoService productoService, ProductoModelAssembler assembler) {
        this.productoService = productoService;
        this.assembler = assembler;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Agregar un producto", description = "Solo EMPLEADO y GERENTE.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Producto.class),
                    examples = @ExampleObject(value = EJEMPLO_ENTRADA)))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Producto creado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Producto.class),
                            examples = @ExampleObject(name = "producto", value = EjemplosOpenApi.PRODUCTO))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos (precio/stock negativo, HTML en texto)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Producto>> agregarProducto(@Valid @RequestBody Producto producto) {
        EntityModel<Producto> modelo = assembler.toModel(productoService.agregarProducto(producto));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un producto",
            description = "Disponible para cualquier usuario autenticado. Los enlaces de inventario solo aparecen para el personal.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto encontrado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Producto.class),
                            examples = @ExampleObject(name = "producto", value = EjemplosOpenApi.PRODUCTO))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Producto>> obtenerProductoPorId(
            @Parameter(description = "ID del producto", example = "1") @PathVariable Long id) {
        return productoService.obtenerProductoPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Actualizar un producto", description = "Solo EMPLEADO y GERENTE.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = Producto.class),
                    examples = @ExampleObject(value = EJEMPLO_ENTRADA)))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto actualizado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Producto.class))),
            @ApiResponse(responseCode = "400", description = "Datos invalidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Producto>> actualizarProducto(
            @Parameter(description = "ID del producto", example = "1") @PathVariable Long id,
            @Valid @RequestBody Producto producto) {
        return ResponseEntity.ok(assembler.toModel(productoService.actualizarProducto(id, producto)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Eliminar un producto", description = "Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "204", description = "Eliminado", content = @Content))
    public ResponseEntity<Void> eliminarProducto(@Parameter(description = "ID del producto", example = "1") @PathVariable Long id) {
        productoService.eliminarProducto(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "Listar el catalogo de productos")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de productos",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Producto>>> listarProductos() {
        return ResponseEntity.ok(coleccion(productoService.listarProductos(),
                linkTo(methodOn(ProductoController.class).listarProductos()).withSelfRel()));
    }

    @GetMapping("/categoria")
    @Operation(summary = "Buscar productos por categoria",
            description = "Busqueda parametrizada (JPA): la entrada se trata como texto literal, sin riesgo de SQL Injection.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL (sin _embedded si no hay resultados)",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Producto>>> listarProductosPorCategoria(
            @Parameter(description = "Categoria", example = "Alimentos") @RequestParam String categoria) {
        return ResponseEntity.ok(coleccion(productoService.listarProductosPorCategoria(categoria),
                linkTo(methodOn(ProductoController.class).listarProductosPorCategoria(categoria)).withSelfRel(),
                linkTo(methodOn(ProductoController.class).listarProductos()).withRel("productos")));
    }

    @GetMapping("/stock-bajo")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
    @Operation(summary = "Productos con stock bajo", description = "Control de inventario. Solo EMPLEADO y GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de productos",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Producto>>> listarProductosConStockBajo(
            @Parameter(description = "Umbral de stock", example = "5") @RequestParam Integer cantidad) {
        return ResponseEntity.ok(coleccion(productoService.listarProductosConStockBajo(cantidad),
                linkTo(methodOn(ProductoController.class).listarProductosConStockBajo(cantidad)).withSelfRel(),
                linkTo(methodOn(ProductoController.class).listarProductos()).withRel("productos")));
    }

    private CollectionModel<EntityModel<Producto>> coleccion(List<Producto> productos, Link... enlaces) {
        return CollectionModel.of(productos.stream().map(assembler::toModel).toList(), enlaces);
    }
}
