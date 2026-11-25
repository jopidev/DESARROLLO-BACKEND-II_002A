package com.petsalud.backendpetsalud.security;

import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Autenticación - carga de usuarios por email")
class UsuarioDetailsServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private UsuarioDetailsService usuarioDetailsService;

    @Test
    @DisplayName("Carga el usuario y expone su rol como autoridad")
    void loadUserByUsername_existe() {
        Usuario vet = Usuario.builder().email("vet@petsalud.cl").password("$2a$10$hash").rol(Rol.VETERINARIO).build();
        when(usuarioRepository.findByEmail("vet@petsalud.cl")).thenReturn(Optional.of(vet));

        UserDetails details = usuarioDetailsService.loadUserByUsername("vet@petsalud.cl");

        assertThat(details.getUsername()).isEqualTo("vet@petsalud.cl");
        assertThat(details.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(details.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("VETERINARIO");
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.isAccountNonExpired()).isTrue();
        assertThat(details.isAccountNonLocked()).isTrue();
        assertThat(details.isCredentialsNonExpired()).isTrue();
    }

    @Test
    @DisplayName("Error: email no registrado")
    void loadUserByUsername_noExiste() {
        when(usuarioRepository.findByEmail("nadie@petsalud.cl")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> usuarioDetailsService.loadUserByUsername("nadie@petsalud.cl"));
    }
}
