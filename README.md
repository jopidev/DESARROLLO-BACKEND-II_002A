# Backend Clínica PetSalud — Spring Boot, JWT, OpenAPI y HATEOAS

Backend REST (Spring Boot 3.3, Java 17) de la Clínica Veterinaria PetSalud: citas y expedientes médicos, inventario en tiempo real por sucursal con pedidos automáticos a proveedores, ventas, fidelización por puntos, notificaciones y recordatorios automáticos, reportes de gestión y derechos del titular de datos personales. Seguridad con **Spring Security 6 + JWT**, documentación **OpenAPI 3 (springdoc)** y respuestas **HATEOAS (HAL)**.

> Desarrollo Backend II (PBY2202) · Duoc UC — Evaluación Final Transversal (semana 9). Incluye el trabajo de Exp1 S3 (seguridad) y Exp3 S8 (OpenAPI + HATEOAS).

**Video de presentación (7:42 min):** [Ver video](https://github.com/jopidev/DESARROLLO-BACKEND-II_002A/raw/main/docs/video/Video%20presentacion%20de%20informe.mp4)

## Ejecución rápida

```bash
# Perfil dev (por defecto): H2 en memoria + datos de demostración
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

# Pruebas unitarias (Mockito) + integración (MockMvc) + reporte de cobertura JaCoCo
./mvnw test                     # cobertura: target/site/jacoco/index.html
```

| Recurso | URL |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Contrato OpenAPI (JSON) | http://localhost:8080/v3/api-docs |
| Salud del servicio | http://localhost:8080/actuator/health |
| Contrato exportado | `docs/openapi.json` (lo genera `mvnw test`) |
| Colección Postman | `docs/PetSalud-HATEOAS.postman_collection.json` |

## Módulos (microservicios lógicos)

El backend está organizado por dominio; cada módulo tiene su controlador, servicio (interfaz + implementación), repositorio, ensamblador HATEOAS y pruebas.

| Módulo | Endpoints | Funcionalidad |
|---|---|---|
| Autenticación y usuarios | `/api/auth`, `/api/usuarios` | Login JWT, registro con consentimiento, perfiles y roles |
| Citas | `/api/citas` | Agendamiento con control de reservas dobles (409), estados y puntos por servicio completado |
| Expedientes médicos | `/api/expedientes` | Historial digital: consulta, vacuna, desparasitación, control, laboratorio y cirugía; próximo control |
| Inventario | `/api/inventario` | Stock por sucursal en tiempo real, stock crítico, ajustes, pedidos a proveedores (automáticos y manuales) |
| Productos y ventas | `/api/productos`, `/api/ventas` | Catálogo; venta atómica que descuenta stock de la sucursal, otorga puntos y dispara la reposición |
| Fidelización | `/api/recompensas` | 1 punto por cada $100 de compra y 50 puntos por atención completada |
| Notificaciones | `/api/notificaciones` | Mensajes, campañas (promoción/adopción/evento) solo con consentimiento y recordatorios automáticos |
| Reportes | `/api/reportes` | Productos más vendidos, tendencia mensual y servicios más demandados (GERENTE) |
| Privacidad | `/api/privacidad` | Exportar mis datos, gestionar consentimiento y suprimir cuenta (Ley 19.628 / 21.719) |
| Auditoría | `/api/auditoria` | Eventos de seguridad y alertas de actividad sospechosa (GERENTE) |

### Procesos automáticos (`scheduler/TareasProgramadas`)

| Proceso | Frecuencia | Acción |
|---|---|---|
| Recordatorios | diario 08:00 (Chile) | Notifica citas de las próximas 48 h y vacunas/controles de los próximos 7 días, una sola vez |
| Revisión de stock | cada hora | Genera un pedido al proveedor por cada stock en el umbral mínimo sin pedido pendiente |

Ambos pueden ejecutarse en el momento (GERENTE): `POST /api/notificaciones/recordatorios` y `POST /api/inventario/revision-stock`. Se desactivan con `TAREAS_HABILITADAS=false`.

## Documentación OpenAPI + HATEOAS

- **springdoc-openapi 2.6** genera el contrato OAS 3 desde anotaciones `@Tag`, `@Operation`, `@ApiResponses`, `@Parameter` y `@ExampleObject` en todos los endpoints `/api/**` (la prueba OAS-02 falla si alguno queda sin resumen, respuesta 2xx o errores documentados). `OpenApiConfig` define metadatos, el esquema `bearerAuth` (JWT) y agrega 401/403/500 con el esquema `ErrorRespuesta` a todas las operaciones.
- **Spring HATEOAS** (HAL, `application/hal+json`): cada recurso se devuelve como `EntityModel` con `_links` y cada colección como `CollectionModel` con `_embedded`. Los enlaces los construyen los `*ModelAssembler` del paquete `hateoas` con `WebMvcLinkBuilder.linkTo(methodOn(...))`, por lo que siempre coinciden con las rutas reales de los controladores.
- **Enlaces dinámicos**: dependen del rol (`actualizar-estado`, `eliminar`, `stock-bajo` solo para el personal) y del estado del recurso (`cancelar` solo si la cita está vigente, `marcar-leida` solo si la notificación no fue leída).
- Los `POST` responden **201 Created** con cabecera `Location` = `_links.self.href`.
- Swagger UI tiene su propia cadena de seguridad (CSP compatible con la página); la API de negocio sigue protegida con JWT. En `prod` la documentación se desactiva salvo `SWAGGER_ENABLED=true`.

### Relaciones HATEOAS principales

| Recurso | Enlaces |
|---|---|
| Cita | self, mascota, expedientes, citas-mascota, veterinario, cancelar*, actualizar-estado*, citas* |
| Expediente | self, mascota, historial, citas, veterinario, expedientes*, eliminar* |
| Venta | self, cliente, ventas-cliente, recompensas, producto (uno por producto), sucursal*, ventas* |
| Mascota | self, propietario, mascotas-propietario, citas, expedientes, agendar-cita, actualizar, eliminar* |
| Producto | self, productos, categoria, actualizar*, stock-bajo*, stock-sucursales*, eliminar* |
| Recompensa | self, cliente, recompensas-cliente, ventas-cliente, recompensas*, eliminar* |
| Notificación | self, destinatario, notificaciones-usuario, no-leidas, marcar-leida*, eliminar* |
| Usuario | self, mascotas, ventas, recompensas, notificaciones, actualizar, usuarios*, eliminar* |
| Login | perfil, productos, mis-mascotas / mis-ventas (cliente) o citas (personal) |
| Stock por sucursal | self, producto, sucursal, ajustar, pedidos-pendientes (si es crítico) |
| Pedido a proveedor | self, producto, stock, pedidos, recibir (solo si está PENDIENTE) |
| Sucursal | self, stock, sucursales |
| Reportes | índice con productos-mas-vendidos, ventas-mensuales, servicios, stock-critico, pedidos-pendientes |
| Mis datos | self, perfil, consentimiento, suprimir-cuenta (cliente) |

\* enlace condicionado al rol o al estado del recurso.

Usuarios de demostración (solo perfiles `dev` y `test`):

| Rol | Email | Contraseña |
|---|---|---|
| GERENTE | gerente@petsalud.cl | Gerente#2025 |
| EMPLEADO | empleado@petsalud.cl | Empleado#2025 |
| CLIENTE | cliente@petsalud.cl | Cliente#2025 |
| CLIENTE (sin consentimiento comercial) | cliente2@petsalud.cl | Cliente#2025 |

Datos semilla: 4 sucursales (Santiago Centro, Providencia, Maipú, Viña del Mar), 3 proveedores, 3 productos con stock crítico en algunas sucursales, una cita dentro de 48 h y dos controles dentro de 7 días para demostrar los procesos automáticos.

### Producción (MySQL)

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL="jdbc:mysql://host:3306/petsalud_db?sslMode=REQUIRED"
export DB_USERNAME=... DB_PASSWORD=...
export JWT_SECRET=$(openssl rand -base64 48)      # >= 256 bits
export CORS_ALLOWED_ORIGINS=https://app.petsalud.cl
./mvnw spring-boot:run
```

Ninguna credencial queda en el repositorio. Nota de migración: los roles anteriores `VETERINARIO`/`ADMIN` pasan a `EMPLEADO`/`GERENTE`.

## Flujo de autenticación

1. `POST /api/auth/login` `{email, password}` → `{token, tipo:"Bearer", expiraEnSegundos:900, rol}`
2. Cada solicitud: cabecera `Authorization: Bearer <token>`
3. `JwtAuthenticationFilter` valida firma HS256, emisor y expiración y carga el usuario en el `SecurityContext`.
4. Reglas por URL en `SecurityConfig` + `@PreAuthorize` por método (rol y propiedad del recurso).

## Matriz de permisos

| Recurso | CLIENTE | EMPLEADO | GERENTE |
|---|---|---|---|
| `POST /api/auth/login`, `/registro` | público | público | público |
| `GET /api/citas`, `GET /api/expedientes`, `GET /api/mascotas`, `GET /api/recompensas` (listados completos) | ✖ | ✔ | ✔ |
| `GET /api/productos`, `/{id}`, `/categoria` | ✔ | ✔ | ✔ |
| `POST/PUT /api/productos`, `GET /stock-bajo` | ✖ | ✔ | ✔ |
| `DELETE /api/productos/{id}` | ✖ | ✖ | ✔ |
| `/api/mascotas/**` | solo las suyas | ✔ (eliminar ✔) | ✔ |
| `POST /api/citas` | solo para su mascota | ✔ | ✔ |
| `PUT /api/citas/{id}/estado`, agenda veterinario, entre fechas | ✖ | ✔ | ✔ |
| `POST /api/expedientes` | ✖ | ✔ | ✔ |
| `GET /api/expedientes/**` | solo sus mascotas | ✔ | ✔ |
| `DELETE /api/expedientes/{id}` | ✖ | ✖ | ✔ |
| `POST /api/ventas` / `GET /usuario/{id}` | solo propias | ✔ | ✔ |
| `GET /api/ventas` (reportes) | ✖ | ✖ | ✔ |
| `POST /api/recompensas`, `/api/notificaciones` | ✖ | ✔ | ✔ |
| `GET` recompensas/notificaciones | solo propias | ✔ | ✔ |
| `GET /api/usuarios/me` | ✔ | ✔ | ✔ |
| `GET /api/usuarios/{id}` | solo el propio | ✔ | ✔ |
| `GET /api/usuarios`, `POST`, `DELETE` | ✖ | ✖ | ✔ |
| `/api/auditoria/**`, `/api/reportes/**` | ✖ | ✖ | ✔ |
| `/api/inventario/**` (stock, pedidos, ajustes) | ✖ | ✔ | ✔ |
| `POST /api/inventario/revision-stock`, `/api/notificaciones/campanas`, `/recordatorios` | ✖ | ✖ | ✔ |
| `GET /api/privacidad/mis-datos`, `PUT /consentimiento` | ✔ | ✔ | ✔ |
| `DELETE /api/privacidad/mi-cuenta` | ✔ | ✖ | ✖ |
| `GET /actuator/health` | público | público | público |

## Controles de seguridad

| Amenaza | Control |
|---|---|
| Acceso no autorizado | JWT firmado (HS256), vida corta 15 min, emisor validado, `alg:none` rechazado, roles + `@PreAuthorize`, control de propiedad (anti‑IDOR) |
| Credenciales | BCrypt costo 12, política de contraseñas, mensaje genérico (sin enumeración), bloqueo 15 min tras 5 fallos |
| SQL Injection | Spring Data JPA (consultas parametrizadas), sin SQL concatenado, tipado fuerte de parámetros |
| XSS | Validación `@SafeText` en entradas, respuestas `application/json`, CSP `default-src 'none'`, `X-Content-Type-Options: nosniff` |
| CSRF | API stateless sin cookies (el JWT viaja en cabecera, el navegador no lo adjunta solo) + CORS restringido |
| Clickjacking / fuga | `X-Frame-Options: DENY`, HSTS, `Referrer-Policy: no-referrer`, errores sin trazas, password `WRITE_ONLY` |
| Integridad de transacciones | `@Transactional` en ventas, pedidos y citas; bloqueo optimista `@Version` en producto y stock (409 si hay concurrencia); reservas dobles rechazadas (409) |
| Protección de datos personales | Consentimiento obligatorio al registrarse, campañas solo con consentimiento comercial, exportación de datos, supresión con anonimización, auditoría de cada operación |
| Monitoreo | `SecurityAuditService` → `logs/security-audit.log`, alerta `ACTIVIDAD_SOSPECHOSA` (≥10 fallos/5 min por IP), `/api/auditoria` |

## Pruebas

| Tipo | Clase | Qué valida |
|---|---|---|
| Unitarias (Mockito, sin Spring) | `service/*Test` | Inventario y reposición, ventas y puntos, citas y reservas, recordatorios (reloj fijo), reportes, privacidad, campañas |
| Unitarias | `security/JwtUtilTest`, `LoginAttemptServiceTest`, `validation/SafeTextValidatorTest` | Firma/expiración/emisor JWT, bloqueo por fuerza bruta, filtro anti-XSS |
| Integración | `security/SeguridadIntegracionTest` | 28 casos de autenticación, roles, IDOR, XSS, SQLi, CSRF, CORS y cabeceras |
| Integración | `api/HateoasOpenApiIntegracionTest` | Contrato OpenAPI completo y enlaces HATEOAS |
| Integración | `api/EftIntegracionTest` | Flujos de punta a punta de inventario, pedidos, recordatorios, campañas, reportes, privacidad, reservas y actuator |

## Estructura

```
src/main/java/com/petsalud/backendpetsalud
├── audit/        SecurityAuditService, eventos de seguridad
├── hateoas/      *ModelAssembler: construyen EntityModel con enlaces HAL
├── openapi/      OpenApiConfig (contrato, JWT, errores comunes) y EjemplosOpenApi
├── config/       DataInitializer (solo dev/test), RelojConfig (Clock inyectable)
├── scheduler/    TareasProgramadas (recordatorios y revisión de stock)
├── controller/   AuthController, AuditoriaController + controladores de negocio
├── dto/          LoginRequest, RegistroRequest, AuthResponse, ...
├── entity/       Entidades JPA con validación
├── exception/    GlobalExceptionHandler, ConflictoNegocioException (409), RecursoNoEncontradoException (404)
├── repository/   Spring Data JPA
├── security/     SecurityConfig, JwtUtil, JwtAuthenticationFilter, AuthorizationService (@authz), ...
├── service/
└── validation/   @SafeText (anti‑XSS)
src/test/java/.../service/          pruebas unitarias de servicios (Mockito)
src/test/java/.../security/         JwtUtilTest, LoginAttemptServiceTest, SeguridadIntegracionTest
src/test/java/.../api/              HateoasOpenApiIntegracionTest, EftIntegracionTest
docs/openapi.json                                            contrato exportado
docs/PetSalud-HATEOAS.postman_collection.json                colección Postman con tests
docs/pruebas-seguridad.http                                  pruebas manuales
```

## Entrega

- Informe: `docs/Informe_EFT_PetSalud.pdf`
- Video de presentación (7:42 min): [Ver video](https://github.com/jopidev/DESARROLLO-BACKEND-II_002A/raw/main/docs/video/Video%20presentacion%20de%20informe.mp4) - archivo en `docs/video/`
- Repositorio: https://github.com/jopidev/DESARROLLO-BACKEND-II_002A
