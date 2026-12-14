package com.pichincha.experience.exception;

import org.springframework.http.HttpStatus;

/**
 * Excepción de negocio con su código HTTP y un código funcional; el GlobalExceptionHandler la traduce a JSON.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static ApiException userNotFound(Long userId) {
        return new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND",
                "El usuario " + userId + " no existe en GoREST");
    }

    public static ApiException rateNotFound(String from, String to) {
        return new ApiException(HttpStatus.NOT_FOUND, "RATE_NOT_FOUND",
                "No existe tipo de cambio para " + from + " -> " + to);
    }

    public static ApiException externalServiceUnavailable(String service) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EXTERNAL_SERVICE_UNAVAILABLE",
                "El servicio " + service + " no está disponible, intente más tarde");
    }

    public static ApiException userAlreadyExists(String username) {
        return new ApiException(HttpStatus.CONFLICT, "USER_ALREADY_EXISTS",
                "El usuario " + username + " ya está registrado");
    }

    public static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                "Usuario o contraseña incorrectos");
    }

    public static ApiException sameCurrency() {
        return new ApiException(HttpStatus.BAD_REQUEST, "SAME_CURRENCY",
                "La moneda de origen y destino deben ser distintas");
    }
}
