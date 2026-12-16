package com.duoc.msbff.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.duoc.msbff.client.ComprasClient;
import com.duoc.msbff.client.ResumenesClient;

// Backend for Frontend como única puerta del frontend.

@RestController
@RequestMapping("/bff")
@PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
public class BffController {

    private final ComprasClient compras;
    private final ResumenesClient resumenes;

    public BffController(ComprasClient compras, ResumenesClient resumenes) {
        this.compras = compras;
        this.resumenes = resumenes;
    }

    // Eventos ms-compras

    @GetMapping("/eventos")
    public ResponseEntity<String> eventos() {
        return json(compras.listarEventos());
    }

    @PostMapping("/eventos")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> crearEvento(@RequestBody String evento) {
        return json(compras.crearEvento(evento));
    }

    // Compras ms-compras

    // Productor la compra se publica en la cola 1
    @PostMapping("/compras")
    @PreAuthorize("hasRole('CLIENTE')")
    public ResponseEntity<String> comprar(@RequestBody String compra) {
        return json(compras.comprar(compra));
    }

    @GetMapping("/compras")
    public ResponseEntity<String> misCompras() {
        return json(compras.misCompras());
    }

    @GetMapping("/estadisticas")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> estadisticas() {
        return json(compras.estadisticas());
    }

    // Resúmenes ms-resumenes

    // Consumirdor saca los tickets de la cola 1 y los guarda en la tabla "ticket"
    @PostMapping("/procesar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> procesarCola() {
        return json(resumenes.procesarCola());
    }

    @PostMapping("/resumenes/{numero}/s3")
    public ResponseEntity<String> subirAS3(@PathVariable("numero") Long numero) {
        return json(resumenes.subirAS3(numero));
    }

    @GetMapping("/resumenes/{numero}/s3")
    public ResponseEntity<byte[]> descargarDeS3(@PathVariable("numero") Long numero) {
        ResponseEntity<byte[]> archivo = resumenes.descargarDeS3(numero);
        return ResponseEntity.status(archivo.getStatusCode())
                .contentType(MediaType.TEXT_PLAIN)
                .header(HttpHeaders.CONTENT_DISPOSITION, archivo.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .body(archivo.getBody());
    }

    // Devuelve al frontend el mismo código (200, 201...) y el mismo JSON que respondió el microservicio
    private ResponseEntity<String> json(ResponseEntity<String> respuesta) {
        return ResponseEntity.status(respuesta.getStatusCode())
                .contentType(MediaType.APPLICATION_JSON)
                .body(respuesta.getBody());
    }
}