package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.StockSucursal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StockSucursalRepository extends JpaRepository<StockSucursal, Long> {
    List<StockSucursal> findByProductoId(Long productoId);

    List<StockSucursal> findBySucursalId(Long sucursalId);

    Optional<StockSucursal> findByProductoIdAndSucursalId(Long productoId, Long sucursalId);

    /** Registros en el umbral minimo o bajo el (requieren reposicion). */
    @Query("select s from StockSucursal s where s.cantidad <= s.umbralMinimo")
    List<StockSucursal> findCriticos();
}
