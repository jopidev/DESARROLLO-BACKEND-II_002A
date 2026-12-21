package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Proveedor;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.exception.ConflictoNegocioException;
import com.petsalud.backendpetsalud.exception.RecursoNoEncontradoException;
import com.petsalud.backendpetsalud.repository.PedidoProveedorRepository;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias del control de inventario y la reposicion automatica (sin Spring ni base de datos). */
@ExtendWith(MockitoExtension.class)
class InventarioServiceImplTest {

    @Mock private SucursalRepository sucursalRepository;
    @Mock private StockSucursalRepository stockRepository;
    @Mock private PedidoProveedorRepository pedidoRepository;
    @Mock private ProductoRepository productoRepository;
    @InjectMocks private InventarioServiceImpl servicio;

    private Producto collar;
    private Sucursal matriz;
    private Proveedor elanco;

    @BeforeEach
    void datos() {
        elanco = Proveedor.builder().id(1L).nombre("Elanco").build();
        collar = Producto.builder().id(2L).nombre("Collar").precio(new BigDecimal("15990")).stock(3).proveedor(elanco).build();
        matriz = Sucursal.builder().id(1L).nombre("Casa Matriz").build();
    }

    private StockSucursal stock(int cantidad, int umbral) {
        return StockSucursal.builder().id(10L).producto(collar).sucursal(matriz).cantidad(cantidad).umbralMinimo(umbral).build();
    }

    @Test
    @DisplayName("INV-U01 Una venta descuenta una unidad del stock de la sucursal y del total del producto")
    void registrarSalidaDescuentaStock() {
        StockSucursal local = stock(5, 2);
        when(stockRepository.findByProductoIdAndSucursalId(2L, 1L)).thenReturn(Optional.of(local));

        servicio.registrarSalida(collar, matriz);

        assertThat(local.getCantidad()).isEqualTo(4);
        assertThat(collar.getStock()).isEqualTo(2);
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    @DisplayName("INV-U02 Sin stock en la sucursal la venta se rechaza y no se modifica el total")
    void sinStockEnSucursal() {
        when(stockRepository.findByProductoIdAndSucursalId(2L, 1L)).thenReturn(Optional.of(stock(0, 2)));

        assertThatThrownBy(() -> servicio.registrarSalida(collar, matriz))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no tiene stock en la sucursal");
        assertThat(collar.getStock()).isEqualTo(3);
    }

    @Test
    @DisplayName("INV-U03 Producto agotado en todas las sucursales: se rechaza")
    void productoAgotado() {
        collar.setStock(0);
        assertThatThrownBy(() -> servicio.registrarSalida(collar, matriz))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no tiene stock disponible");
    }

    @Test
    @DisplayName("INV-U04 Al llegar al umbral se genera un pedido automatico al proveedor del producto")
    void generaPedidoAutomatico() {
        StockSucursal local = stock(3, 2);
        when(stockRepository.findByProductoIdAndSucursalId(2L, 1L)).thenReturn(Optional.of(local));
        when(pedidoRepository.existsByProductoIdAndSucursalIdAndEstado(2L, 1L, EstadoPedido.PENDIENTE)).thenReturn(false);
        when(pedidoRepository.save(any(PedidoProveedor.class))).thenAnswer(i -> i.getArgument(0));

        servicio.registrarSalida(collar, matriz); // 3 -> 2 (= umbral)

        ArgumentCaptor<PedidoProveedor> pedido = ArgumentCaptor.forClass(PedidoProveedor.class);
        verify(pedidoRepository).save(pedido.capture());
        assertThat(pedido.getValue().getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(pedido.getValue().getAutomatico()).isTrue();
        assertThat(pedido.getValue().getProveedor()).isEqualTo(elanco);
        // repone hasta 3 veces el umbral: 2 * 3 - 2 = 4 unidades
        assertThat(pedido.getValue().getCantidad()).isEqualTo(4);
    }

    @Test
    @DisplayName("INV-U05 No se duplica el pedido automatico si ya hay uno pendiente")
    void noDuplicaPedidoPendiente() {
        when(pedidoRepository.existsByProductoIdAndSucursalIdAndEstado(2L, 1L, EstadoPedido.PENDIENTE)).thenReturn(true);

        assertThat(servicio.verificarReposicion(stock(1, 2))).isEmpty();
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    @DisplayName("INV-U06 Recibir un pedido suma las unidades a la sucursal y al total, y lo marca RECIBIDO")
    void recibirPedido() {
        StockSucursal local = stock(1, 2);
        PedidoProveedor pedido = PedidoProveedor.builder().id(7L).producto(collar).sucursal(matriz)
                .cantidad(5).estado(EstadoPedido.PENDIENTE).build();
        when(pedidoRepository.findById(7L)).thenReturn(Optional.of(pedido));
        when(stockRepository.findByProductoIdAndSucursalId(2L, 1L)).thenReturn(Optional.of(local));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        PedidoProveedor recibido = servicio.recibirPedido(7L);

        assertThat(recibido.getEstado()).isEqualTo(EstadoPedido.RECIBIDO);
        assertThat(recibido.getFechaRecepcion()).isNotNull();
        assertThat(local.getCantidad()).isEqualTo(6);
        assertThat(collar.getStock()).isEqualTo(8);
    }

    @Test
    @DisplayName("INV-U07 Un pedido ya recibido no se puede recibir otra vez (409)")
    void pedidoYaRecibido() {
        PedidoProveedor pedido = PedidoProveedor.builder().id(7L).producto(collar).sucursal(matriz)
                .cantidad(5).estado(EstadoPedido.RECIBIDO).build();
        when(pedidoRepository.findById(7L)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> servicio.recibirPedido(7L)).isInstanceOf(ConflictoNegocioException.class);
    }

    @Test
    @DisplayName("INV-U08 Un ajuste que deja el stock negativo se rechaza")
    void ajusteNegativo() {
        when(productoRepository.findById(2L)).thenReturn(Optional.of(collar));
        when(sucursalRepository.findById(1L)).thenReturn(Optional.of(matriz));
        when(stockRepository.findByProductoIdAndSucursalId(2L, 1L)).thenReturn(Optional.of(stock(2, 2)));

        assertThatThrownBy(() -> servicio.ajustarStock(2L, 1L, -5, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negativo");
    }

    @Test
    @DisplayName("INV-U09 Ajustar stock de un producto inexistente responde 404")
    void ajusteProductoInexistente() {
        when(productoRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.ajustarStock(99L, 1L, 5, 2)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("INV-U10 La revision programada genera un pedido por cada stock critico sin pedido pendiente")
    void revisionStockCritico() {
        StockSucursal a = stock(1, 2);
        StockSucursal b = StockSucursal.builder().id(11L).producto(collar)
                .sucursal(Sucursal.builder().id(2L).nombre("Providencia").build()).cantidad(0).umbralMinimo(2).build();
        when(stockRepository.findCriticos()).thenReturn(List.of(a, b));
        when(pedidoRepository.existsByProductoIdAndSucursalIdAndEstado(2L, 1L, EstadoPedido.PENDIENTE)).thenReturn(true);
        when(pedidoRepository.existsByProductoIdAndSucursalIdAndEstado(2L, 2L, EstadoPedido.PENDIENTE)).thenReturn(false);
        when(pedidoRepository.save(any(PedidoProveedor.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.revisarStockCritico()).isEqualTo(1);
    }
}
