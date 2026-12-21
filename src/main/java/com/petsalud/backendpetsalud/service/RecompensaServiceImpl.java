package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class RecompensaServiceImpl implements RecompensaService {

    private final RecompensaRepository recompensaRepository;
    private final UsuarioRepository usuarioRepository;

    public RecompensaServiceImpl(RecompensaRepository recompensaRepository, UsuarioRepository usuarioRepository) {
        this.recompensaRepository = recompensaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public Recompensa agregarRecompensa(Long usuarioId, Recompensa recompensa) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        recompensa.setUsuario(usuario);
        recompensa.setFecha(LocalDateTime.now());
        return recompensaRepository.save(recompensa);
    }

    @Override
    public Optional<Recompensa> otorgarPuntos(Usuario usuario, int puntos, String descripcion) {
        if (usuario == null || puntos <= 0) {
            return Optional.empty();
        }
        return Optional.of(recompensaRepository.save(Recompensa.builder()
                .usuario(usuario)
                .puntos(puntos)
                .descripcion(descripcion)
                .fecha(LocalDateTime.now())
                .build()));
    }

    @Override
    public int totalPuntos(Long usuarioId) {
        return recompensaRepository.findByUsuarioId(usuarioId).stream()
                .mapToInt(r -> r.getPuntos() == null ? 0 : r.getPuntos())
                .sum();
    }

    @Override
    public Optional<Recompensa> obtenerRecompensaPorId(Long id) {
        return recompensaRepository.findById(id);
    }

    @Override
    public List<Recompensa> listarRecompensasPorUsuario(Long usuarioId) {
        return recompensaRepository.findByUsuarioId(usuarioId);
    }

    @Override
    public void eliminarRecompensa(Long id) {
        recompensaRepository.deleteById(id);
    }

    @Override
    public List<Recompensa> listarTodasLasRecompensas() {
        return recompensaRepository.findAll();
    }
}
