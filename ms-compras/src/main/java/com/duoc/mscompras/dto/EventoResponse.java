package com.duoc.mscompras.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.duoc.mscompras.model.Evento;

// Lo que podrá ver cualquier persona información del evento 
public record EventoResponse(
        String nombre,
        LocalDate fecha,
        BigDecimal precio
) {

    public static EventoResponse desde(Evento evento) {
        return new EventoResponse(evento.getNombre(), evento.getFecha(), evento.getPrecio());
    }
}
