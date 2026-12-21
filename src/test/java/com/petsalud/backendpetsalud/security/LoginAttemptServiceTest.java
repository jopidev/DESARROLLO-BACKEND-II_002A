package com.petsalud.backendpetsalud.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Pruebas unitarias de la proteccion contra fuerza bruta. */
class LoginAttemptServiceTest {

    private final LoginAttemptService servicio = new LoginAttemptService();

    @Test
    @DisplayName("BRU-U01 La cuenta se bloquea exactamente al quinto intento fallido")
    void bloqueoAlQuintoIntento() {
        for (int i = 1; i < LoginAttemptService.MAX_INTENTOS; i++) {
            assertThat(servicio.loginFallido("a@petsalud.cl")).isFalse();
        }
        assertThat(servicio.loginFallido("a@petsalud.cl")).isTrue();
        assertThat(servicio.estaBloqueado("a@petsalud.cl")).isTrue();
        assertThat(servicio.estaBloqueado("otro@petsalud.cl")).isFalse();
    }

    @Test
    @DisplayName("BRU-U02 Un login exitoso reinicia el contador de fallos")
    void exitoReinicia() {
        servicio.loginFallido("b@petsalud.cl");
        servicio.loginFallido("b@petsalud.cl");
        servicio.loginExitoso("b@petsalud.cl");
        for (int i = 1; i < LoginAttemptService.MAX_INTENTOS; i++) {
            servicio.loginFallido("b@petsalud.cl");
        }
        assertThat(servicio.estaBloqueado("b@petsalud.cl")).isFalse();
    }
}
