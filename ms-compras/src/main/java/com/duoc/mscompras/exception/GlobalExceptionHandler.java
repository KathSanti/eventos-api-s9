package com.duoc.mscompras.exception;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.amqp.AmqpException;

// Convierte cualquier error en el mismo JSON:
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // Errores de negocio: 404, 409 o 403 (compra ajena)
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> errorDeNegocio(ApiException ex) {
        return respuesta(ex.getStatus(), ex.getMessage());
    }

    // @PreAuthorize: tiene token, pero no el rol 403
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> sinRol(AccessDeniedException ex) {
        return respuesta(HttpStatus.FORBIDDEN, "No tienes el rol necesario para esta acción");
    }

    // @Valid: algún campo del body no cumple (@NotBlank, @Email, @Min...) lanza 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validacion(MethodArgumentNotValidException ex) {
        String mensaje = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Datos inválidos");
        return respuesta(HttpStatus.BAD_REQUEST, mensaje);
    }

    // El body no es un JSON válido lanza 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> jsonInvalido(HttpMessageNotReadableException ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido");
    }

    // Parámetro con formato malo, por ejemplo /api/compras/abc  400
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> tipoInvalido(MethodArgumentTypeMismatchException ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "Formato inválido para el parámetro '" + ex.getName() + "'");
    }

    // RabbitMQ caído si la compra no se guarda el @Transactional la deshace y se responde 503
    @ExceptionHandler(AmqpException.class)
    public ResponseEntity<Map<String, Object>> rabbitNoDisponible(AmqpException ex) {
        log.error("No se pudo publicar en RabbitMQ", ex);
        return respuesta(HttpStatus.SERVICE_UNAVAILABLE, "La cola de mensajes no está disponible");
    }

    // Cualquier otro error no controlado 500
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> general(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatus status = HttpStatus.resolve(errorResponse.getStatusCode().value());
            if (status != null) {
                return respuesta(status, status.getReasonPhrase());
            }
        }
        log.error("Error no controlado", ex);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");
    }

    //Cuerpo de las respuesta 
    private ResponseEntity<Map<String, Object>> respuesta(HttpStatus status, String mensaje) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("mensaje", mensaje);
        return ResponseEntity.status(status).body(body);
    }
}
