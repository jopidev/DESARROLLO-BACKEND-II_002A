package com.petsalud.backendpetsalud.exception;

/** El recurso solicitado no existe. Se responde con 404 Not Found. */
public class RecursoNoEncontradoException extends RuntimeException {
    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
