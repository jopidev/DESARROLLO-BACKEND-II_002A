package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ErrorRespuesta;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.hateoas.VentaModelAssembler;
import com.petsalud.backendpetsalud.openapi.EjemplosOpenApi;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.VentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@RequestMapping("/api/ventas")
@Tag(name = "Ventas")
public class VentaController {

    private final VentaService ventaService;
    private final VentaModelAssembler assembler;

    public VentaController(VentaService ventaService, VentaModelAssembler assembler) {
        this.ventaService = ventaService;
        this.assembler = assembler;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#usuarioId)")
    @Operation(summary = "Registrar una venta",
            description = "Registra la compra de uno o mas productos (1 a 100; un ID repetido suma unidades) en una sucursal "
                    + "(por defecto la casa matriz). En una sola transaccion: descuenta el stock de la sucursal y el total, "
                    + "otorga 1 punto de fidelizacion por cada $100 y genera un pedido automatico al proveedor si el stock "
                    + "queda en el umbral minimo. El CLIENTE solo puede registrar compras a su nombre.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "IDs de los productos vendidos", required = true,
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(type = "integer", format = "int64")),
                    examples = @ExampleObject(value = "[1, 2]")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Venta registrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Venta.class),
                            examples = @ExampleObject(name = "venta", value = EjemplosOpenApi.VENTA))),
            @ApiResponse(responseCode = "409", description = "Stock modificado por otra venta concurrente (reintentar)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class))),
            @ApiResponse(responseCode = "400", description = "Lista vacia, producto inexistente o sin stock en la sucursal",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorRespuesta.class)))
    })
    public ResponseEntity<EntityModel<Venta>> realizarVenta(
            @Parameter(description = "ID del cliente comprador", example = "3") @RequestParam Long usuarioId,
            @Parameter(description = "ID de la sucursal (opcional, por defecto casa matriz)", example = "2")
            @RequestParam(required = false) Long sucursalId,
            @RequestBody List<Long> productosIds) {
        EntityModel<Venta> modelo = assembler.toModel(ventaService.realizarVenta(usuarioId, productosIds, sucursalId));
        return ResponseEntity.created(modelo.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(modelo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esDuenoVenta(#id)")
    @Operation(summary = "Obtener una venta",
            description = "Incluye un enlace 'producto' por cada producto vendido, y enlaces al cliente y a sus recompensas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Venta encontrada",
                    content = @Content(mediaType = OpenApiConfig.HAL_JSON, schema = @Schema(implementation = Venta.class),
                            examples = @ExampleObject(name = "venta", value = EjemplosOpenApi.VENTA))),
            @ApiResponse(responseCode = "404", description = "No existe", content = @Content)
    })
    public ResponseEntity<EntityModel<Venta>> obtenerVentaPorId(
            @Parameter(description = "ID de la venta", example = "1") @PathVariable Long id) {
        return ventaService.obtenerVentaPorId(id)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/usuario/{usuarioId}")
    @PreAuthorize("hasAnyRole('EMPLEADO','GERENTE') or @authz.esUsuario(#usuarioId)")
    @Operation(summary = "Listar compras de un cliente")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de ventas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<EntityModel<Venta>>> listarVentasPorUsuario(
            @Parameter(description = "ID del cliente", example = "3") @PathVariable Long usuarioId) {
        return ResponseEntity.ok(coleccion(ventaService.listarVentasPorUsuario(usuarioId),
                linkTo(methodOn(VentaController.class).listarVentasPorUsuario(usuarioId)).withSelfRel(),
                linkTo(methodOn(UsuarioController.class).obtenerUsuarioPorId(usuarioId)).withRel("cliente")));
    }

    @GetMapping
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Listar todas las ventas (reporte)", description = "Reporte de ventas. Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Coleccion HAL de ventas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON,
                    examples = @ExampleObject(name = "ventas", value = EjemplosOpenApi.VENTAS))))
    public ResponseEntity<CollectionModel<EntityModel<Venta>>> listarTodasLasVentas() {
        return ResponseEntity.ok(coleccion(ventaService.listarTodasLasVentas(),
                linkTo(methodOn(VentaController.class).listarTodasLasVentas()).withSelfRel()));
    }

    private CollectionModel<EntityModel<Venta>> coleccion(List<Venta> ventas, Link... enlaces) {
        return CollectionModel.of(ventas.stream().map(assembler::toModel).toList(), enlaces);
    }
}
