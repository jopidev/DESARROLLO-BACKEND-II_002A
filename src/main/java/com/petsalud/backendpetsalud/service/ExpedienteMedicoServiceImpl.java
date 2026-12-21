package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.TipoRegistroClinico;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ExpedienteMedicoServiceImpl implements ExpedienteMedicoService {

    private final ExpedienteMedicoRepository expedienteMedicoRepository;
    private final MascotaRepository mascotaRepository;
    private final UsuarioRepository usuarioRepository;

    public ExpedienteMedicoServiceImpl(ExpedienteMedicoRepository expedienteMedicoRepository,
                                       MascotaRepository mascotaRepository, UsuarioRepository usuarioRepository) {
        this.expedienteMedicoRepository = expedienteMedicoRepository;
        this.mascotaRepository = mascotaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public ExpedienteMedico agregarRegistro(Long mascotaId, Long veterinarioId, ExpedienteMedico registro) {
        Mascota mascota = mascotaRepository.findById(mascotaId)
                .orElseThrow(() -> new IllegalArgumentException("Mascota no encontrada"));

        Usuario veterinario = usuarioRepository.findById(veterinarioId)
                .orElseThrow(() -> new IllegalArgumentException("Veterinario no encontrado"));

        registro.setMascota(mascota);
        registro.setVeterinario(veterinario);
        registro.setFecha(LocalDateTime.now());
        if (registro.getTipo() == null) {
            registro.setTipo(TipoRegistroClinico.CONSULTA);
        }
        if (registro.getProximoControl() != null && !registro.getProximoControl().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha del proximo control debe ser futura");
        }
        registro.setRecordatorioEnviado(false);

        return expedienteMedicoRepository.save(registro);
    }

    @Override
    public Optional<ExpedienteMedico> obtenerRegistroPorId(Long id) {
        return expedienteMedicoRepository.findById(id);
    }

    @Override
    public List<ExpedienteMedico> listarRegistrosPorMascota(Long mascotaId) {
        return expedienteMedicoRepository.findByMascotaId(mascotaId);
    }

    @Override
    public void eliminarRegistro(Long id) {
        expedienteMedicoRepository.deleteById(id);
    }

    @Override
    public List<ExpedienteMedico> listarTodosLosRegistros() {
        return expedienteMedicoRepository.findAll();
    }
}
