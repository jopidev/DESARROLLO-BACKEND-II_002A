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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de los reportes de gestion. */
@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    @Mock private VentaRepository ventaRepository;
    @Mock private ExpedienteMedicoRepository expedienteRepository;
    @InjectMocks private ReporteService servicio;

    private final Producto alimento = Producto.builder().id(1L).nombre("Alimento").categoria("Alimentos")
            .precio(new BigDecimal("39990")).build();
    private final Producto collar = Producto.builder().id(2L).nombre("Collar").categoria("Accesorios")
            .precio(new BigDecimal("15990")).build();

    private Venta venta(LocalDateTime fecha, Producto... productos) {
        BigDecimal total = List.of(productos).stream().map(Producto::getPrecio).reduce(BigDecimal.ZERO, BigDecimal::add);
        return Venta.builder().fecha(fecha).productos(List.of(productos)).total(total).build();
    }

    @Test
    @DisplayName("REP-U01 Ranking de productos por unidades vendidas con sus ingresos")
    void productosMasVendidos() {
        LocalDateTime hoy = LocalDateTime.of(2026, 12, 10, 12, 0);
        when(ventaRepository.findAll()).thenReturn(List.of(
                venta(hoy, alimento, collar), venta(hoy, collar), venta(hoy, collar, alimento, collar)));

        List<ProductoVendido> ranking = servicio.productosMasVendidos(5);

        assertThat(ranking).extracting(ProductoVendido::nombre).containsExactly("Collar", "Alimento");
        assertThat(ranking.get(0).unidades()).isEqualTo(4);
        assertThat(ranking.get(0).ingresos()).isEqualByComparingTo("63960");
        assertThat(ranking.get(1).unidades()).isEqualTo(2);
    }

    @Test
    @DisplayName("REP-U02 El limite del ranking se respeta y se valida (1-50)")
    void limite() {
        LocalDateTime hoy = LocalDateTime.of(2026, 12, 10, 12, 0);
        when(ventaRepository.findAll()).thenReturn(List.of(venta(hoy, alimento, collar)));
        assertThat(servicio.productosMasVendidos(1)).hasSize(1);
        assertThatThrownBy(() -> servicio.productosMasVendidos(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("REP-U03 Tendencia mensual: cantidad, total y ticket promedio en orden cronologico")
    void ventasMensuales() {
        when(ventaRepository.findAll()).thenReturn(List.of(
                venta(LocalDateTime.of(2026, 12, 1, 10, 0), alimento),
                venta(LocalDateTime.of(2026, 11, 5, 10, 0), collar),
                venta(LocalDateTime.of(2026, 12, 15, 10, 0), collar)));

        List<VentasMensuales> serie = servicio.ventasMensuales();

        assertThat(serie).extracting(VentasMensuales::mes).containsExactly("2026-11", "2026-12");
        assertThat(serie.get(1).cantidadVentas()).isEqualTo(2);
        assertThat(serie.get(1).total()).isEqualByComparingTo("55980");
        assertThat(serie.get(1).ticketPromedio()).isEqualByComparingTo("27990");
    }

    @Test
    @DisplayName("REP-U04 Servicios mas demandados agrupados por tipo de atencion")
    void serviciosMasDemandados() {
        when(expedienteRepository.findAll()).thenReturn(List.of(
                ExpedienteMedico.builder().tipo(TipoRegistroClinico.VACUNA).build(),
                ExpedienteMedico.builder().tipo(TipoRegistroClinico.VACUNA).build(),
                ExpedienteMedico.builder().build())); // sin tipo = CONSULTA

        List<ServicioDemandado> servicios = servicio.serviciosMasDemandados();

        assertThat(servicios).extracting(ServicioDemandado::servicio).containsExactly("VACUNA", "CONSULTA");
        assertThat(servicios.get(0).atenciones()).isEqualTo(2);
    }
}
