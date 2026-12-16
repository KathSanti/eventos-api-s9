package com.duoc.msresumenes.controller;

import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.duoc.msresumenes.messaging.TicketConsumer;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/resumenes")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class TicketController {

    private final TicketConsumer ticketConsumer;

    // endpoint adicional consume la cola 1 y guarda los tickets en la tabla "ticket"
    @PostMapping("/procesar")
    public Map<String, Integer> procesarCola() {
        return Map.of("ticketsGuardados", ticketConsumer.procesarCola());
    }
}