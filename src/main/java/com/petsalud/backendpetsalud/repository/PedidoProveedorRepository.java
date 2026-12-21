package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PedidoProveedorRepository extends JpaRepository<PedidoProveedor, Long> {
    List<PedidoProveedor> findByEstadoOrderByFechaCreacionDesc(EstadoPedido estado);

    List<PedidoProveedor> findAllByOrderByFechaCreacionDesc();

    /** Evita generar un segundo pedido automatico mientras hay uno pendiente. */
    boolean existsByProductoIdAndSucursalIdAndEstado(Long productoId, Long sucursalId, EstadoPedido estado);
}
