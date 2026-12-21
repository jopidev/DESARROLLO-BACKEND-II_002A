package com.petsalud.backendpetsalud.exception;

/**
 * Regla de negocio que impide la operacion por el estado actual de los datos
 * (ej: reserva doble de un veterinario, pedido ya recibido). Se responde con 409 Conflict.
 */
public class ConflictoNegocioException extends RuntimeException {
    public ConflictoNegocioException(String mensaje) {
        super(mensaje);
    }
}
