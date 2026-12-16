package com.duoc.msresumenes.messaging;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import com.duoc.msresumenes.config.RabbitMQConfig;
import com.duoc.msresumenes.dto.TicketErrorMensaje;
import com.duoc.msresumenes.dto.TicketMensaje;
import com.duoc.msresumenes.service.TicketService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TicketConsumer {

    private static final Logger log = LoggerFactory.getLogger(TicketConsumer.class);

    private final RabbitTemplate rabbitTemplate;
    private final TicketService ticketService;

    // Saca los mensajes de la cola 1 de a uno hasta que quede vacía
    public int procesarCola() {
        int guardados = 0;
        TicketMensaje ticket;
        while ((ticket = rabbitTemplate.receiveAndConvert(RabbitMQConfig.COLA_TICKET,
                new ParameterizedTypeReference<TicketMensaje>() {})) != null) {
            try {
                ticketService.guardar(ticket);
                guardados++;
            } catch (Exception e) {
                log.error("No se pudo guardar el ticket {}", ticket, e);              // el log
                rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY_ERROR,
                        new TicketErrorMensaje(e.getMessage(), ticket, LocalDateTime.now()));   // cola 2
            }
        }
        return guardados;
    }
}
