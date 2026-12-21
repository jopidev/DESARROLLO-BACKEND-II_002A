package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    /** Destinatarios de campanas: clientes activos que aceptaron comunicaciones comerciales. */
    List<Usuario> findByRolAndActivoTrueAndConsentimientoMarketingTrue(Rol rol);
}
