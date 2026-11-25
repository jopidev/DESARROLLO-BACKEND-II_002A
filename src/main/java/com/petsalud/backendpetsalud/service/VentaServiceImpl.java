package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VentaServiceImpl implements VentaService {

    /** Programa de recompensas: 1 punto por cada $1.000 de compra. */
    static final BigDecimal MONTO_POR_PUNTO = new BigDecimal("1000");

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private RecompensaRepository recompensaRepository;

    @Override
    @Transactional
    public Venta realizarVenta(Long usuarioId, List<Long> productosIds) {
        if (productosIds == null || productosIds.isEmpty()) {
            throw new IllegalArgumentException("La venta debe incluir al menos un producto");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        // Cantidad solicitada por producto (permite comprar varias unidades del mismo)
        Map<Long, Long> cantidades = productosIds.stream()
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));

        Map<Long, Producto> productos = productoRepository.findAllById(new ArrayList<>(cantidades.keySet())).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));
        if (productos.size() != cantidades.size()) {
            throw new IllegalArgumentException("Algunos productos no fueron encontrados");
        }

        // 1) Validar stock de TODOS los productos antes de modificar cualquiera
        for (Map.Entry<Long, Long> item : cantidades.entrySet()) {
            Producto producto = productos.get(item.getKey());
            if (producto.getStock() == null || producto.getStock() < item.getValue()) {
                throw new IllegalArgumentException("El producto " + producto.getNombre() + " no tiene stock disponible");
            }
        }

        // 2) Descontar stock, calcular total y armar el detalle
        BigDecimal total = BigDecimal.ZERO;
        List<Producto> detalle = new ArrayList<>();
        for (Map.Entry<Long, Long> item : cantidades.entrySet()) {
            Producto producto = productos.get(item.getKey());
            int cantidad = item.getValue().intValue();
            producto.setStock(producto.getStock() - cantidad);
            productoRepository.save(producto);
            total = total.add(producto.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
            for (int i = 0; i < cantidad; i++) {
                detalle.add(producto);
            }
        }

        Venta venta = ventaRepository.save(Venta.builder()
                .usuario(usuario)
                .productos(detalle)
                .total(total)
                .fecha(LocalDateTime.now())
                .build());

        acumularPuntos(usuario, total);
        return venta;
    }

    private void acumularPuntos(Usuario usuario, BigDecimal total) {
        int puntos = total.divide(MONTO_POR_PUNTO, 0, RoundingMode.DOWN).intValue();
        if (puntos > 0) {
            recompensaRepository.save(Recompensa.builder()
                    .usuario(usuario)
                    .puntos(puntos)
                    .descripcion("Puntos por compra")
                    .fecha(LocalDateTime.now())
                    .build());
        }
    }

    @Override
    public Optional<Venta> obtenerVentaPorId(Long id) {
        return ventaRepository.findById(id);
    }

    @Override
    public List<Venta> listarVentasPorUsuario(Long usuarioId) {
        return ventaRepository.findByUsuarioId(usuarioId);
    }

    @Override
    public List<Venta> listarTodasLasVentas() {
        return ventaRepository.findAll();
    }
}
