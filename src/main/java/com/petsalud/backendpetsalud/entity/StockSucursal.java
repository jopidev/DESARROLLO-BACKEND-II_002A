package com.petsalud.backendpetsalud.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.hateoas.server.core.Relation;

/**
 * Stock de un producto en una sucursal. Cuando la cantidad llega al umbral minimo
 * se genera automaticamente un pedido al proveedor.
 * El campo version activa el bloqueo optimista: dos ventas simultaneas no pueden
 * descontar el mismo stock (la segunda recibe 409 y debe reintentar).
 */
@Entity
@Relation(itemRelation = "stock", collectionRelation = "stock")
@Table(name = "stock_sucursal",
        uniqueConstraints = @UniqueConstraint(columnNames = {"producto_id", "sucursal_id"}))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockSucursal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sucursal_id")
    private Sucursal sucursal;

    @NotNull
    @PositiveOrZero
    private Integer cantidad;

    @NotNull
    @PositiveOrZero
    private Integer umbralMinimo;

    @Version
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long version;

    /** true si el stock esta en el umbral o por debajo (requiere reposicion). */
    @JsonProperty(value = "critico", access = JsonProperty.Access.READ_ONLY)
    public boolean esCritico() {
        return cantidad != null && umbralMinimo != null && cantidad <= umbralMinimo;
    }
}
