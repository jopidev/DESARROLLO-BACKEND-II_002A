package com.petsalud.backendpetsalud.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Reloj inyectable: permite probar la logica dependiente de la fecha con un reloj fijo. */
@Configuration
public class RelojConfig {

    public static final ZoneId ZONA_CHILE = ZoneId.of("America/Santiago");

    @Bean
    public Clock reloj() {
        return Clock.system(ZONA_CHILE);
    }
}
