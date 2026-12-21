package com.petsalud.backendpetsalud.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.petsalud.backendpetsalud.validation.SafeText;
import jakarta.persistence.*;
import org.springframework.hateoas.server.core.Relation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Relation(itemRelation = "expediente", collectionRelation = "expedientes")
@Table(name = "expedientes_medicos")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpedienteMedico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime fecha;

    @NotBlank
    @SafeText
    @Size(max = 1000)
    @Column(length = 1000)
    private String descripcion;

    @SafeText
    @Size(max = 500)
    @Column(length = 500)
    private String diagnostico;

    @SafeText
    @Size(max = 500)
    @Column(length = 500)
    private String tratamiento;

    /** Tipo de registro: consulta, vacuna, desparasitacion, control, laboratorio o cirugia. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TipoRegistroClinico tipo;

    @SafeText
    @Size(max = 1000)
    @Column(length = 1000)
    private String resultadoLaboratorio;

    /** Fecha del proximo control/vacuna; genera un recordatorio automatico 7 dias antes. */
    private LocalDate proximoControl;

    @JsonIgnore
    private Boolean recordatorioEnviado;

    // Relaciones
    @ManyToOne
    @JoinColumn(name = "mascota_id")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Mascota mascota;

    @ManyToOne
    @JoinColumn(name = "veterinario_id")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @JsonIgnoreProperties({"telefono", "direccion", "hibernateLazyInitializer", "handler"})
    private Usuario veterinario;
}
