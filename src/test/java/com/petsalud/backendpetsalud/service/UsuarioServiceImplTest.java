package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Usuario - registro y gestión de perfiles")
class UsuarioServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioServiceImpl usuarioService;

    private Usuario nuevoUsuario() {
        return Usuario.builder().email("ana@petsalud.cl").password("clave123")
                .nombre("Ana").rol(Rol.CLIENTE).build();
    }

    @Test
    @DisplayName("Seguridad: la contraseña se guarda cifrada (BCrypt), nunca en texto plano")
    void registrarUsuario_cifraPassword() {
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("clave123")).thenReturn("$2a$10$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario registrado = usuarioService.registrarUsuario(nuevoUsuario());

        assertThat(registrado.getPassword()).isEqualTo("$2a$10$hash").isNotEqualTo("clave123");
    }

    @Test
    @DisplayName("Seguridad: el registro público siempre crea CLIENTE (no permite autoasignarse ADMIN)")
    void registrarUsuario_noPermiteEscalarPrivilegios() {
        Usuario u = nuevoUsuario();
        u.setRol(Rol.ADMIN);
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("clave123")).thenReturn("$2a$10$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(usuarioService.registrarUsuario(u).getRol()).isEqualTo(Rol.CLIENTE);
    }

    @Test
    @DisplayName("Error: email ya registrado")
    void registrarUsuario_emailDuplicado() {
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.of(nuevoUsuario()));

        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrarUsuario(nuevoUsuario()));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Actualiza datos de contacto sin tocar email ni contraseña")
    void actualizarUsuario() {
        Usuario existente = nuevoUsuario();
        Usuario cambios = Usuario.builder().nombre("Ana María").telefono("+56911112222")
                .email("otro@mail.cl").password("hackeada").build();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario actualizado = usuarioService.actualizarUsuario(1L, cambios);

        assertThat(actualizado.getNombre()).isEqualTo("Ana María");
        assertThat(actualizado.getEmail()).isEqualTo("ana@petsalud.cl");
        assertThat(actualizado.getPassword()).isEqualTo("clave123");
    }

    @Test
    @DisplayName("Error: actualizar usuario inexistente")
    void actualizarUsuario_noExiste() {
        when(usuarioRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> usuarioService.actualizarUsuario(404L, nuevoUsuario()));
    }

    @Test
    @DisplayName("Consultas por id, email, listado y eliminación")
    void consultas() {
        Usuario u = nuevoUsuario();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(u));
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.of(u));
        when(usuarioRepository.findAll()).thenReturn(List.of(u));

        assertThat(usuarioService.obtenerUsuarioPorId(1L)).contains(u);
        assertThat(usuarioService.obtenerUsuarioPorEmail("ana@petsalud.cl")).contains(u);
        assertThat(usuarioService.listarUsuarios()).hasSize(1);
        usuarioService.eliminarUsuario(1L);
        verify(usuarioRepository).deleteById(1L);
    }
}
