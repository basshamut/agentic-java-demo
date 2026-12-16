package com.demo.agentic.controller;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Manejador global de errores para devolver respuestas claras y accionables en Scalar y REST
 * (especialmente útil al depurar timeouts o respuestas HTTP de Ollama / OpenRouter / OpenAI).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<Map<String, Object>> handleResourceAccess(ResourceAccessException ex) {
        log.error("Error de conexión o timeout con el proveedor LLM", ex);
        return build(HttpStatus.GATEWAY_TIMEOUT, "No se pudo conectar o se agotó el tiempo de espera con el proveedor LLM",
                ex.getMostSpecificCause().getMessage(),
                "Comprueba que Ollama esté activo en http://localhost:11434 o sube AGENTIC_LLM_TIMEOUT_SECONDS en .env.");
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<Map<String, Object>> handleRestClientResponse(RestClientResponseException ex) {
        log.error("El proveedor LLM devolvió HTTP {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
        return build(HttpStatus.BAD_GATEWAY, "El proveedor LLM devolvió error HTTP " + ex.getStatusCode().value(),
                ex.getResponseBodyAsString(),
                "Revisa el nombre del modelo y el soporte de tool calling en .env (en Ollama usa llama3.1:8b o llama3.2:3b).");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        log.warn("!!! [API-ERROR] 400 Bad Request | {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Petición inválida", ex.getMessage(), null);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException ex) {
        log.warn("!!! [API-ERROR] 409 Conflict | {}", ex.getMessage());
        return build(HttpStatus.CONFLICT, "Estado inválido para la operación", ex.getMessage(), null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception ex) {
        String location = ex.getStackTrace().length > 0 ? ex.getStackTrace()[0].toString() : "desconocida";
        log.error("!!! [API-ERROR] 500 {} | message={} | location={}",
                ex.getClass().getSimpleName(), ex.getMessage(), location, ex);
        String detail = ex.getMessage();
        if (detail == null || detail.isBlank()) {
            detail = "En " + location;
        }
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno: " + ex.getClass().getSimpleName(),
                detail,
                "Revisa la consola de Spring Boot para el stacktrace completo.");
    }

    private ResponseEntity<Map<String, Object>> build(HttpStatus status, String error, String detail, String hint) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", error);
        body.put("detail", detail != null ? detail : "");
        if (hint != null) {
            body.put("hint", hint);
        }
        return ResponseEntity.status(status).body(body);
    }
}
