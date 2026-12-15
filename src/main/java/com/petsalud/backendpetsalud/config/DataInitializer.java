package com.petsalud.backendpetsalud.config;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de demostracion SOLO para los perfiles dev y test (nunca en produccion).
 * Incluye al menos un registro de cada recurso para poder recorrer los enlaces HATEOAS.
 */
@Component
@Profile({"dev", "test"})
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final MascotaRepository mascotaRepository;
    private final ProductoRepository productoRepository;
    private final CitaRepository citaRepository;
    private final ExpedienteMedicoRepository expedienteRepository;
    private final VentaRepository ventaRepository;
    private final RecompensaRepository recompensaRepository;
    private final NotificacionRepository notificacionRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UsuarioRepository usuarioRepository, MascotaRepository mascotaRepository,
                           ProductoRepository productoRepository, CitaRepository citaRepository,
                           ExpedienteMedicoRepository expedienteRepository, VentaRepository ventaRepository,
                           RecompensaRepository recompensaRepository, NotificacionRepository notificacionRepository,
                           PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.mascotaRepository = mascotaRepository;
        this.productoRepository = productoRepository;
        this.citaRepository = citaRepository;
        this.expedienteRepository = expedienteRepository;
        this.ventaRepository = ventaRepository;
        this.recompensaRepository = recompensaRepository;
        this.notificacionRepository = notificacionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (usuarioRepository.count() > 0) {
            return;
        }
        crear("gerente@petsalud.cl", "Gerente#2025", "Gabriela", "Gerente", Rol.GERENTE);
        Usuario veterinario = crear("empleado@petsalud.cl", "Empleado#2025", "Esteban", "Veterinario", Rol.EMPLEADO);
        Usuario cliente = crear("cliente@petsalud.cl", "Cliente#2025", "Camila", "Cliente", Rol.CLIENTE);
        Usuario cliente2 = crear("cliente2@petsalud.cl", "Cliente#2025", "Carlos", "Cliente", Rol.CLIENTE);
        crear("bloqueo@petsalud.cl", "Bloqueo#2025", "Benito", "Prueba", Rol.CLIENTE);

        Mascota firulais = mascotaRepository.save(Mascota.builder().nombre("Firulais").especie("Perro").raza("Mestizo")
                .fechaNacimiento(LocalDate.of(2020, 5, 10)).sexo("M").propietario(cliente).build());
        mascotaRepository.save(Mascota.builder().nombre("Luna").especie("Gato").raza("Siames")
                .fechaNacimiento(LocalDate.of(2021, 3, 2)).sexo("H").propietario(cliente2).build());

        Producto alimento = productoRepository.save(Producto.builder().nombre("Alimento Premium Perro 15kg")
                .descripcion("Alimento balanceado adulto").precio(new BigDecimal("39990")).stock(20)
                .categoria("Alimentos").build());
        Producto collar = productoRepository.save(Producto.builder().nombre("Collar Antipulgas")
                .descripcion("Proteccion 8 meses").precio(new BigDecimal("15990")).stock(3)
                .categoria("Accesorios").build());

        citaRepository.save(Cita.builder().mascota(firulais).veterinario(veterinario)
                .fechaHora(LocalDateTime.now().plusDays(7).withHour(10).withMinute(30).withSecond(0).withNano(0))
                .motivo("Control anual y vacuna antirrabica").estado("Agendada").build());

        expedienteRepository.save(ExpedienteMedico.builder().mascota(firulais).veterinario(veterinario)
                .fecha(LocalDateTime.now().minusMonths(2)).descripcion("Consulta por picazon en la piel")
                .diagnostico("Dermatitis alergica leve").tratamiento("Antihistaminico por 7 dias").build());

        ventaRepository.save(Venta.builder().usuario(cliente).fecha(LocalDateTime.now().minusDays(3))
                .productos(new ArrayList<>(List.of(alimento, collar)))
                .total(alimento.getPrecio().add(collar.getPrecio())).build());

        recompensaRepository.save(Recompensa.builder().usuario(cliente).puntos(560)
                .descripcion("Puntos por compra de alimento y collar").fecha(LocalDateTime.now().minusDays(3)).build());

        notificacionRepository.save(Notificacion.builder().usuario(cliente).tipo("Recordatorio")
                .mensaje("Recuerda la cita de Firulais la proxima semana").fecha(LocalDateTime.now())
                .leida(false).build());
    }

    private Usuario crear(String email, String password, String nombre, String apellido, Rol rol) {
        return usuarioRepository.save(Usuario.builder()
                .email(email)
                .password(passwordEncoder.encode(password))
                .nombre(nombre)
                .apellido(apellido)
                .rol(rol)
                .build());
    }
}
