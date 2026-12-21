package com.petsalud.backendpetsalud.entity;

import com.petsalud.backendpetsalud.validation.SafeText;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.hateoas.server.core.Relation;

/** Proveedor al que se emiten los pedidos de reposicion (ej: Royal Canin, Elanco). */
@Entity
@Relation(itemRelation = "proveedor", collectionRelation = "proveedores")
@Table(name = "proveedores")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @SafeText
    @Size(max = 100)
    private String nombre;

    @Email
    @Size(max = 120)
    private String email;

    @Size(max = 20)
    private String telefono;
}
