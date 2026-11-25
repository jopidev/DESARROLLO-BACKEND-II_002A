package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExpedienteMedico - registros completos y acceso por veterinarios")
class ExpedienteMedicoServiceImplTest {

    @Mock
    private ExpedienteMedicoRepository expedienteMedicoRepository;
    @Mock
    private MascotaRepository mascotaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private ExpedienteMedicoServiceImpl expedienteService;

    private Mascota mascota;
    private Usuario veterinario;
    private Usuario cliente;

    @BeforeEach
    void setUp() {
        cliente = Usuario.builder().id(1L).rol(Rol.CLIENTE).build();
        veterinario = Usuario.builder().id(2L).rol(Rol.VETERINARIO).build();
        mascota = Mascota.builder().id(10L).nombre("Michi").especie("Gato").propietario(cliente).build();
    }

    private ExpedienteMedico registroCompleto() {
        return ExpedienteMedico.builder()
                .descripcion("Consulta por decaimiento")
                .diagnostico("Gastroenteritis leve")
                .tratamiento("Dieta blanda por 5 días")
                .build();
    }

    @Test
    @DisplayName("Agrega un registro completo: asigna mascota, veterinario y fecha de registro")
    void agregarRegistro_exitoso() {
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
        when(expedienteMedicoRepository.save(any(ExpedienteMedico.class))).thenAnswer(inv -> inv.getArgument(0));
        LocalDateTime antes = LocalDateTime.now();

        ExpedienteMedico guardado = expedienteService.agregarRegistro(10L, 2L, registroCompleto());

        assertThat(guardado.getMascota()).isSameAs(mascota);
        assertThat(guardado.getVeterinario()).isSameAs(veterinario);
        assertThat(guardado.getFecha()).isNotNull().isAfterOrEqualTo(antes);
        assertThat(guardado.getDiagnostico()).isEqualTo("Gastroenteritis leve");
        assertThat(guardado.getTratamiento()).isEqualTo("Dieta blanda por 5 días");
        assertThat(guardado.getDescripcion()).isNotBlank();
    }

    @Test
    @DisplayName("Un ADMIN también puede registrar atenciones")
    void agregarRegistro_porAdmin() {
        Usuario admin = Usuario.builder().id(3L).rol(Rol.ADMIN).build();
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(admin));
        when(expedienteMedicoRepository.save(any(ExpedienteMedico.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(expedienteService.agregarRegistro(10L, 3L, registroCompleto()).getVeterinario()).isSameAs(admin);
    }

    @Test
    @DisplayName("Error: la mascota no existe")
    void agregarRegistro_mascotaNoExiste() {
        when(mascotaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(99L, 2L, registroCompleto()));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Error: el veterinario no existe")
    void agregarRegistro_veterinarioNoExiste() {
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 99L, registroCompleto()));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Error: un CLIENTE no puede firmar un registro médico")
    void agregarRegistro_usuarioNoVeterinario() {
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 1L, registroCompleto()));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @ParameterizedTest(name = "Diagnóstico = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Caso límite: el diagnóstico es obligatorio")
    void agregarRegistro_sinDiagnostico(String diagnostico) {
        ExpedienteMedico registro = registroCompleto();
        registro.setDiagnostico(diagnostico);

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 2L, registro));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Caso límite: el registro no puede ser nulo")
    void agregarRegistro_nulo() {
        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 2L, null));
    }

    @Test
    @DisplayName("Obtiene un registro por id")
    void obtenerRegistroPorId() {
        when(expedienteMedicoRepository.findById(5L)).thenReturn(Optional.of(registroCompleto()));

        assertThat(expedienteService.obtenerRegistroPorId(5L)).isPresent();
    }

    @Test
    @DisplayName("Historial: lista todos los registros de una mascota")
    void listarRegistrosPorMascota() {
        ExpedienteMedico r1 = registroCompleto();
        ExpedienteMedico r2 = registroCompleto();
        r1.setMascota(mascota);
        r2.setMascota(mascota);
        when(expedienteMedicoRepository.findByMascotaId(10L)).thenReturn(List.of(r1, r2));

        List<ExpedienteMedico> historial = expedienteService.listarRegistrosPorMascota(10L);

        assertThat(historial).hasSize(2).allMatch(r -> r.getMascota() == mascota);
    }

    @Test
    @DisplayName("Elimina un registro existente")
    void eliminarRegistro_existe() {
        when(expedienteMedicoRepository.existsById(5L)).thenReturn(true);

        expedienteService.eliminarRegistro(5L);

        verify(expedienteMedicoRepository).deleteById(5L);
    }

    @Test
    @DisplayName("Error: eliminar un registro inexistente")
    void eliminarRegistro_noExiste() {
        when(expedienteMedicoRepository.existsById(404L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> expedienteService.eliminarRegistro(404L));
        verify(expedienteMedicoRepository, never()).deleteById(any());
    }
}
