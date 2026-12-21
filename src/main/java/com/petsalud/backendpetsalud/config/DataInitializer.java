package com.petsalud.backendpetsalud.config;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.EstadoPedido;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Notificacion;
import com.petsalud.backendpetsalud.entity.PedidoProveedor;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Proveedor;
import com.petsalud.backendpetsalud.entity.Recompensa;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.StockSucursal;
import com.petsalud.backendpetsalud.entity.Sucursal;
import com.petsalud.backendpetsalud.entity.TipoRegistroClinico;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.NotificacionRepository;
import com.petsalud.backendpetsalud.repository.PedidoProveedorRepository;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.ProveedorRepository;
import com.petsalud.backendpetsalud.repository.RecompensaRepository;
import com.petsalud.backendpetsalud.repository.StockSucursalRepository;
import com.petsalud.backendpetsalud.repository.SucursalRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de demostracion SOLO para los perfiles dev y test (nunca en produccion).
 * Incluye al menos un registro de cada recurso para recorrer los enlaces HATEOAS y
 * escenarios listos para los procesos automaticos (stock critico y recordatorios proximos).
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
    private final SucursalRepository sucursalRepository;
    private final ProveedorRepository proveedorRepository;
    private final StockSucursalRepository stockRepository;
    private final PedidoProveedorRepository pedidoRepository;
    private final PasswordEncoder passwordEncoder;

    @SuppressWarnings("java:S107") // inicializador de datos: recibe todos los repositorios a sembrar
    public DataInitializer(UsuarioRepository usuarioRepository, MascotaRepository mascotaRepository,
                           ProductoRepository productoRepository, CitaRepository citaRepository,
                           ExpedienteMedicoRepository expedienteRepository, VentaRepository ventaRepository,
                           RecompensaRepository recompensaRepository, NotificacionRepository notificacionRepository,
                           SucursalRepository sucursalRepository, ProveedorRepository proveedorRepository,
                           StockSucursalRepository stockRepository, PedidoProveedorRepository pedidoRepository,
                           PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.mascotaRepository = mascotaRepository;
        this.productoRepository = productoRepository;
        this.citaRepository = citaRepository;
        this.expedienteRepository = expedienteRepository;
        this.ventaRepository = ventaRepository;
        this.recompensaRepository = recompensaRepository;
        this.notificacionRepository = notificacionRepository;
        this.sucursalRepository = sucursalRepository;
        this.proveedorRepository = proveedorRepository;
        this.stockRepository = stockRepository;
        this.pedidoRepository = pedidoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (usuarioRepository.count() > 0) {
            return;
        }
        // ---------------- usuarios (consentimiento comercial: cliente si, cliente2 no)
        crear("gerente@petsalud.cl", "Gerente#2025", "Gabriela", "Gerente", Rol.GERENTE, null);
        Usuario veterinario = crear("empleado@petsalud.cl", "Empleado#2025", "Esteban", "Veterinario", Rol.EMPLEADO, null);
        Usuario cliente = crear("cliente@petsalud.cl", "Cliente#2025", "Camila", "Cliente", Rol.CLIENTE, true);
        Usuario cliente2 = crear("cliente2@petsalud.cl", "Cliente#2025", "Carlos", "Cliente", Rol.CLIENTE, false);
        crear("bloqueo@petsalud.cl", "Bloqueo#2025", "Benito", "Prueba", Rol.CLIENTE, false);

        // ---------------- mascotas
        Mascota firulais = mascotaRepository.save(Mascota.builder().nombre("Firulais").especie("Perro").raza("Mestizo")
                .fechaNacimiento(LocalDate.of(2020, 5, 10)).sexo("M").propietario(cliente).build());
        Mascota luna = mascotaRepository.save(Mascota.builder().nombre("Luna").especie("Gato").raza("Siames")
                .fechaNacimiento(LocalDate.of(2021, 3, 2)).sexo("H").propietario(cliente2).build());

        // ---------------- sucursales y proveedores
        Sucursal matriz = sucursal("Casa Matriz Santiago Centro", "Metropolitana", "Av. Libertador B. O'Higgins 1234");
        Sucursal providencia = sucursal("Providencia", "Metropolitana", "Av. Providencia 2150");
        Sucursal maipu = sucursal("Maipu", "Metropolitana", "Av. Pajaritos 3030");
        Sucursal vina = sucursal("Vina del Mar", "Valparaiso", "Av. Libertad 850");
        Proveedor royalCanin = proveedor("Royal Canin Chile", "pedidos@royalcanin.example");
        Proveedor elanco = proveedor("Elanco Chile (Seresto)", "ventas@elanco.example");
        Proveedor msd = proveedor("MSD Salud Animal (Bravecto)", "contacto@msd.example");

        // ---------------- productos (stock total = suma de las sucursales)
        Producto alimento = productoRepository.save(Producto.builder().nombre("Alimento Premium Perro 15kg")
                .descripcion("Alimento balanceado adulto").precio(new BigDecimal("39990")).stock(20)
                .categoria("Alimentos").proveedor(royalCanin).build());
        Producto collar = productoRepository.save(Producto.builder().nombre("Collar Antipulgas")
                .descripcion("Proteccion 8 meses").precio(new BigDecimal("15990")).stock(3)
                .categoria("Accesorios").proveedor(elanco).build());
        Producto bravecto = productoRepository.save(Producto.builder().nombre("Bravecto Perro 10-20kg")
                .descripcion("Antiparasitario oral 12 semanas").precio(new BigDecimal("32990")).stock(12)
                .categoria("Medicamentos").proveedor(msd).build());

        stock(alimento, matriz, 8, 5);
        stock(alimento, providencia, 6, 5);
        stock(alimento, maipu, 4, 5);      // critico
        stock(alimento, vina, 2, 5);       // critico
        stock(collar, matriz, 3, 2);       // queda critico tras la primera venta
        stock(bravecto, matriz, 5, 3);
        stock(bravecto, providencia, 4, 3);
        stock(bravecto, maipu, 2, 3);      // critico
        stock(bravecto, vina, 1, 3);       // critico

        pedidoRepository.save(PedidoProveedor.builder().producto(alimento).sucursal(matriz).proveedor(royalCanin)
                .cantidad(10).estado(EstadoPedido.RECIBIDO).automatico(true)
                .fechaCreacion(LocalDateTime.now().minusDays(12)).fechaRecepcion(LocalDateTime.now().minusDays(10))
                .build());

        // ---------------- citas (una dentro de 48 h para demostrar el recordatorio automatico)
        citaRepository.save(Cita.builder().mascota(firulais).veterinario(veterinario)
                .fechaHora(LocalDateTime.now().plusDays(7).withHour(10).withMinute(30).withSecond(0).withNano(0))
                .motivo("Control anual y vacuna antirrabica").estado("Agendada").recordatorioEnviado(false).build());
        citaRepository.save(Cita.builder().mascota(luna).veterinario(veterinario)
                .fechaHora(LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0))
                .motivo("Peluqueria y bano").estado("Confirmada").recordatorioEnviado(false).build());

        // ---------------- historial clinico digitalizado
        expedienteRepository.save(ExpedienteMedico.builder().mascota(firulais).veterinario(veterinario)
                .tipo(TipoRegistroClinico.CONSULTA).fecha(LocalDateTime.now().minusMonths(2))
                .descripcion("Consulta por picazon en la piel").diagnostico("Dermatitis alergica leve")
                .tratamiento("Antihistaminico por 7 dias").recordatorioEnviado(false).build());
        expedienteRepository.save(ExpedienteMedico.builder().mascota(firulais).veterinario(veterinario)
                .tipo(TipoRegistroClinico.VACUNA).fecha(LocalDateTime.now().minusYears(1))
                .descripcion("Vacuna antirrabica anual").diagnostico("Sano").tratamiento("Vacuna antirrabica")
                .proximoControl(LocalDate.now().plusDays(5)).recordatorioEnviado(false).build());
        expedienteRepository.save(ExpedienteMedico.builder().mascota(firulais).veterinario(veterinario)
                .tipo(TipoRegistroClinico.LABORATORIO).fecha(LocalDateTime.now().minusMonths(2))
                .descripcion("Hemograma completo").resultadoLaboratorio("Hemograma dentro de rangos normales")
                .recordatorioEnviado(false).build());
        expedienteRepository.save(ExpedienteMedico.builder().mascota(luna).veterinario(veterinario)
                .tipo(TipoRegistroClinico.DESPARASITACION).fecha(LocalDateTime.now().minusMonths(3))
                .descripcion("Desparasitacion interna").tratamiento("Antiparasitario oral")
                .proximoControl(LocalDate.now().plusDays(3)).recordatorioEnviado(false).build());

        // ---------------- ventas, puntos y notificaciones
        ventaRepository.save(Venta.builder().usuario(cliente).fecha(LocalDateTime.now().minusDays(3))
                .productos(new ArrayList<>(List.of(alimento, collar))).sucursal(matriz)
                .total(alimento.getPrecio().add(collar.getPrecio())).puntosOtorgados(559).build());
        ventaRepository.save(Venta.builder().usuario(cliente2).fecha(LocalDateTime.now().minusMonths(1))
                .productos(new ArrayList<>(List.of(bravecto, alimento))).sucursal(vina)
                .total(bravecto.getPrecio().add(alimento.getPrecio())).puntosOtorgados(729).build());

        recompensaRepository.save(Recompensa.builder().usuario(cliente).puntos(560)
                .descripcion("Puntos por compra de alimento y collar").fecha(LocalDateTime.now().minusDays(3)).build());

        notificacionRepository.save(Notificacion.builder().usuario(cliente).tipo("Recordatorio")
                .mensaje("Recuerda la cita de Firulais la proxima semana").fecha(LocalDateTime.now())
                .leida(false).build());
    }

    private Usuario crear(String email, String password, String nombre, String apellido, Rol rol, Boolean marketing) {
        boolean esCliente = rol == Rol.CLIENTE;
        return usuarioRepository.save(Usuario.builder()
                .email(email)
                .password(passwordEncoder.encode(password))
                .nombre(nombre)
                .apellido(apellido)
                .rol(rol)
                .activo(true)
                .consentimientoDatos(esCliente ? Boolean.TRUE : null)
                .consentimientoMarketing(marketing)
                .fechaConsentimiento(esCliente ? LocalDateTime.now() : null)
                .build());
    }

    private Sucursal sucursal(String nombre, String region, String direccion) {
        return sucursalRepository.save(Sucursal.builder().nombre(nombre).region(region).direccion(direccion).build());
    }

    private Proveedor proveedor(String nombre, String email) {
        return proveedorRepository.save(Proveedor.builder().nombre(nombre).email(email).build());
    }

    private void stock(Producto producto, Sucursal sucursal, int cantidad, int umbral) {
        stockRepository.save(StockSucursal.builder().producto(producto).sucursal(sucursal)
                .cantidad(cantidad).umbralMinimo(umbral).build());
    }
}
