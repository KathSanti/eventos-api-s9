package com.duoc.msresumenes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Contrato los mismos campos que el TicketMensaje de ms-compras
@JsonIgnoreProperties(ignoreUnknown = true)
public record TicketMensaje(

        Long numeroResumen,
        String usuarioId,
        String nombreCliente,
        String emailCliente,
        String nombreEvento,
        LocalDate fechaEvento,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal precioTotal,
        LocalDateTime fechaCompra

) {

}    
