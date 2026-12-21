package com.petsalud.backendpetsalud.entity;

import com.petsalud.backendpetsalud.validation.SafeText;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.hateoas.server.core.Relation;

/**
 * Sucursal de la clinica (Region Metropolitana y Region de Valparaiso).
 * Cada sucursal mantiene su propio stock de productos (ver {@link StockSucursal}).
 */
@Entity
@Relation(itemRelation = "sucursal", collectionRelation = "sucursales")
@Table(name = "sucursales")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Sucursal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @SafeText
    @Size(max = 80)
    @Column(nullable = false, unique = true, length = 80)
    private String nombre;

    @SafeText
    @Size(max = 60)
    private String region;

    @SafeText
    @Size(max = 150)
    private String direccion;
}
