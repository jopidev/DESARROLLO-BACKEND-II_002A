package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Venta - transacciones, vínculo con productos y control de stock")
class VentaServiceImplTest {

    @Mock
    private VentaRepository ventaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private RecompensaRepository recompensaRepository;

    @InjectMocks
    private VentaServiceImpl ventaService;

    private Usuario cliente;
    private Producto alimento;
    private Producto collar;

    @BeforeEach
    void setUp() {
        cliente = Usuario.builder().id(1L).rol(Rol.CLIENTE).build();
        alimento = Producto.builder().id(1L).nombre("Alimento 3kg").categoria("Alimentos")
                .precio(new BigDecimal("12990")).stock(5).build();
        collar = Producto.builder().id(2L).nombre("Collar").categoria("Accesorios")
                .precio(new BigDecimal("4990")).stock(1).build();
    }

    @Test
    @DisplayName("Registra la venta: asocia cliente y productos, calcula total y descuenta stock")
    void realizarVenta_exitosa() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(any())).thenReturn(List.of(alimento, collar));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

        Venta venta = ventaService.realizarVenta(1L, List.of(1L, 2L));

        assertThat(venta.getUsuario()).isSameAs(cliente);
        assertThat(venta.getProductos()).containsExactlyInAnyOrder(alimento, collar);
        assertThat(venta.getTotal()).isEqualByComparingTo("17980");
        assertThat(venta.getFecha()).isNotNull();
        assertThat(alimento.getStock()).isEqualTo(4);
        assertThat(collar.getStock()).isZero();
    }

    @Test
    @DisplayName("Recompensas: la compra acumula 1 punto por cada $1.000")
    void realizarVenta_acumulaPuntos() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(any())).thenReturn(List.of(alimento, collar));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

        ventaService.realizarVenta(1L, List.of(1L, 2L));

        ArgumentCaptor<Recompensa> captor = ArgumentCaptor.forClass(Recompensa.class);
        verify(recompensaRepository).save(captor.capture());
        assertThat(captor.getValue().getPuntos()).isEqualTo(17);
        assertThat(captor.getValue().getUsuario()).isSameAs(cliente);
    }

    @Test
    @DisplayName("Caso límite: comprar 2 unidades del mismo producto")
    void realizarVenta_productoRepetido() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(any())).thenReturn(List.of(alimento));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

        Venta venta = ventaService.realizarVenta(1L, List.of(1L, 1L));

        assertThat(venta.getTotal()).isEqualByComparingTo("25980");
        assertThat(alimento.getStock()).isEqualTo(3);
    }

    @Test
    @DisplayName("Caso límite: unidades repetidas que superan el stock")
    void realizarVenta_repetidoSuperaStock() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(any())).thenReturn(List.of(collar));

        assertThrows(IllegalArgumentException.class, () -> ventaService.realizarVenta(1L, List.of(2L, 2L)));
        assertThat(collar.getStock()).isEqualTo(1);
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Error: sin stock no se registra la venta ni se modifica el stock de otros productos")
    void realizarVenta_sinStock_noModificaNada() {
        Producto agotado = Producto.builder().id(3L).nombre("Antiparasitario").precio(new BigDecimal("8990")).stock(0).build();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(any())).thenReturn(List.of(alimento, agotado));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(1L, List.of(1L, 3L)));

        assertThat(ex.getMessage()).contains("Antiparasitario");
        assertThat(alimento.getStock()).isEqualTo(5);
        verify(productoRepository, never()).save(any());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Error: el usuario no existe")
    void realizarVenta_usuarioNoExiste() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> ventaService.realizarVenta(99L, List.of(1L)));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Error: algún producto no existe")
    void realizarVenta_productoNoExiste() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(any())).thenReturn(List.of(alimento));

        assertThrows(IllegalArgumentException.class, () -> ventaService.realizarVenta(1L, List.of(1L, 77L)));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Caso límite: no se permite una venta sin productos")
    void realizarVenta_listaVacia() {
        assertThrows(IllegalArgumentException.class, () -> ventaService.realizarVenta(1L, new ArrayList<>()));
        assertThrows(IllegalArgumentException.class, () -> ventaService.realizarVenta(1L, null));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Consulta ventas por id, por usuario y totales")
    void consultasDeVentas() {
        Venta venta = Venta.builder().id(50L).usuario(cliente).total(new BigDecimal("12990")).build();
        when(ventaRepository.findById(50L)).thenReturn(Optional.of(venta));
        when(ventaRepository.findByUsuarioId(1L)).thenReturn(List.of(venta));
        when(ventaRepository.findAll()).thenReturn(List.of(venta));

        assertThat(ventaService.obtenerVentaPorId(50L)).contains(venta);
        assertThat(ventaService.listarVentasPorUsuario(1L)).containsExactly(venta);
        assertThat(ventaService.listarTodasLasVentas()).hasSize(1);
    }
}
