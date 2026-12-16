package com.duoc.mscompras.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.duoc.mscompras.dto.CompraRequest;
import com.duoc.mscompras.dto.CompraResponse;
import com.duoc.mscompras.dto.EstadisticaEventoDto;
import com.duoc.mscompras.security.UsuarioActual;
import com.duoc.mscompras.service.CompraService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Compras de entradas. Todo pide token.
 * (@PreAuthorize) revisa el ROL; el service revisa si la compra es tuya.
 */
@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final CompraService compraService;

    // CLIENTE reserva entradas y recibe su resumen de compra
    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public ResponseEntity<CompraResponse> comprar(@Valid @RequestBody CompraRequest request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        CompraResponse resumen = compraService.comprar(request, UsuarioActual.desde(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).body(resumen);   // 201
    }

    // Mis compras. Filtro opcional: /api/compras?evento=Lollapalooza
    // CLIENTE ve solo las suyas activas; ADMIN ve todas (incluso desactivadas)
    @GetMapping
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    public List<CompraResponse> listar(@RequestParam(name = "evento", required = false) String evento,
                                       @AuthenticationPrincipal Jwt jwt) {
        return compraService.listar(evento, UsuarioActual.desde(jwt));
    }

    // Una compra por su número. Si es de otra persona -> 403
    @GetMapping("/{numero}")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    public CompraResponse obtener(@PathVariable("numero") Long numero,
                                  @AuthenticationPrincipal Jwt jwt) {
        return compraService.obtener(numero, UsuarioActual.desde(jwt));
    }

    // Desactivado lógico (NO borra de la BD). Solo ADMIN
    @DeleteMapping("/{numero}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> desactivar(@PathVariable("numero") Long numero) {
        compraService.desactivar(numero);
        return ResponseEntity.noContent().build();   // 204
    }

    @GetMapping("/estadisticas")
    @PreAuthorize("hasRole('ADMIN')")
    public List<EstadisticaEventoDto> estadisticas() {
        return compraService.estadisticasPorEvento();
    }
}
