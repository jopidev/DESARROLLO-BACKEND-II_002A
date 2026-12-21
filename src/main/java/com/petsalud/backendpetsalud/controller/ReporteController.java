package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.dto.ProductoVendido;
import com.petsalud.backendpetsalud.dto.ServicioDemandado;
import com.petsalud.backendpetsalud.dto.VentasMensuales;
import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.openapi.OpenApiConfig;
import com.petsalud.backendpetsalud.service.ReporteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/** Reportes de gestion para la gerencia: demanda de productos, tendencias y servicios. */
@RestController
@RequestMapping("/api/reportes")
@Tag(name = "Reportes")
@Validated
@PreAuthorize("hasRole('GERENTE')")
public class ReporteController {

    private static final String EJEMPLO_TOP = """
            { "_embedded": { "productos": [
                { "productoId": 1, "nombre": "Alimento Premium Perro 15kg", "categoria": "Alimentos", "unidades": 3, "ingresos": 119970 },
                { "productoId": 2, "nombre": "Collar Antipulgas", "categoria": "Accesorios", "unidades": 1, "ingresos": 15990 } ] },
              "_links": { "self": { "href": "http://localhost:8080/api/reportes/productos-mas-vendidos?limite=5" },
                          "reportes": { "href": "http://localhost:8080/api/reportes" } } }""";

    private final ReporteService reporteService;

    public ReporteController(ReporteService reporteService) {
        this.reporteService = reporteService;
    }

    @GetMapping
    @Operation(summary = "Indice de reportes", description = "Punto de entrada HATEOAS: enlaces a cada reporte. Solo GERENTE.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Enlaces a los reportes disponibles",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<RepresentationModel<?>> indice() {
        RepresentationModel<?> indice = new RepresentationModel<>();
        indice.add(linkTo(methodOn(ReporteController.class).indice()).withSelfRel());
        indice.add(linkTo(methodOn(ReporteController.class).productosMasVendidos(5)).withRel("productos-mas-vendidos"));
        indice.add(linkTo(methodOn(ReporteController.class).ventasMensuales()).withRel("ventas-mensuales"));
        indice.add(linkTo(methodOn(ReporteController.class).serviciosMasDemandados()).withRel("servicios"));
        indice.add(linkTo(methodOn(InventarioController.class).stockCritico()).withRel("stock-critico"));
        indice.add(linkTo(methodOn(InventarioController.class).listarPedidos(EstadoPedido.PENDIENTE))
                .withRel("pedidos-pendientes"));
        return ResponseEntity.ok(indice);
    }

    @GetMapping("/productos-mas-vendidos")
    @Operation(summary = "Productos mas demandados", description = "Ranking por unidades vendidas e ingresos.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Ranking de productos",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON, examples = @ExampleObject(name = "ranking", value = EJEMPLO_TOP))))
    public ResponseEntity<CollectionModel<ProductoVendido>> productosMasVendidos(
            @Parameter(description = "Cantidad de productos del ranking (1-50)", example = "5")
            @RequestParam(defaultValue = "5") @Min(1) @Max(50) Integer limite) {
        return ResponseEntity.ok(CollectionModel.of(reporteService.productosMasVendidos(limite),
                linkTo(methodOn(ReporteController.class).productosMasVendidos(limite)).withSelfRel(),
                linkTo(methodOn(ReporteController.class).indice()).withRel("reportes")));
    }

    @GetMapping("/ventas-mensuales")
    @Operation(summary = "Tendencia de compras por mes", description = "Cantidad de ventas, total y ticket promedio por mes.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Serie mensual de ventas",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<VentasMensuales>> ventasMensuales() {
        return ResponseEntity.ok(CollectionModel.of(reporteService.ventasMensuales(),
                linkTo(methodOn(ReporteController.class).ventasMensuales()).withSelfRel(),
                linkTo(methodOn(ReporteController.class).indice()).withRel("reportes")));
    }

    @GetMapping("/servicios")
    @Operation(summary = "Servicios veterinarios mas demandados",
            description = "Atenciones agrupadas por tipo (consulta, vacuna, desparasitacion, control, laboratorio, cirugia).")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Atenciones por tipo de servicio",
            content = @Content(mediaType = OpenApiConfig.HAL_JSON)))
    public ResponseEntity<CollectionModel<ServicioDemandado>> serviciosMasDemandados() {
        return ResponseEntity.ok(CollectionModel.of(reporteService.serviciosMasDemandados(),
                linkTo(methodOn(ReporteController.class).serviciosMasDemandados()).withSelfRel(),
                linkTo(methodOn(ReporteController.class).indice()).withRel("reportes")));
    }
}
