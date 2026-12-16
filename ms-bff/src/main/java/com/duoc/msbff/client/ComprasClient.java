package com.duoc.msbff.client;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// Llamadas HTTP del BFF a ms-compras 
@Component
public class ComprasClient {

    private final RestClient http;

    @Autowired
    public ComprasClient(@Value("${app.compras.url}") String url) {
        this(RestClient.builder(), url);
    }

    // Lo usan los tests para conectar un servidor falso
    ComprasClient(RestClient.Builder builder, String url) {
        this.http = builder.baseUrl(url).requestInterceptor(ReenvioToken.interceptor()).build();
    }

    public ResponseEntity<String> listarEventos() {
        return http.get().uri("/api/eventos").retrieve().toEntity(String.class);
    }

    public ResponseEntity<String> crearEvento(String json) {
        return http.post().uri("/api/eventos")
                .contentType(MediaType.APPLICATION_JSON).body(json)
                .retrieve().toEntity(String.class);
    }

    // PRODUCE: ms-compras guarda la compra y publica el ticket en la cola 1
    public ResponseEntity<String> comprar(String json) {
        return http.post().uri("/api/compras")
                .contentType(MediaType.APPLICATION_JSON).body(json)
                .retrieve().toEntity(String.class);
    }

    public ResponseEntity<String> misCompras() {
        return http.get().uri("/api/compras").retrieve().toEntity(String.class);
    }

    public ResponseEntity<String> estadisticas() {
        return http.get().uri("/api/compras/estadisticas").retrieve().toEntity(String.class);
    }
}