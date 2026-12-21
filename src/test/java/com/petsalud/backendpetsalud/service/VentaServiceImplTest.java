package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de la logica de ventas: total, puntos, stock y validaciones. */
@ExtendWith(MockitoExtension.class)
class VentaServiceImplTest {

    @Mock private VentaRepository ventaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private SucursalRepository sucursalRepository;
    @Mock private InventarioService inventarioService;
    @Mock private RecompensaService recompensaService;
    @InjectMocks private VentaServiceImpl servicio;

    private Usuario cliente;
    private Producto alimento;
    private Producto collar;
    private Sucursal providencia;

    @BeforeEach
    void datos() {
        cliente = Usuario.builder().id(3L).email("cliente@petsalud.cl").rol(Rol.CLIENTE).build();
        alimento = Producto.builder().id(1L).nombre("Alimento").precio(new BigDecimal("39990")).stock(20).build();
        collar = Producto.builder().id(2L).nombre("Collar").precio(new BigDecimal("15990")).stock(3).build();
        providencia = Sucursal.builder().id(2L).nombre("Providencia").build();
    }

    @Test
    @DisplayName("VEN-U01 Calcula el total, descuenta stock en la sucursal y otorga 1 punto por cada $100")
    void ventaExitosa() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(sucursalRepository.findById(2L)).thenReturn(Optional.of(providencia));
        when(productoRepository.findAllById(anyCollection())).thenReturn(List.of(alimento, collar));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(i -> {
            Venta v = i.getArgument(0);
            v.setId(50L);
            return v;
        });

        Venta venta = servicio.realizarVenta(3L, List.of(1L, 2L), 2L);

        assertThat(venta.getTotal()).isEqualByComparingTo("55980");
        assertThat(venta.getPuntosOtorgados()).isEqualTo(559);
        assertThat(venta.getSucursal()).isEqualTo(providencia);
        verify(inventarioService).registrarSalida(alimento, providencia);
        verify(inventarioService).registrarSalida(collar, providencia);
        verify(recompensaService).otorgarPuntos(cliente, 559, "Puntos por compra #50");
    }

    @Test
    @DisplayName("VEN-U02 Un ID repetido cuenta como varias unidades del mismo producto")
    void productosRepetidos() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(sucursalRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(providencia));
        when(productoRepository.findAllById(anyCollection())).thenReturn(List.of(collar));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(i -> i.getArgument(0));

        Venta venta = servicio.realizarVenta(3L, List.of(2L, 2L));

        assertThat(venta.getProductos()).hasSize(2);
        assertThat(venta.getTotal()).isEqualByComparingTo("31980");
        verify(inventarioService, times(2)).registrarSalida(collar, providencia);
    }

    @Test
    @DisplayName("VEN-U03 Una venta sin productos se rechaza")
    void ventaVacia() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        assertThatThrownBy(() -> servicio.realizarVenta(3L, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("entre 1 y 100");
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("VEN-U04 Un producto inexistente cancela la venta completa")
    void productoInexistente() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(sucursalRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(providencia));
        when(productoRepository.findAllById(anyCollection())).thenReturn(List.of(alimento));

        assertThatThrownBy(() -> servicio.realizarVenta(3L, List.of(1L, 99L), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no fueron encontrados");
        verify(ventaRepository, never()).save(any());
        verify(recompensaService, never()).otorgarPuntos(any(), anyInt(), any());
    }

    @Test
    @DisplayName("VEN-U05 Sin stock: la excepcion del inventario detiene la venta y no se otorgan puntos")
    void sinStock() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(sucursalRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(providencia));
        when(productoRepository.findAllById(anyCollection())).thenReturn(List.of(collar));
        doThrow(new IllegalArgumentException("sin stock")).when(inventarioService).registrarSalida(collar, providencia);

        assertThatThrownBy(() -> servicio.realizarVenta(3L, List.of(2L), null)).isInstanceOf(IllegalArgumentException.class);
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("VEN-U06 Cliente o sucursal inexistentes se rechazan")
    void clienteOSucursalInexistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.realizarVenta(99L, List.of(1L), null))
                .hasMessageContaining("Usuario no encontrado");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        when(sucursalRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.realizarVenta(3L, List.of(1L), 9L))
                .hasMessageContaining("Sucursal no encontrada");
    }

    @Test
    @DisplayName("VEN-U07 Puntos: se trunca la fraccion (1 punto por cada $100 completos)")
    void calculoDePuntos() {
        assertThat(VentaServiceImpl.calcularPuntos(new BigDecimal("99"))).isZero();
        assertThat(VentaServiceImpl.calcularPuntos(new BigDecimal("15990"))).isEqualTo(159);
        assertThat(VentaServiceImpl.calcularPuntos(new BigDecimal("100"))).isEqualTo(1);
    }
}
