package com.petsalud.backendpetsalud.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String VETERINARIO = "VETERINARIO";

    @Autowired
    private UsuarioDetailsService usuarioDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // API REST stateless con HTTP Basic: no hay sesión ni cookie que proteger con CSRF
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        // Público
                        .requestMatchers(HttpMethod.POST, "/api/usuarios/registro").permitAll()
                        // Fichas clínicas: información sensible, solo personal clínico
                        .requestMatchers("/api/expedientes/**").hasAnyAuthority(VETERINARIO, ADMIN)
                        // Citas: el cliente agenda/consulta; el personal gestiona estados y agendas
                        .requestMatchers(HttpMethod.PUT, "/api/citas/*/estado").hasAnyAuthority(VETERINARIO, ADMIN)
                        .requestMatchers("/api/citas/veterinario/**", "/api/citas/entre-fechas").hasAnyAuthority(VETERINARIO, ADMIN)
                        // Usuarios: listar y eliminar es administrativo
                        .requestMatchers(HttpMethod.GET, "/api/usuarios").hasAuthority(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/usuarios/**").hasAuthority(ADMIN)
                        // Productos: todos ven el catálogo, solo ADMIN gestiona inventario
                        .requestMatchers(HttpMethod.GET, "/api/productos/**").authenticated()
                        .requestMatchers("/api/productos/**").hasAuthority(ADMIN)
                        // Ventas: el listado global es administrativo
                        .requestMatchers(HttpMethod.GET, "/api/ventas").hasAuthority(ADMIN)
                        // Notificaciones y recompensas: solo ADMIN las emite o elimina
                        .requestMatchers(HttpMethod.POST, "/api/notificaciones/**", "/api/recompensas/**").hasAuthority(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/recompensas/**").hasAuthority(ADMIN)
                        .anyRequest().authenticated()
                )
                .userDetailsService(usuarioDetailsService)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(withDefaults());

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
