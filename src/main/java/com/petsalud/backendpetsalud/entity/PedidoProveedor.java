package com.petsalud.backendpetsalud.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;

/** Pedido de reposicion de stock a un proveedor (automatico o manual). */
@Entity
@Relation(itemRelation = "pedido", collectionRelation = "pedidos")
@Table(name = "pedidos_proveedor")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PedidoProveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sucursal_id")
    private Sucursal sucursal;

    @ManyToOne
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    @Positive
    private Integer cantidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPedido estado;

    /** true si lo genero el sistema al detectar stock bajo el umbral. */
    private Boolean automatico;

    private LocalDateTime fechaCreacion;

    private LocalDateTime fechaRecepcion;
}
