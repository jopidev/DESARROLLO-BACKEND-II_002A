package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Producto - inventario y categorías")
class ProductoServiceImplTest {

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private ProductoServiceImpl productoService;

    private Producto producto(String nombre, int stock) {
        return Producto.builder().nombre(nombre).categoria("Medicamentos")
                .precio(new BigDecimal("5990")).stock(stock).build();
    }

    @Test
    @DisplayName("Agrega un producto nuevo")
    void agregarProducto_exitoso() {
        Producto p = producto("Vacuna triple", 10);
        when(productoRepository.findByNombre("Vacuna triple")).thenReturn(Optional.empty());
        when(productoRepository.save(p)).thenReturn(p);

        assertThat(productoService.agregarProducto(p)).isSameAs(p);
    }

    @Test
    @DisplayName("Error: no permite productos con nombre duplicado")
    void agregarProducto_duplicado() {
        Producto p = producto("Vacuna triple", 10);
        when(productoRepository.findByNombre("Vacuna triple")).thenReturn(Optional.of(p));

        assertThrows(IllegalArgumentException.class, () -> productoService.agregarProducto(p));
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Actualiza un producto existente")
    void actualizarProducto_exitoso() {
        Producto existente = producto("Collar", 2);
        Producto cambios = producto("Collar reflectante", 8);
        when(productoRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        Producto actualizado = productoService.actualizarProducto(1L, cambios);

        assertThat(actualizado.getNombre()).isEqualTo("Collar reflectante");
        assertThat(actualizado.getStock()).isEqualTo(8);
    }

    @Test
    @DisplayName("Error: actualizar un producto inexistente")
    void actualizarProducto_noExiste() {
        when(productoRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> productoService.actualizarProducto(404L, producto("X", 1)));
    }

    @Test
    @DisplayName("Alerta de reabastecimiento: lista productos con stock bajo el umbral")
    void listarProductosConStockBajo() {
        when(productoRepository.findByStockLessThan(3)).thenReturn(List.of(producto("Antipulgas", 1)));

        assertThat(productoService.listarProductosConStockBajo(3)).allMatch(p -> p.getStock() < 3);
    }

    @Test
    @DisplayName("Consultas: por id, todos, por categoría y eliminación")
    void consultasYEliminacion() {
        Producto p = producto("Antipulgas", 4);
        when(productoRepository.findById(1L)).thenReturn(Optional.of(p));
        when(productoRepository.findAll()).thenReturn(List.of(p));
        when(productoRepository.findByCategoria("Medicamentos")).thenReturn(List.of(p));

        assertThat(productoService.obtenerProductoPorId(1L)).contains(p);
        assertThat(productoService.listarProductos()).hasSize(1);
        assertThat(productoService.listarProductosPorCategoria("Medicamentos")).containsExactly(p);
        productoService.eliminarProducto(1L);
        verify(productoRepository).deleteById(1L);
    }
}
