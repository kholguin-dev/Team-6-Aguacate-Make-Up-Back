package com.aguacatemakeup.backend.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/*
 * Convierte las excepciones del backend en respuestas JSON con un código HTTP
 * correcto y un campo "message" que el front puede mostrar al usuario.
 *
 * Sin esta clase, cualquier excepción se reenvía a /error, que está protegida
 * por Spring Security, y el front recibe un 403 con el cuerpo vacío.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // Construye el cuerpo JSON estándar de error.
    private ResponseEntity<Map<String, Object>> responder(
            HttpStatus estado, String mensaje) {

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("status", estado.value());
        cuerpo.put("error", estado.getReasonPhrase());
        cuerpo.put("message", mensaje);

        return ResponseEntity.status(estado).body(cuerpo);
    }

    // Datos inválidos (campos obligatorios, correo o teléfono repetidos, etc.).
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> manejarDatosInvalidos(
            IllegalArgumentException ex) {

        return responder(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    // Credenciales incorrectas en el inicio de sesión.
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, Object>> manejarCredenciales(
            BadCredentialsException ex) {

        return responder(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    // Cuenta desactivada.
    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<Map<String, Object>> manejarCuentaDesactivada(
            DisabledException ex) {

        return responder(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    // Estado inválido del sistema (por ejemplo, falta el rol Cliente en la base).
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> manejarEstadoInvalido(
            IllegalStateException ex) {

        log.error("Estado inválido del sistema: {}", ex.getMessage(), ex);

        return responder(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
    }

    // JSON mal formado o vacío en el cuerpo de la solicitud.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> manejarCuerpoInvalido(
            HttpMessageNotReadableException ex) {

        return responder(HttpStatus.BAD_REQUEST,
                "El cuerpo de la solicitud no es válido.");
    }

    // Parámetro de ruta con un tipo incorrecto (por ejemplo, /api/productos/abc).
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> manejarParametroInvalido(
            MethodArgumentTypeMismatchException ex) {

        return responder(HttpStatus.BAD_REQUEST,
                "El parámetro '" + ex.getName() + "' no es válido.");
    }

    // Violación de restricciones de la base de datos (duplicados, nulos, etc.).
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> manejarIntegridad(
            DataIntegrityViolationException ex) {

        log.warn("Violación de integridad de datos: {}",
                ex.getMostSpecificCause().getMessage());

        return responder(HttpStatus.CONFLICT,
                "Los datos enviados duplican un registro existente "
                        + "o incumplen una restricción.");
    }

    // Resto de RuntimeException.
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> manejarRuntime(
            RuntimeException ex) {

        // Excepciones de Spring que ya traen su propio código HTTP.
        if (ex instanceof ErrorResponse errorResponse) {
            return responder(
                    HttpStatus.valueOf(errorResponse.getStatusCode().value()),
                    ex.getMessage());
        }

        // Las reglas de negocio de los servicios lanzan RuntimeException("mensaje").
        if (ex.getClass() == RuntimeException.class
                && ex.getMessage() != null) {

            return responder(HttpStatus.BAD_REQUEST, ex.getMessage());
        }

        // Cualquier otro error inesperado: se registra y no se expone el detalle.
        log.error("Error inesperado", ex);

        return responder(HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno del servidor.");
    }
}
