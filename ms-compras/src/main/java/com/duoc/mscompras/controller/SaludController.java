package com.duoc.mscompras.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// GitHub Actions llama a /salud después de desplegar para saber si la app levantó
@RestController
public class SaludController {

    @GetMapping("/salud")
    public Map<String, Object> salud() {
        return Map.of("estado", "OK", "servicio", "ms-compras");
    }
}
