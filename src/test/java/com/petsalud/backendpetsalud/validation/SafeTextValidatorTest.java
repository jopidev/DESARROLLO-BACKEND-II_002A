package com.petsalud.backendpetsalud.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Pruebas unitarias del validador anti-XSS @SafeText. */
class SafeTextValidatorTest {

    private final SafeTextValidator validador = new SafeTextValidator();

    @ParameterizedTest(name = "rechaza: {0}")
    @DisplayName("XSS-U01 Rechaza etiquetas, manejadores de eventos y esquemas peligrosos")
    @ValueSource(strings = {"<script>alert(1)</script>", "<img src=x onerror=alert(1)>", "javascript:alert(1)",
            "texto onclick = robar()", "%3Cscript%3E", "&#60;script&#62;", "data:text/html,hola"})
    void rechazaPeligrosos(String entrada) {
        assertThat(validador.isValid(entrada, null)).isFalse();
    }

    @ParameterizedTest(name = "acepta: {0}")
    @DisplayName("XSS-U02 Acepta texto normal en espanol y valores nulos")
    @NullSource
    @ValueSource(strings = {"Control anual y vacuna antirrabica", "Alimento Premium 15kg", "Mestizo, 5 anos", "O'Higgins"})
    void aceptaTextoNormal(String entrada) {
        assertThat(validador.isValid(entrada, null)).isTrue();
    }
}
