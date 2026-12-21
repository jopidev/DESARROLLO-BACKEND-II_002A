package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Venta;

import java.util.List;
import java.util.Optional;

public interface VentaService {

    /** Venta en la casa matriz (sucursal por defecto). */
    default Venta realizarVenta(Long usuarioId, List<Long> productosIds) {
        return realizarVenta(usuarioId, productosIds, null);
    }

    /**
     * Registra la venta de forma atomica: descuenta stock (total y de la sucursal), calcula el total,
     * otorga puntos de fidelizacion y dispara la reposicion automatica si el stock queda bajo el umbral.
     */
    Venta realizarVenta(Long usuarioId, List<Long> productosIds, Long sucursalId);

    Optional<Venta> obtenerVentaPorId(Long id);

    List<Venta> listarVentasPorUsuario(Long usuarioId);

    List<Venta> listarTodasLasVentas();
}
