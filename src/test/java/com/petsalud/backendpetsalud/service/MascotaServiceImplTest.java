package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Mascota - asignación a propietarios y datos del perfil")
class MascotaServiceImplTest {

    @Mock
    private MascotaRepository mascotaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private MascotaServiceImpl mascotaService;

    private Usuario propietario;

    @BeforeEach
    void setUp() {
        propietario = Usuario.builder().id(1L).email("dueno@petsalud.cl").rol(Rol.CLIENTE).build();
    }

    private Mascota nuevaMascota() {
        return Mascota.builder().nombre("Rocky").especie("Perro").raza("Labrador")
                .sexo("M").fechaNacimiento(LocalDate.now().minusYears(2)).build();
    }

    @Test
    @DisplayName("Registra una mascota y la asigna a su propietario")
    void registrarMascota_exitoso() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(propietario));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        Mascota registrada = mascotaService.registrarMascota(nuevaMascota(), 1L);

        assertThat(registrada.getPropietario()).isSameAs(propietario);
        assertThat(registrada.getEspecie()).isEqualTo("Perro");
        assertThat(registrada.getRaza()).isEqualTo("Labrador");
    }

    @Test
    @DisplayName("Error: el propietario no existe")
    void registrarMascota_propietarioNoExiste() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> mascotaService.registrarMascota(nuevaMascota(), 99L));

        assertThat(ex.getMessage()).contains("Propietario no encontrado");
        verify(mascotaRepository, never()).save(any());
    }

    @ParameterizedTest(name = "Nombre = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Caso límite: el nombre es obligatorio")
    void registrarMascota_sinNombre(String nombre) {
        Mascota mascota = nuevaMascota();
        mascota.setNombre(nombre);

        assertThrows(IllegalArgumentException.class, () -> mascotaService.registrarMascota(mascota, 1L));
        verify(mascotaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Caso límite: la especie es obligatoria")
    void registrarMascota_sinEspecie() {
        Mascota mascota = nuevaMascota();
        mascota.setEspecie(null);

        assertThrows(IllegalArgumentException.class, () -> mascotaService.registrarMascota(mascota, 1L));
    }

    @Test
    @DisplayName("Caso límite: la fecha de nacimiento no puede ser futura")
    void registrarMascota_fechaNacimientoFutura() {
        Mascota mascota = nuevaMascota();
        mascota.setFechaNacimiento(LocalDate.now().plusDays(1));

        assertThrows(IllegalArgumentException.class, () -> mascotaService.registrarMascota(mascota, 1L));
        verify(mascotaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un propietario puede tener múltiples mascotas")
    void listarMascotasPorPropietario() {
        Mascota m1 = nuevaMascota();
        Mascota m2 = Mascota.builder().nombre("Luna").especie("Gato").build();
        m1.setPropietario(propietario);
        m2.setPropietario(propietario);
        when(mascotaRepository.findByPropietarioId(1L)).thenReturn(List.of(m1, m2));

        List<Mascota> mascotas = mascotaService.listarMascotasPorPropietario(1L);

        assertThat(mascotas).hasSize(2).allMatch(m -> m.getPropietario() == propietario);
    }

    @Test
    @DisplayName("Obtiene una mascota por id")
    void obtenerMascotaPorId() {
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(nuevaMascota()));

        assertThat(mascotaService.obtenerMascotaPorId(10L)).isPresent();
    }

    @Test
    @DisplayName("Actualiza los datos del perfil sin cambiar el propietario")
    void actualizarMascota_exitoso() {
        Mascota existente = nuevaMascota();
        existente.setId(10L);
        existente.setPropietario(propietario);
        Mascota cambios = Mascota.builder().nombre("Rocky II").especie("Perro").raza("Mestizo")
                .sexo("M").fechaNacimiento(LocalDate.now().minusYears(3)).build();
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(existente));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        Mascota actualizada = mascotaService.actualizarMascota(10L, cambios);

        assertThat(actualizada.getNombre()).isEqualTo("Rocky II");
        assertThat(actualizada.getRaza()).isEqualTo("Mestizo");
        assertThat(actualizada.getPropietario()).isSameAs(propietario);
    }

    @Test
    @DisplayName("Error: actualizar una mascota inexistente")
    void actualizarMascota_noExiste() {
        when(mascotaRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> mascotaService.actualizarMascota(404L, nuevaMascota()));
    }

    @Test
    @DisplayName("Elimina una mascota existente")
    void eliminarMascota_existe() {
        when(mascotaRepository.existsById(10L)).thenReturn(true);

        mascotaService.eliminarMascota(10L);

        verify(mascotaRepository).deleteById(10L);
    }

    @Test
    @DisplayName("Error: eliminar una mascota inexistente")
    void eliminarMascota_noExiste() {
        when(mascotaRepository.existsById(404L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> mascotaService.eliminarMascota(404L));
        verify(mascotaRepository, never()).deleteById(any());
    }
}
