package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.dto.ProductoVendido;
import com.petsalud.backendpetsalud.dto.ServicioDemandado;
import com.petsalud.backendpetsalud.dto.VentasMensuales;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.TipoRegistroClinico;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Reportes de gestion: productos mas demandados, tendencias de compra y servicios veterinarios
 * mas solicitados. Solo lectura.
 */
@Service
@Transactional(readOnly = true)
public class ReporteService {

    private final VentaRepository ventaRepository;
    private final ExpedienteMedicoRepository expedienteRepository;

    public ReporteService(VentaRepository ventaRepository, ExpedienteMedicoRepository expedienteRepository) {
        this.ventaRepository = ventaRepository;
        this.expedienteRepository = expedienteRepository;
    }

    /** Ranking de productos por unidades vendidas (desempate por ingresos). */
    public List<ProductoVendido> productosMasVendidos(int limite) {
        if (limite < 1 || limite > 50) {
            throw new IllegalArgumentException("El limite debe estar entre 1 y 50");
        }
        Map<Long, Producto> productos = new LinkedHashMap<>();
        Map<Long, Long> unidades = new LinkedHashMap<>();
        Map<Long, BigDecimal> ingresos = new LinkedHashMap<>();
        for (Venta venta : ventaRepository.findAll()) {
            if (venta.getProductos() == null) {
                continue;
            }
            for (Producto p : venta.getProductos()) {
                productos.putIfAbsent(p.getId(), p);
                unidades.merge(p.getId(), 1L, Long::sum);
                ingresos.merge(p.getId(), p.getPrecio(), BigDecimal::add);
            }
        }
        return productos.values().stream()
                .map(p -> new ProductoVendido(p.getId(), p.getNombre(), p.getCategoria(),
                        unidades.get(p.getId()), ingresos.get(p.getId())))
                .sorted(Comparator.comparingLong(ProductoVendido::unidades).reversed()
                        .thenComparing(ProductoVendido::ingresos, Comparator.reverseOrder()))
                .limit(limite)
                .toList();
    }

    /** Tendencia de compras agrupada por mes (orden cronologico). */
    public List<VentasMensuales> ventasMensuales() {
        Map<YearMonth, List<Venta>> porMes = ventaRepository.findAll().stream()
                .filter(v -> v.getFecha() != null)
                .collect(Collectors.groupingBy(v -> YearMonth.from(v.getFecha()), TreeMap::new, Collectors.toList()));
        List<VentasMensuales> resultado = new ArrayList<>();
        porMes.forEach((mes, ventas) -> {
            BigDecimal total = ventas.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal promedio = total.divide(BigDecimal.valueOf(ventas.size()), 0, RoundingMode.HALF_UP);
            resultado.add(new VentasMensuales(mes.toString(), ventas.size(), total, promedio));
        });
        return resultado;
    }

    /** Servicios veterinarios mas demandados segun el historial clinico. */
    public List<ServicioDemandado> serviciosMasDemandados() {
        Map<String, Long> conteo = expedienteRepository.findAll().stream()
                .collect(Collectors.groupingBy(ReporteService::tipoDe, Collectors.counting()));
        return conteo.entrySet().stream()
                .map(e -> new ServicioDemandado(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(ServicioDemandado::atenciones).reversed()
                        .thenComparing(ServicioDemandado::servicio))
                .toList();
    }

    private static String tipoDe(ExpedienteMedico registro) {
        return (registro.getTipo() == null ? TipoRegistroClinico.CONSULTA : registro.getTipo()).name();
    }
}
