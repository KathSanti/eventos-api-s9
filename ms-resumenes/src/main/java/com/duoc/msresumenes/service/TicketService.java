package com.duoc.msresumenes.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.duoc.msresumenes.dto.TicketMensaje;
import com.duoc.msresumenes.model.Ticket;
import com.duoc.msresumenes.repository.TicketRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;

    @Transactional
    public void guardar(TicketMensaje mensaje) {
        if (mensaje.numeroResumen() == null) {
            // TicketConsumer atrapa este error y manda el mensaje a la cola 2
            throw new IllegalArgumentException("El mensaje no trae numeroResumen");
        }
        if (ticketRepository.existsByNumeroResumen(mensaje.numeroResumen())) {
            return;   // ya estaba guardado no se duplica
        }

        Ticket ticket = new Ticket();
        ticket.setNumeroResumen(mensaje.numeroResumen());
        ticket.setUsuarioId(mensaje.usuarioId());
        ticket.setNombreCliente(mensaje.nombreCliente());
        ticket.setEmailCliente(mensaje.emailCliente());
        ticket.setNombreEvento(mensaje.nombreEvento());
        ticket.setFechaEvento(mensaje.fechaEvento());
        ticket.setCantidad(mensaje.cantidad());
        ticket.setPrecioUnitario(mensaje.precioUnitario());
        ticket.setPrecioTotal(mensaje.precioTotal());
        ticket.setFechaCompra(mensaje.fechaCompra());
        ticket.setFechaRegistro(LocalDateTime.now());
        ticketRepository.save(ticket);
    }
}