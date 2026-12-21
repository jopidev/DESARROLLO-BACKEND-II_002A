package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;

import java.util.List;
import java.util.Optional;

/**
 * Control de inventario en tiempo real por sucursal y reposicion automatica a proveedores.
 */
public interface InventarioService {

    List<Sucursal> listarSucursales();

    Optional<Sucursal> obtenerSucursal(Long id);

    List<StockSucursal> stockPorProducto(Long productoId);

    List<StockSucursal> stockPorSucursal(Long sucursalId);

    /** Stock en el umbral minimo o bajo el, en todas las sucursales. */
    List<StockSucursal> stockCritico();

    /**
     * Ajuste manual de stock (ingreso positivo o merma negativa). Mantiene sincronizado
     * el stock total del producto y dispara la reposicion automatica si corresponde.
     */
    StockSucursal ajustarStock(Long productoId, Long sucursalId, int delta, int umbralMinimo);

    /**
     * Descuenta una unidad por venta en la sucursal indicada (o solo del total si la
     * sucursal no maneja el producto) y verifica el umbral de reposicion.
     */
    void registrarSalida(Producto producto, Sucursal sucursal);

    /** Genera un pedido automatico si el stock esta bajo el umbral y no hay otro pendiente. */
    Optional<PedidoProveedor> verificarReposicion(StockSucursal stock);

    /** Recorre todo el stock critico y genera los pedidos que falten. @return pedidos creados */
    int revisarStockCritico();

    PedidoProveedor crearPedido(Long productoId, Long sucursalId, int cantidad);

    /** Marca el pedido como recibido y suma la cantidad al stock de la sucursal. */
    PedidoProveedor recibirPedido(Long pedidoId);

    List<PedidoProveedor> listarPedidos(EstadoPedido estado);

    Optional<PedidoProveedor> obtenerPedido(Long id);
}
