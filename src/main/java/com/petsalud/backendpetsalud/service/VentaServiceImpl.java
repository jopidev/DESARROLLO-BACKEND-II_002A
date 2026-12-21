package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VentaServiceImpl implements VentaService {

    /** Programa de fidelizacion: 1 punto por cada $100 de compra. */
    static final BigDecimal PESOS_POR_PUNTO = new BigDecimal("100");
    static final int MAX_PRODUCTOS = 100;

    private final VentaRepository ventaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursalRepository;
    private final InventarioService inventarioService;
    private final RecompensaService recompensaService;

    public VentaServiceImpl(VentaRepository ventaRepository, UsuarioRepository usuarioRepository,
                            ProductoRepository productoRepository, SucursalRepository sucursalRepository,
                            InventarioService inventarioService, RecompensaService recompensaService) {
        this.ventaRepository = ventaRepository;
        this.usuarioRepository = usuarioRepository;
        this.productoRepository = productoRepository;
        this.sucursalRepository = sucursalRepository;
        this.inventarioService = inventarioService;
        this.recompensaService = recompensaService;
    }

    @Override
    @Transactional
    public Venta realizarVenta(Long usuarioId, List<Long> productosIds, Long sucursalId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        if (productosIds == null || productosIds.isEmpty() || productosIds.size() > MAX_PRODUCTOS) {
            throw new IllegalArgumentException("La venta debe incluir entre 1 y " + MAX_PRODUCTOS + " productos");
        }
        Sucursal sucursal = sucursalId == null
                ? sucursalRepository.findFirstByOrderByIdAsc().orElse(null)
                : sucursalRepository.findById(sucursalId)
                        .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada"));

        // Se admiten productos repetidos (ej: [1, 1] = 2 unidades del producto 1)
        Map<Long, Producto> catalogo = productoRepository.findAllById(new HashSet<>(productosIds)).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));
        List<Producto> vendidos = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Long id : productosIds) {
            Producto producto = catalogo.get(id);
            if (producto == null) {
                throw new IllegalArgumentException("Algunos productos no fueron encontrados");
            }
            inventarioService.registrarSalida(producto, sucursal);
            vendidos.add(producto);
            total = total.add(producto.getPrecio());
        }

        int puntos = calcularPuntos(total);
        Venta venta = ventaRepository.save(Venta.builder()
                .usuario(usuario)
                .productos(vendidos)
                .sucursal(sucursal)
                .total(total)
                .puntosOtorgados(puntos)
                .fecha(LocalDateTime.now())
                .build());
        recompensaService.otorgarPuntos(usuario, puntos, "Puntos por compra #" + venta.getId());
        return venta;
    }

    /** 1 punto por cada $100 (se trunca la fraccion). */
    static int calcularPuntos(BigDecimal total) {
        return total.divide(PESOS_POR_PUNTO, 0, RoundingMode.DOWN).intValue();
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
