package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.dto.DatosPersonales;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.exception.RecursoNoEncontradoException;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Derechos del titular segun la Ley 19.628 y la Ley 21.719 de Proteccion de Datos Personales:
 * acceso/portabilidad, rectificacion del consentimiento y supresion (anonimizacion).
 * La informacion clinica de la mascota se conserva anonimizada, desvinculada de datos de contacto.
 */
@Service
public class DatosPersonalesService {

    static final String DOMINIO_ANONIMO = "@anonimo.petsalud.cl";

    private final UsuarioRepository usuarioRepository;
    private final MascotaRepository mascotaRepository;
    private final ExpedienteMedicoRepository expedienteRepository;
    private final VentaRepository ventaRepository;
    private final NotificacionRepository notificacionRepository;
    private final RecompensaService recompensaService;
    private final PasswordEncoder passwordEncoder;

    public DatosPersonalesService(UsuarioRepository usuarioRepository, MascotaRepository mascotaRepository,
                                  ExpedienteMedicoRepository expedienteRepository, VentaRepository ventaRepository,
                                  NotificacionRepository notificacionRepository, RecompensaService recompensaService,
                                  PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.mascotaRepository = mascotaRepository;
        this.expedienteRepository = expedienteRepository;
        this.ventaRepository = ventaRepository;
        this.notificacionRepository = notificacionRepository;
        this.recompensaService = recompensaService;
        this.passwordEncoder = passwordEncoder;
    }

    /** Derecho de acceso y portabilidad: todos los datos del titular en un formato estructurado. */
    @Transactional(readOnly = true)
    public DatosPersonales exportar(Long usuarioId) {
        Usuario u = buscar(usuarioId);
        List<DatosPersonales.MascotaDatos> mascotas = mascotaRepository.findByPropietarioId(usuarioId).stream()
                .map(this::mascota)
                .toList();
        List<DatosPersonales.CompraDatos> compras = ventaRepository.findByUsuarioId(usuarioId).stream()
                .map(v -> new DatosPersonales.CompraDatos(v.getId(), v.getFecha(), v.getTotal(), v.getPuntosOtorgados()))
                .toList();
        return new DatosPersonales(u.getId(), u.getEmail(), u.getNombre(), u.getApellido(), u.getTelefono(),
                u.getDireccion(), u.getRol().name(), u.getConsentimientoDatos(), u.getConsentimientoMarketing(),
                u.getFechaConsentimiento(), mascotas, compras, recompensaService.totalPuntos(usuarioId),
                notificacionRepository.findByUsuarioId(usuarioId).size(), LocalDateTime.now());
    }

    private DatosPersonales.MascotaDatos mascota(Mascota m) {
        List<DatosPersonales.RegistroClinicoDatos> historial = expedienteRepository.findByMascotaId(m.getId()).stream()
                .map(this::registro)
                .toList();
        return new DatosPersonales.MascotaDatos(m.getId(), m.getNombre(), m.getEspecie(), m.getRaza(),
                m.getFechaNacimiento(), historial);
    }

    private DatosPersonales.RegistroClinicoDatos registro(ExpedienteMedico e) {
        return new DatosPersonales.RegistroClinicoDatos(e.getFecha(), e.getTipo() == null ? null : e.getTipo().name(),
                e.getDiagnostico(), e.getTratamiento(), e.getProximoControl());
    }

    /** Revocar u otorgar el consentimiento para comunicaciones comerciales. */
    @Transactional
    public Usuario actualizarConsentimientoMarketing(Long usuarioId, boolean acepta) {
        Usuario u = buscar(usuarioId);
        u.setConsentimientoMarketing(acepta);
        u.setFechaConsentimiento(LocalDateTime.now());
        return usuarioRepository.save(u);
    }

    /**
     * Derecho de supresion: anonimiza los datos de contacto, invalida la contrasena y desactiva la cuenta.
     * Los JWT emitidos dejan de ser validos porque el email (subject del token) ya no existe.
     */
    @Transactional
    public void suprimirCuenta(Long usuarioId) {
        Usuario u = buscar(usuarioId);
        u.setEmail("eliminado-" + u.getId() + DOMINIO_ANONIMO);
        u.setNombre("Titular");
        u.setApellido("Eliminado");
        u.setTelefono(null);
        u.setDireccion(null);
        u.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        u.setConsentimientoMarketing(false);
        u.setActivo(false);
        usuarioRepository.save(u);
    }

    private Usuario buscar(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }
}
