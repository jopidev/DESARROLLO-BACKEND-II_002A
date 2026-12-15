package com.petsalud.backendpetsalud.openapi;

/**
 * Ejemplos de respuestas HAL usados en la documentacion (@ExampleObject).
 * Son constantes en tiempo de compilacion para poder usarse dentro de anotaciones.
 */
public final class EjemplosOpenApi {

    private EjemplosOpenApi() {
    }

    public static final String CITA = """
            {
              "id": 1,
              "fechaHora": "2026-12-21T10:30:00",
              "estado": "Agendada",
              "motivo": "Control anual y vacuna antirrabica",
              "mascota": { "id": 1, "nombre": "Firulais", "especie": "Perro", "raza": "Mestizo",
                           "propietario": { "id": 3, "email": "cliente@petsalud.cl", "nombre": "Camila" } },
              "veterinario": { "id": 2, "email": "empleado@petsalud.cl", "nombre": "Esteban", "rol": "EMPLEADO" },
              "_links": {
                "self":              { "href": "http://localhost:8080/api/citas/1" },
                "mascota":           { "href": "http://localhost:8080/api/mascotas/1" },
                "expedientes":       { "href": "http://localhost:8080/api/expedientes/mascota/1" },
                "citas-mascota":     { "href": "http://localhost:8080/api/citas/mascota/1" },
                "veterinario":       { "href": "http://localhost:8080/api/usuarios/2" },
                "cancelar":          { "href": "http://localhost:8080/api/citas/1", "title": "DELETE - cancelar la cita" },
                "actualizar-estado": { "href": "http://localhost:8080/api/citas/1/estado{?estado}", "templated": true,
                                       "title": "PUT - cambiar estado (solo EMPLEADO/GERENTE)" },
                "citas":             { "href": "http://localhost:8080/api/citas" }
              }
            }""";

    public static final String CITAS = """
            {
              "_embedded": {
                "citas": [
                  { "id": 1, "fechaHora": "2026-12-21T10:30:00", "estado": "Agendada",
                    "motivo": "Control anual y vacuna antirrabica",
                    "_links": { "self": { "href": "http://localhost:8080/api/citas/1" },
                                "mascota": { "href": "http://localhost:8080/api/mascotas/1" },
                                "expedientes": { "href": "http://localhost:8080/api/expedientes/mascota/1" } } }
                ]
              },
              "_links": {
                "self":   { "href": "http://localhost:8080/api/citas" },
                "agendar": { "href": "http://localhost:8080/api/citas{?mascotaId,veterinarioId,fechaHora,motivo}",
                             "templated": true, "title": "POST - agendar una cita" }
              }
            }""";

    public static final String EXPEDIENTE = """
            {
              "id": 1,
              "fecha": "2026-10-14T18:05:00",
              "descripcion": "Consulta por picazon en la piel",
              "diagnostico": "Dermatitis alergica leve",
              "tratamiento": "Antihistaminico por 7 dias",
              "mascota": { "id": 1, "nombre": "Firulais", "especie": "Perro" },
              "veterinario": { "id": 2, "nombre": "Esteban", "rol": "EMPLEADO" },
              "_links": {
                "self":      { "href": "http://localhost:8080/api/expedientes/1" },
                "mascota":   { "href": "http://localhost:8080/api/mascotas/1" },
                "historial": { "href": "http://localhost:8080/api/expedientes/mascota/1" },
                "citas":     { "href": "http://localhost:8080/api/citas/mascota/1" },
                "veterinario": { "href": "http://localhost:8080/api/usuarios/2" },
                "expedientes": { "href": "http://localhost:8080/api/expedientes" }
              }
            }""";

    public static final String EXPEDIENTES = """
            {
              "_embedded": {
                "expedientes": [
                  { "id": 1, "descripcion": "Consulta por picazon en la piel", "diagnostico": "Dermatitis alergica leve",
                    "_links": { "self": { "href": "http://localhost:8080/api/expedientes/1" },
                                "mascota": { "href": "http://localhost:8080/api/mascotas/1" } } }
                ]
              },
              "_links": { "self": { "href": "http://localhost:8080/api/expedientes" } }
            }""";

    public static final String VENTA = """
            {
              "id": 1,
              "fecha": "2026-12-11T16:20:00",
              "total": 55980.00,
              "usuario": { "id": 3, "email": "cliente@petsalud.cl", "nombre": "Camila" },
              "productos": [ { "id": 1, "nombre": "Alimento Premium Perro 15kg", "precio": 39990.00 },
                             { "id": 2, "nombre": "Collar Antipulgas", "precio": 15990.00 } ],
              "_links": {
                "self":          { "href": "http://localhost:8080/api/ventas/1" },
                "cliente":       { "href": "http://localhost:8080/api/usuarios/3" },
                "ventas-cliente": { "href": "http://localhost:8080/api/ventas/usuario/3" },
                "recompensas":   { "href": "http://localhost:8080/api/recompensas/usuario/3" },
                "producto": [ { "href": "http://localhost:8080/api/productos/1", "title": "Alimento Premium Perro 15kg" },
                              { "href": "http://localhost:8080/api/productos/2", "title": "Collar Antipulgas" } ]
              }
            }""";

    public static final String VENTAS = """
            {
              "_embedded": {
                "ventas": [
                  { "id": 1, "fecha": "2026-12-11T16:20:00", "total": 55980.00,
                    "_links": { "self": { "href": "http://localhost:8080/api/ventas/1" },
                                "cliente": { "href": "http://localhost:8080/api/usuarios/3" } } }
                ]
              },
              "_links": { "self": { "href": "http://localhost:8080/api/ventas" } }
            }""";

    public static final String MASCOTA = """
            {
              "id": 1,
              "nombre": "Firulais",
              "especie": "Perro",
              "raza": "Mestizo",
              "fechaNacimiento": "2020-05-10",
              "sexo": "M",
              "propietario": { "id": 3, "email": "cliente@petsalud.cl", "nombre": "Camila" },
              "_links": {
                "self":        { "href": "http://localhost:8080/api/mascotas/1" },
                "propietario": { "href": "http://localhost:8080/api/usuarios/3" },
                "mascotas-propietario": { "href": "http://localhost:8080/api/mascotas/propietario/3" },
                "citas":       { "href": "http://localhost:8080/api/citas/mascota/1" },
                "expedientes": { "href": "http://localhost:8080/api/expedientes/mascota/1" },
                "agendar-cita": { "href": "http://localhost:8080/api/citas?mascotaId=1{&veterinarioId,fechaHora,motivo}",
                                  "templated": true, "title": "POST - agendar una cita para esta mascota" },
                "actualizar":  { "href": "http://localhost:8080/api/mascotas/1", "title": "PUT - actualizar datos" }
              }
            }""";

    public static final String PRODUCTO = """
            {
              "id": 1,
              "nombre": "Alimento Premium Perro 15kg",
              "descripcion": "Alimento balanceado adulto",
              "precio": 39990.00,
              "stock": 20,
              "categoria": "Alimentos",
              "_links": {
                "self":      { "href": "http://localhost:8080/api/productos/1" },
                "productos": { "href": "http://localhost:8080/api/productos" },
                "categoria": { "href": "http://localhost:8080/api/productos/categoria?categoria=Alimentos" }
              }
            }""";

    public static final String RECOMPENSA = """
            {
              "id": 1,
              "puntos": 560,
              "descripcion": "Puntos por compra de alimento y collar",
              "fecha": "2026-12-11T16:20:00",
              "usuario": { "id": 3, "email": "cliente@petsalud.cl", "nombre": "Camila" },
              "_links": {
                "self":     { "href": "http://localhost:8080/api/recompensas/1" },
                "cliente":  { "href": "http://localhost:8080/api/usuarios/3" },
                "recompensas-cliente": { "href": "http://localhost:8080/api/recompensas/usuario/3" },
                "ventas-cliente": { "href": "http://localhost:8080/api/ventas/usuario/3" }
              }
            }""";

    public static final String LOGIN = """
            {
              "token": "eyJhbGciOiJIUzI1NiJ9.eyJqdGkiOiI...",
              "tipo": "Bearer",
              "expiraEnSegundos": 900,
              "email": "cliente@petsalud.cl",
              "rol": "CLIENTE",
              "_links": {
                "perfil":      { "href": "http://localhost:8080/api/usuarios/me" },
                "productos":   { "href": "http://localhost:8080/api/productos" },
                "mis-mascotas": { "href": "http://localhost:8080/api/mascotas/propietario/3" },
                "mis-ventas":  { "href": "http://localhost:8080/api/ventas/usuario/3" }
              }
            }""";
}
