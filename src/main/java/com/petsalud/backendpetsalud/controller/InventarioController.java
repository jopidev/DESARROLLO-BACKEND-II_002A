package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.dto.ResultadoRevisionStock;
import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.hateoas.PedidoModelAssembler;
import com.petsalud.backendpetsalud.hateoas.StockModelAssembler;
import com.petsalud.backendpetsalud.hateoas.SucursalModelAssembler;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.InventarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Inventario en tiempo real por sucursal y pedidos de reposicion a proveedores.
 * Solo personal de la clinica (EMPLEADO: encargado de inventario; GERENTE).
 */
@RestController
@RequestMapping("/api/inventario")
@Tag(name = "Inventario")
@Validated
@PreAuthorize("hasAnyRole('EMPLEADO','GERENTE')")
public class InventarioController {

    private final InventarioService inventarioService;
    private final SucursalModelAssembler sucursalAssembler;
    private final StockModelAssembler stockAssembler;
    private final PedidoModelAssembler pedidoAssembler;

    public InventarioController(InventarioService inventarioService, SucursalModelAssembler sucursalAssembler,
                                StockModelAssembler stockAssembler, PedidoModelAssembler pedidoAssembler) {
        this.inventarioService = inventarioService;
        this.sucursalAssembler = sucursalAssembler;
        this.stockAssembler = stockAssembler;
        this.pedidoAssembler = pedidoAssembler;
    }

    // ------------------------------------------------------------------ sucursales

    @GetMapping("/sucursales")
    @Operation(summary = "Listar sucursales", description = "Las 4 sucursales de la clinica (RM y Valparaiso).")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de sucursales",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Sucursal>>> listarSucursales() {
        return ResponseEntity.ok(CollectionModel.of(
                inventarioService.listarSucursales().stream().map(sucursalAssembler::toModel).toList(),
                linkTo(methodOn(InventarioController.class).listarSucursales()).withSelfRel(),
                linkTo(methodOn(InventarioController.class).stockCritico()).withRel("stock-critico")));
    }

    @GetMapping("/sucursales/{id}")
    @Operation(summary = "Obtener una sucursal")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sucursal encontrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Sucursal.class))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Sucursal>> obtenerSucursal(
            @Parameter(description = "ID de la sucursal", example = "1") @PathVariable Long id) {
        return inventarioService.obtenerSucursal(id)
                .map(sucursalAssembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/sucursales/{id}/stock")
    @Operation(summary = "Stock de una sucursal", description = "Cantidad, umbral minimo y si el stock es critico.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de stock",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<StockSucursal>>> stockPorSucursal(
            @Parameter(description = "ID de la sucursal", example = "1") @PathVariable Long id) {
        return ResponseEntity.ok(stock(inventarioService.stockPorSucursal(id),
                linkTo(methodOn(InventarioController.class).stockPorSucursal(id)).withSelfRel(),
                linkTo(methodOn(InventarioController.class).obtenerSucursal(id)).withRel("sucursal")));
    }

    // ------------------------------------------------------------------ stock

    @GetMapping("/productos/{productoId}")
    @Operation(summary = "Stock de un producto en todas las sucursales",
            description = "Consulta en tiempo real del stock por sucursal; el stock total esta en el producto.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de stock por sucursal",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<StockSucursal>>> stockPorProducto(
            @Parameter(description = "ID del producto", example = "1") @PathVariable Long productoId) {
        return ResponseEntity.ok(stock(inventarioService.stockPorProducto(productoId),
                linkTo(methodOn(InventarioController.class).stockPorProducto(productoId)).withSelfRel(),
                linkTo(methodOn(ProductoController.class).obtenerProductoPorId(productoId)).withRel("producto")));
    }

    @GetMapping("/critico")
    @Operation(summary = "Stock critico",
            description = "Productos en el umbral minimo o bajo el, en todas las sucursales.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de stock critico",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<StockSucursal>>> stockCritico() {
        return ResponseEntity.ok(stock(inventarioService.stockCritico(),
                linkTo(methodOn(InventarioController.class).stockCritico()).withSelfRel(),
                linkTo(methodOn(InventarioController.class).listarPedidos(EstadoPedido.PENDIENTE))
                        .withRel("pedidos-pendientes")));
    }

    @PutMapping("/productos/{productoId}/sucursales/{sucursalId}")
    @Operation(summary = "Ajustar stock de una sucursal",
            description = "Ingreso (delta positivo) o merma (delta negativo). Actualiza el stock total del producto "
                    + "y genera un pedido automatico si queda en el umbral o bajo el.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stock actualizado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = StockSucursal.class))),
            @ApiResponse(responseCode = "400", description = "El ajuste deja el stock negativo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class))),
            @ApiResponse(responseCode = "404", description = "Producto o sucursal inexistente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<StockSucursal>> ajustarStock(
            @Parameter(description = "ID del producto", example = "2") @PathVariable Long productoId,
            @Parameter(description = "ID de la sucursal", example = "1") @PathVariable Long sucursalId,
            @Parameter(description = "Unidades a sumar (+) o restar (-)", example = "10")
            @RequestParam @Min(-10000) @Max(10000) Integer delta,
            @Parameter(description = "Umbral minimo para reposicion automatica", example = "5")
            @RequestParam(defaultValue = "5") @Min(0) @Max(10000) Integer umbralMinimo) {
        return ResponseEntity.ok(stockAssembler.toModel(
                inventarioService.ajustarStock(productoId, sucursalId, delta, umbralMinimo)));
    }

    @PostMapping("/revision-stock")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Ejecutar la revision automatica de stock",
            description = "Normalmente corre cada hora; este endpoint la ejecuta en el momento. Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Cantidad de pedidos automaticos generados",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<EntityModel<ResultadoRevisionStock>> revisarStock() {
        int creados = inventarioService.revisarStockCritico();
        return ResponseEntity.ok(EntityModel.of(new ResultadoRevisionStock(creados),
                linkTo(methodOn(InventarioController.class).listarPedidos(EstadoPedido.PENDIENTE))
                        .withRel("pedidos-pendientes")));
    }

    // ------------------------------------------------------------------ pedidos

    @GetMapping("/pedidos")
    @Operation(summary = "Listar pedidos a proveedores", description = "Filtro opcional por estado.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de pedidos",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<PedidoProveedor>>> listarPedidos(
            @Parameter(description = "Estado del pedido", example = "PENDIENTE") @RequestParam(required = false) EstadoPedido estado) {
        return ResponseEntity.ok(CollectionModel.of(
                inventarioService.listarPedidos(estado).stream().map(pedidoAssembler::toModel).toList(),
                linkTo(methodOn(InventarioController.class).listarPedidos(estado)).withSelfRel(),
                linkTo(methodOn(InventarioController.class).crearPedido(null, null, null))
                        .withRel("crear").withTitle("POST - pedido manual a proveedor")));
    }

    @GetMapping("/pedidos/{id}")
    @Operation(summary = "Obtener un pedido", description = "El enlace 'recibir' aparece solo si el pedido esta PENDIENTE.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido encontrado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = PedidoProveedor.class))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<PedidoProveedor>> obtenerPedido(
            @Parameter(description = "ID del pedido", example = "1") @PathVariable Long id) {
        return inventarioService.obtenerPedido(id)
                .map(pedidoAssembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/pedidos")
    @Operation(summary = "Crear un pedido manual a proveedor")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pedido creado",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = PedidoProveedor.class))),
            @ApiResponse(responseCode = "400", description = "Cantidad invalida",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class))),
            @ApiResponse(responseCode = "404", description = "Producto o sucursal inexistente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<PedidoProveedor>> crearPedido(
            @Parameter(description = "ID del producto", example = "1") @RequestParam Long productoId,
            @Parameter(description = "ID de la sucursal", example = "1") @RequestParam Long sucursalId,
            @Parameter(description = "Unidades", example = "12") @RequestParam @Min(1) @Max(10000) Integer cantidad) {
        EntityModel<PedidoProveedor> modelo = pedidoAssembler.toModel(
                inventarioService.crearPedido(productoId, sucursalId, cantidad));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @PutMapping("/pedidos/{id}/recibir")
    @Operation(summary = "Registrar la recepcion de un pedido",
            description = "Suma las unidades al stock de la sucursal y al total del producto.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pedido recibido",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = PedidoProveedor.class))),
            @ApiResponse(responseCode = "404", description = "No existe",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class))),
            @ApiResponse(responseCode = "409", description = "El pedido ya fue recibido o cancelado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<PedidoProveedor>> recibirPedido(
            @Parameter(description = "ID del pedido", example = "1") @PathVariable Long id) {
        return ResponseEntity.ok(pedidoAssembler.toModel(inventarioService.recibirPedido(id)));
    }

    private CollectionModel<EntityModel<StockSucursal>> stock(List<StockSucursal> registros, Link... enlaces) {
        return CollectionModel.of(registros.stream().map(stockAssembler::toModel).toList(), enlaces);
    }
}
