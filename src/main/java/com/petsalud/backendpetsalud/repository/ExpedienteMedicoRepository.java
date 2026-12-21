package com.petsalud.backendpetsalud.repository;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface ExpedienteMedicoRepository extends JpaRepository<ExpedienteMedico, Long> {
    List<ExpedienteMedico> findByMascotaId(Long mascotaId);

    /** Controles/vacunas programados en el rango (para recordatorios automaticos). */
    List<ExpedienteMedico> findByProximoControlBetween(LocalDate desde, LocalDate hasta);
}
