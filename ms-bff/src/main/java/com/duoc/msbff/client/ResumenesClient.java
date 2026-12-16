package com.duoc.msbff.client;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// Llamadas HTTP del BFF a ms-resumenes (el CONSUMIDOR de la cola 1 + S3)
@Component
public class ResumenesClient {

    private final RestClient http;

    @Autowired
    public ResumenesClient(@Value("${app.resumenes.url}") String url) {
        this(RestClient.builder(), url);
    }

    // Lo usan los tests para conectar un servidor falso
    ResumenesClient(RestClient.Builder builder, String url) {
        this.http = builder.baseUrl(url).requestInterceptor(ReenvioToken.interceptor()).build();
    }

    // CONSUME: ms-resumenes saca los tickets de la cola 1 y los guarda en la tabla "ticket"
    public ResponseEntity<String> procesarCola() {
        return http.post().uri("/api/resumenes/procesar").retrieve().toEntity(String.class);
    }

    // Genera el resumen y lo sube a S3
    public ResponseEntity<String> subirAS3(Long numero) {
        return http.post().uri("/api/resumenes/{numero}/s3", numero).retrieve().toEntity(String.class);
    }

    // Descarga el .txt guardado en S3
    public ResponseEntity<byte[]> descargarDeS3(Long numero) {
        return http.get().uri("/api/resumenes/{numero}/s3", numero).retrieve().toEntity(byte[].class);
    }
}