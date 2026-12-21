package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Sucursal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SucursalRepository extends JpaRepository<Sucursal, Long> {
    /** Casa matriz: sucursal por defecto cuando la venta no indica sucursal. */
    Optional<Sucursal> findFirstByOrderByIdAsc();
}
