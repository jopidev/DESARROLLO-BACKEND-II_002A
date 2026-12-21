package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.exception.ConflictoNegocioException;
import com.petsalud.backendpetsalud.exception.RecursoNoEncontradoException;
import com.petsalud.backendpetsalud.repository.PedidoProveedorRepository;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class InventarioServiceImpl implements InventarioService {

    private static final Logger log = LoggerFactory.getLogger(InventarioServiceImpl.class);

    /** El pedido automatico repone hasta este multiplo del umbral minimo. */
    static final int FACTOR_REPOSICION = 3;

    private final SucursalRepository sucursalRepository;
    private final StockSucursalRepository stockRepository;
    private final PedidoProveedorRepository pedidoRepository;
    private final ProductoRepository productoRepository;

    public InventarioServiceImpl(SucursalRepository sucursalRepository, StockSucursalRepository stockRepository,
                                 PedidoProveedorRepository pedidoRepository, ProductoRepository productoRepository) {
        this.sucursalRepository = sucursalRepository;
        this.stockRepository = stockRepository;
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
    }

    @Override
    public List<Sucursal> listarSucursales() {
        return sucursalRepository.findAll();
    }

    @Override
    public Optional<Sucursal> obtenerSucursal(Long id) {
        return sucursalRepository.findById(id);
    }

    @Override
    public List<StockSucursal> stockPorProducto(Long productoId) {
        return stockRepository.findByProductoId(productoId);
    }

    @Override
    public List<StockSucursal> stockPorSucursal(Long sucursalId) {
        return stockRepository.findBySucursalId(sucursalId);
    }

    @Override
    public List<StockSucursal> stockCritico() {
        return stockRepository.findCriticos();
    }

    @Override
    @Transactional
    public StockSucursal ajustarStock(Long productoId, Long sucursalId, int delta, int umbralMinimo) {
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
        Sucursal sucursal = sucursalRepository.findById(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada"));
        if (umbralMinimo < 0) {
            throw new IllegalArgumentException("El umbral minimo no puede ser negativo");
        }
        StockSucursal stock = stockRepository.findByProductoIdAndSucursalId(productoId, sucursalId)
                .orElseGet(() -> StockSucursal.builder().producto(producto).sucursal(sucursal)
                        .cantidad(0).umbralMinimo(umbralMinimo).build());

        int nuevaCantidad = stock.getCantidad() + delta;
        if (nuevaCantidad < 0) {
            throw new IllegalArgumentException("El ajuste dejaria el stock de la sucursal en negativo");
        }
        stock.setCantidad(nuevaCantidad);
        stock.setUmbralMinimo(umbralMinimo);
        producto.setStock(Math.max(0, producto.getStock() + delta));
        productoRepository.save(producto);
        StockSucursal guardado = stockRepository.save(stock);
        verificarReposicion(guardado);
        return guardado;
    }

    @Override
    @Transactional
    public void registrarSalida(Producto producto, Sucursal sucursal) {
        if (producto.getStock() == null || producto.getStock() <= 0) {
            throw new IllegalArgumentException("El producto " + producto.getNombre() + " no tiene stock disponible");
        }
        Optional<StockSucursal> stockLocal = sucursal == null ? Optional.empty()
                : stockRepository.findByProductoIdAndSucursalId(producto.getId(), sucursal.getId());
        if (stockLocal.isPresent()) {
            StockSucursal stock = stockLocal.get();
            if (stock.getCantidad() <= 0) {
                throw new IllegalArgumentException("El producto " + producto.getNombre()
                        + " no tiene stock en la sucursal " + sucursal.getNombre());
            }
            stock.setCantidad(stock.getCantidad() - 1);
            stockRepository.save(stock);
            verificarReposicion(stock);
        }
        producto.setStock(producto.getStock() - 1);
        productoRepository.save(producto);
    }

    @Override
    public Optional<PedidoProveedor> verificarReposicion(StockSucursal stock) {
        if (!stock.esCritico()) {
            return Optional.empty();
        }
        Long productoId = stock.getProducto().getId();
        Long sucursalId = stock.getSucursal().getId();
        if (pedidoRepository.existsByProductoIdAndSucursalIdAndEstado(productoId, sucursalId, EstadoPedido.PENDIENTE)) {
            return Optional.empty();
        }
        int cantidad = Math.max(1, stock.getUmbralMinimo() * FACTOR_REPOSICION - stock.getCantidad());
        PedidoProveedor pedido = pedidoRepository.save(PedidoProveedor.builder()
                .producto(stock.getProducto())
                .sucursal(stock.getSucursal())
                .proveedor(stock.getProducto().getProveedor())
                .cantidad(cantidad)
                .estado(EstadoPedido.PENDIENTE)
                .automatico(true)
                .fechaCreacion(LocalDateTime.now())
                .build());
        log.info("Pedido automatico #{}: {} x{} para sucursal {}", pedido.getId(),
                stock.getProducto().getNombre(), cantidad, stock.getSucursal().getNombre());
        return Optional.of(pedido);
    }

    @Override
    @Transactional
    public int revisarStockCritico() {
        int creados = 0;
        for (StockSucursal stock : stockRepository.findCriticos()) {
            if (verificarReposicion(stock).isPresent()) {
                creados++;
            }
        }
        return creados;
    }

    @Override
    @Transactional
    public PedidoProveedor crearPedido(Long productoId, Long sucursalId, int cantidad) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad del pedido debe ser mayor a 0");
        }
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
        Sucursal sucursal = sucursalRepository.findById(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada"));
        return pedidoRepository.save(PedidoProveedor.builder()
                .producto(producto)
                .sucursal(sucursal)
                .proveedor(producto.getProveedor())
                .cantidad(cantidad)
                .estado(EstadoPedido.PENDIENTE)
                .automatico(false)
                .fechaCreacion(LocalDateTime.now())
                .build());
    }

    @Override
    @Transactional
    public PedidoProveedor recibirPedido(Long pedidoId) {
        PedidoProveedor pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado"));
        if (pedido.getEstado() != EstadoPedido.PENDIENTE) {
            throw new ConflictoNegocioException("El pedido ya fue " + pedido.getEstado().name().toLowerCase());
        }
        Producto producto = pedido.getProducto();
        StockSucursal stock = stockRepository
                .findByProductoIdAndSucursalId(producto.getId(), pedido.getSucursal().getId())
                .orElseGet(() -> StockSucursal.builder().producto(producto).sucursal(pedido.getSucursal())
                        .cantidad(0).umbralMinimo(0).build());
        stock.setCantidad(stock.getCantidad() + pedido.getCantidad());
        stockRepository.save(stock);
        producto.setStock(producto.getStock() + pedido.getCantidad());
        productoRepository.save(producto);

        pedido.setEstado(EstadoPedido.RECIBIDO);
        pedido.setFechaRecepcion(LocalDateTime.now());
        return pedidoRepository.save(pedido);
    }

    @Override
    public List<PedidoProveedor> listarPedidos(EstadoPedido estado) {
        return estado == null ? pedidoRepository.findAllByOrderByFechaCreacionDesc()
                : pedidoRepository.findByEstadoOrderByFechaCreacionDesc(estado);
    }

    @Override
    public Optional<PedidoProveedor> obtenerPedido(Long id) {
        return pedidoRepository.findById(id);
    }
}
