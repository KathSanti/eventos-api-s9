package com.duoc.msbff.exception;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

// Traduce las excepciones a respuestas JSON
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // El microservicio respondió con error (400, 401, 403, 404, 409, 503...):
    // el BFF le devuelve al frontend el MISMO código y el MISMO JSON
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<?> errorDelMicroservicio(RestClientResponseException ex) {
        String cuerpo = ex.getResponseBodyAsString();
        if (cuerpo.isBlank()) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            return respuesta(status != null ? status : HttpStatus.BAD_GATEWAY, "Error en el microservicio");
        }
        return ResponseEntity.status(ex.getStatusCode()).contentType(MediaType.APPLICATION_JSON).body(cuerpo);
    }

    // El microservicio no responde 503
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> microservicioCaido(ResourceAccessException ex) {
        log.error("No se pudo conectar con un microservicio", ex);
        return respuesta(HttpStatus.SERVICE_UNAVAILABLE, "El microservicio no está disponible en este momento");
    }

    // Sin rol
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> sinRol(AccessDeniedException ex) {
        return respuesta(HttpStatus.FORBIDDEN, "No tienes el rol necesario para esta acción");
    }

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

    // JSON de respuesta para todos los errores
    private ResponseEntity<Map<String, Object>> respuesta(HttpStatus status, String mensaje) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("mensaje", mensaje);
        return ResponseEntity.status(status).body(body);
    }
}