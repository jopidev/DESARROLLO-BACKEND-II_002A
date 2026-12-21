package com.petsalud.backendpetsalud.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.petsalud.backendpetsalud.validation.SafeText;
import jakarta.persistence.*;
import org.springframework.hateoas.server.core.Relation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Relation(itemRelation = "producto", collectionRelation = "productos")
@Table(name = "productos")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @SafeText
    @Size(max = 100)
    private String nombre;

    @SafeText
    @Size(max = 500)
    @Column(length = 500)
    private String descripcion;

    @NotNull
    @PositiveOrZero
    private BigDecimal precio;

    /** Stock total: suma del stock de todas las sucursales. */
    @NotNull
    @PositiveOrZero
    private Integer stock;

    @SafeText
    @Size(max = 50)
    private String categoria;

    /** Proveedor que abastece el producto (destino de los pedidos automaticos). */
    @ManyToOne
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    /** Bloqueo optimista: evita que dos ventas concurrentes sobrescriban el stock. */
    @Version
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long version;
}
