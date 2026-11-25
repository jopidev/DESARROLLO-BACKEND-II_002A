# Backend PetSalud – Pruebas unitarias con JUnit 5

Backend REST de la Clínica Veterinaria **PetSalud** (Spring Boot 3.3.6, Java 17+) con autenticación por usuario/contraseña, autorización por rol y una suite de **111 pruebas unitarias** (JUnit 5 + Mockito + Spring Security Test) con medición de cobertura en JaCoCo.

Asignatura: Desarrollo Backend II (PBY2202) – Actividad Sumativa Semana 6.

## Resultados

| Ejecución | Pruebas | Fallidas | Resultado |
|---|---|---|---|
| Código original + pruebas nuevas | 111 | 37 | BUILD FAILURE |
| Código corregido (este repositorio) | 111 | 0 | BUILD SUCCESS |

| Cobertura (JaCoCo) | Líneas | Ramas |
|---|---|---|
| Servicios (lógica de negocio) | 99,5 % | 85,9 % |
| Seguridad | 100 % | – |
| Controladores | 38,2 % | 50 % |
| **Total** | **81,1 %** | **85 %** |

## Requisitos

- JDK 17 a 23 (probado con Temurin 21)
- No se necesita Maven ni MySQL para ejecutar las pruebas: el proyecto incluye Maven Wrapper y las pruebas usan H2 en memoria.

## Cómo ejecutar las pruebas

```bash
# Windows
.\mvnw.cmd clean test
# Linux / macOS
./mvnw clean test
```

Reportes generados:

| Reporte | Ruta | Comando |
|---|---|---|
| Cobertura JaCoCo (HTML) | `target/site/jacoco/index.html` | `mvnw clean test` |
| Resultados JUnit (XML/TXT) | `target/surefire-reports/` | `mvnw clean test` |
| Resultados JUnit (HTML) | `target/reports/surefire.html` | `mvnw surefire-report:report-only` |
| Control de cobertura mínima (80 % líneas) | consola | `mvnw verify` |

## Estructura

```
src/main/java/com/petsalud/backendpetsalud/
├── entity/        Usuario, Mascota, Cita, ExpedienteMedico, Producto, Venta, Notificacion, Recompensa, Rol
├── repository/    Repositorios Spring Data JPA
├── service/       Lógica de negocio (validaciones, estados, stock, recompensas)
├── controller/    API REST + GlobalExceptionHandler (400 / 409)
└── security/      SecurityConfig, UsuarioDetails, UsuarioDetailsService
src/test/java/com/petsalud/backendpetsalud/
├── entity/        RelacionesEntidadesTest
├── service/       Cita, ExpedienteMedico, Mascota, Venta, Producto, Usuario, Notificación/Recompensa
└── security/      SeguridadEndpointsTest (matriz de roles), UsuarioDetailsServiceTest
src/test/resources/application.properties   → H2 en memoria para pruebas
```

## Pruebas por entidad

| Clase de prueba | N.º | Qué valida |
|---|---|---|
| `CitaServiceImplTest` | 25 | Programación, estado inicial, máquina de estados, choque de horarios, fecha pasada, rol veterinario |
| `ExpedienteMedicoServiceImplTest` | 13 | Registro completo, acceso solo de veterinarios, diagnóstico obligatorio, historial |
| `MascotaServiceImplTest` | 13 | Asignación a propietario, campos obligatorios, fecha de nacimiento, varias mascotas por dueño |
| `VentaServiceImplTest` | 9 | Total, vínculo con productos, stock (sin efectos parciales), unidades repetidas, puntos |
| `SeguridadEndpointsTest` | 25 | 401 sin login, login BCrypt, permisos CLIENTE / VETERINARIO / ADMIN por endpoint |
| `RelacionesEntidadesTest` | 5 | Consistencia Mascota–Cita–Expediente, sin recursión JSON, contraseña no expuesta |
| Otras (Usuario, Producto, Notificación, Recompensa, contexto) | 21 | Cifrado de contraseña, rol forzado, stock bajo, notificaciones, arranque de la app |

## Matriz de acceso

| Endpoint | CLIENTE | VETERINARIO | ADMIN |
|---|---|---|---|
| `POST /api/usuarios/registro` | público | público | público |
| `/api/expedientes/**` | ✗ | ✓ | ✓ |
| `POST /api/citas`, `GET /api/citas/{id}` | ✓ | ✓ | ✓ |
| `PUT /api/citas/{id}/estado`, `/api/citas/veterinario/**` | ✗ | ✓ | ✓ |
| `GET /api/usuarios`, `DELETE /api/usuarios/{id}` | ✗ | ✗ | ✓ |
| `GET /api/productos/**` | ✓ | ✓ | ✓ |
| `POST/PUT/DELETE /api/productos/**` | ✗ | ✗ | ✓ |
| `GET /api/ventas` (global) | ✗ | ✗ | ✓ |
| `POST /api/notificaciones/**`, `/api/recompensas/**` | ✗ | ✗ | ✓ |

## Defectos corregidos a partir de las pruebas

- Reglas de seguridad aplicadas a rutas que no existían (`/api/admin/**`): cualquier cliente accedía a fichas clínicas y a la gestión de usuarios.
- CSRF activo en una API stateless: bloqueaba todos los POST/PUT/DELETE.
- Contraseñas guardadas en texto plano y posibilidad de registrarse como ADMIN.
- Recursión infinita en `toString`/`hashCode`/JSON por las relaciones bidireccionales con Lombok `@Data`.
- Cita: estados libres, transiciones inválidas, cancelar borraba el registro, sin control de fecha, rol ni horario.
- Venta: fallaba con unidades repetidas, descontaba stock aunque la venta fallara y no sumaba puntos de recompensa.
- Errores de negocio devolvían 500: ahora 400 (datos inválidos) o 409 (conflicto).

El historial de commits separa el proyecto base, las pruebas (`test:`) y las correcciones (`fix:`).

## Ejecutar la aplicación (opcional, requiere MySQL)

```bash
# crear la base petsalud_db y exportar credenciales
set DB_USER=root
set DB_PASSWORD=tu_password
.\mvnw.cmd spring-boot:run
```
