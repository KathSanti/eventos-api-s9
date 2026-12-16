package com.duoc.mscompras.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.duoc.mscompras.model.Compra;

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
    public static TicketMensaje desde(Compra compra) {
        return new TicketMensaje(
                compra.getId(), compra.getUsuarioId(),
                compra.getNombreCliente(), compra.getEmailCliente(),
                compra.getEvento().getNombre(), compra.getEvento().getFecha(),
                compra.getCantidad(), compra.getPrecioUnitario(),
                compra.getPrecioTotal(), compra.getFechaCompra());
    }
}
