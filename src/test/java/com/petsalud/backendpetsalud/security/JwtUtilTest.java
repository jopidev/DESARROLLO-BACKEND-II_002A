package com.petsalud.backendpetsalud.security;

import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pruebas unitarias de JwtUtil sin levantar Spring: firma, emisor, expiracion y clave minima. */
class JwtUtilTest {

    private static final String CLAVE = Base64.getEncoder()
            .encodeToString("clave-de-pruebas-unitarias-petsalud-256-bits!!".getBytes());
    private static final String OTRA_CLAVE = Base64.getEncoder()
            .encodeToString("otra-clave-distinta-para-firmar-tokens-falsos!!".getBytes());

    private final JwtUtil jwt = new JwtUtil(CLAVE, 900_000, "petsalud-backend");

    private UsuarioDetails gerente() {
        return new UsuarioDetails(Usuario.builder().id(1L).email("gerente@petsalud.cl").password("x").rol(Rol.GERENTE).build());
    }

    @Test
    @DisplayName("JWT-U01 El token valido contiene email, emisor y rol")
    void tokenValido() {
        Claims claims = jwt.validarToken(jwt.generarToken(gerente()));
        assertThat(claims.getSubject()).isEqualTo("gerente@petsalud.cl");
        assertThat(claims.getIssuer()).isEqualTo("petsalud-backend");
        assertThat(claims.get("roles", List.class)).containsExactly("ROLE_GERENTE");
        assertThat(claims.getId()).isNotBlank();
    }

    @Test
    @DisplayName("JWT-U02 Un token expirado se rechaza")
    void tokenExpirado() {
        String token = jwt.generarToken(gerente(), -60_000); // expiro hace 1 minuto (> 30 s de tolerancia)
        assertThatThrownBy(() -> jwt.validarToken(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("JWT-U03 Un token firmado con otra clave o de otro emisor se rechaza")
    void firmaOEmisorIncorrectos() {
        String ajeno = new JwtUtil(OTRA_CLAVE, 900_000, "petsalud-backend").generarToken(gerente());
        assertThatThrownBy(() -> jwt.validarToken(ajeno)).isInstanceOf(JwtException.class);

        String otroEmisor = new JwtUtil(CLAVE, 900_000, "atacante").generarToken(gerente());
        assertThatThrownBy(() -> jwt.validarToken(otroEmisor)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("JWT-U04 Una clave de menos de 256 bits impide iniciar la aplicacion")
    void claveCorta() {
        String corta = Base64.getEncoder().encodeToString("corta".getBytes());
        assertThatThrownBy(() -> new JwtUtil(corta, 1000, "x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("JWT-U05 Una cuenta suprimida (inactiva) no queda habilitada para autenticarse")
    void cuentaInactiva() {
        UsuarioDetails inactivo = new UsuarioDetails(Usuario.builder().id(9L).email("x@petsalud.cl").password("x")
                .rol(Rol.CLIENTE).activo(false).build());
        assertThat(inactivo.isEnabled()).isFalse();
        assertThat(gerente().isEnabled()).isTrue();
    }
}
