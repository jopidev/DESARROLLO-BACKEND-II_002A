package com.petsalud.backendpetsalud.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@DisplayName("Entidades - consistencia de relaciones Mascota / Cita / Expediente / Venta")
class RelacionesEntidadesTest {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private Usuario propietario;
    private Usuario veterinario;
    private Mascota mascota;
    private Cita cita;
    private ExpedienteMedico expediente;

    @BeforeEach
    void setUp() {
        propietario = Usuario.builder().id(1L).email("dueno@petsalud.cl").password("$2a$10$hashSecreto")
                .rol(Rol.CLIENTE).mascotas(new ArrayList<>()).build();
        veterinario = Usuario.builder().id(2L).email("vet@petsalud.cl").password("$2a$10$otroHash")
                .rol(Rol.VETERINARIO).build();
        mascota = Mascota.builder().id(10L).nombre("Rocky").especie("Perro")
                .fechaNacimiento(LocalDate.of(2022, 5, 1)).propietario(propietario)
                .citas(new ArrayList<>()).expedientesMedicos(new ArrayList<>()).build();
        propietario.getMascotas().add(mascota);

        cita = Cita.builder().id(100L).mascota(mascota).veterinario(veterinario)
                .fechaHora(LocalDateTime.of(2030, 1, 15, 10, 0)).estado("Agendada").build();
        expediente = ExpedienteMedico.builder().id(200L).mascota(mascota).veterinario(veterinario)
                .diagnostico("Otitis").tratamiento("Gotas óticas").build();
        mascota.getCitas().add(cita);
        mascota.getExpedientesMedicos().add(expediente);
    }

    @Test
    @DisplayName("La mascota es consistente con sus citas y fichas clínicas (relación bidireccional)")
    void mascota_consistenteConCitasYExpedientes() {
        assertThat(mascota.getCitas()).allMatch(c -> c.getMascota() == mascota);
        assertThat(mascota.getExpedientesMedicos()).allMatch(e -> e.getMascota() == mascota);
        assertThat(cita.getMascota().getPropietario()).isSameAs(propietario);
        assertThat(propietario.getMascotas()).containsExactly(mascota);
    }

    @Test
    @DisplayName("Defecto Lombok @Data: toString/hashCode no deben entrar en recursión infinita")
    void relacionesBidireccionales_sinRecursion() {
        assertDoesNotThrow(() -> mascota.toString());
        assertDoesNotThrow(() -> mascota.hashCode());
        assertDoesNotThrow(() -> propietario.hashCode());
        assertDoesNotThrow(() -> cita.equals(Cita.builder().build()));
    }

    @Test
    @DisplayName("Serialización JSON de una cita sin ciclos y sin exponer contraseñas")
    void serializacionJson_sinCiclosNiPassword() throws Exception {
        String json = assertDoesNotThrow(() -> mapper.writeValueAsString(cita));

        assertThat(json).contains("Rocky").contains("Agendada");
        assertThat(json).doesNotContain("password").doesNotContain("hashSecreto");
        assertDoesNotThrow(() -> mapper.writeValueAsString(propietario));
    }

    @Test
    @DisplayName("El JSON de registro sí acepta la contraseña (solo escritura)")
    void deserializacionJson_aceptaPassword() throws Exception {
        Usuario u = mapper.readValue("{\"email\":\"a@b.cl\",\"password\":\"clave123\"}", Usuario.class);

        assertThat(u.getPassword()).isEqualTo("clave123");
    }

    @Test
    @DisplayName("Venta vinculada a cliente y productos de distintas categorías")
    void venta_vinculadaAProductos() {
        Producto alimento = Producto.builder().id(1L).nombre("Alimento").categoria("Alimentos")
                .precio(new BigDecimal("12990")).stock(3).build();
        Producto remedio = Producto.builder().id(2L).nombre("Antiparasitario").categoria("Medicamentos")
                .precio(new BigDecimal("8990")).stock(3).build();
        Venta venta = Venta.builder().usuario(propietario).productos(List.of(alimento, remedio))
                .total(new BigDecimal("21980")).build();

        assertThat(venta.getProductos()).extracting(Producto::getCategoria)
                .containsExactly("Alimentos", "Medicamentos");
        assertThat(venta.getUsuario().getRol()).isEqualTo(Rol.CLIENTE);
        assertDoesNotThrow(() -> mapper.writeValueAsString(venta));
    }
}
