package com.duoc.mscompras.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.duoc.mscompras.model.Compra;

// Resumen de compra lo que se devuelve al cliente

public record CompraResponse(
        Long numeroResumen,
        String nombreCliente,
        String emailCliente,
        String nombreEvento,
        LocalDate fechaEvento,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal precioTotal,
        LocalDateTime fechaCompra,
        boolean activa
) {

    public static CompraResponse desde(Compra compra) {
        return new CompraResponse(
                compra.getId(),
                compra.getNombreCliente(),
                compra.getEmailCliente(),
                compra.getEvento().getNombre(),
                compra.getEvento().getFecha(),
                compra.getCantidad(),
                compra.getPrecioUnitario(),
                compra.getPrecioTotal(),
                compra.getFechaCompra(),
                compra.isActiva());
    }
}
