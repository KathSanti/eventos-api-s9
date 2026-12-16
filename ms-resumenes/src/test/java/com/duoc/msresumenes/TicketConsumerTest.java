package com.duoc.msresumenes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.ParameterizedTypeReference;

import com.duoc.msresumenes.config.RabbitMQConfig;
import com.duoc.msresumenes.dto.TicketErrorMensaje;
import com.duoc.msresumenes.dto.TicketMensaje;
import com.duoc.msresumenes.messaging.TicketConsumer;
import com.duoc.msresumenes.service.TicketService;

// El consumidor de la cola 1, sin un RabbitMQ real (el RabbitTemplate es un mock)
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class TicketConsumerTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private TicketService ticketService;

    @InjectMocks
    private TicketConsumer ticketConsumer;

    private final TicketMensaje ticket = new TicketMensaje(15L, "oid-ana", "Ana Pérez", "ana@correo.cl",
            "Rock Fest", LocalDate.now().plusDays(10), 2,
            new BigDecimal("12500"), new BigDecimal("25000"), LocalDateTime.now());

    @Test
    void guardaLosTicketsDeLaCola1() {
        // La cola tiene 1 mensaje: la primera vez entrega el ticket, la segunda dice "vacía" (null)
        when(rabbitTemplate.receiveAndConvert(eq(RabbitMQConfig.COLA_TICKET), any(ParameterizedTypeReference.class)))
                .thenReturn(ticket).thenReturn(null);

        assertThat(ticketConsumer.procesarCola()).isEqualTo(1);

        verify(ticketService).guardar(ticket);
        verify(rabbitTemplate, never()).convertAndSend(eq(RabbitMQConfig.EXCHANGE),
                eq(RabbitMQConfig.ROUTING_KEY_ERROR), any(TicketErrorMensaje.class));
    }

    @Test
    void siNoSePuedeGuardarLoMandaALaCola2() {
        when(rabbitTemplate.receiveAndConvert(eq(RabbitMQConfig.COLA_TICKET), any(ParameterizedTypeReference.class)))
                .thenReturn(ticket).thenReturn(null);
        doThrow(new IllegalArgumentException("falló el guardado")).when(ticketService).guardar(ticket);

        assertThat(ticketConsumer.procesarCola()).isZero();

        verify(rabbitTemplate).convertAndSend(eq(RabbitMQConfig.EXCHANGE),
                eq(RabbitMQConfig.ROUTING_KEY_ERROR), any(TicketErrorMensaje.class));   // cola 2
    }

    @Test
    void conLaColaVaciaNoGuardaNada() {
        when(rabbitTemplate.receiveAndConvert(eq(RabbitMQConfig.COLA_TICKET), any(ParameterizedTypeReference.class)))
                .thenReturn(null);

        assertThat(ticketConsumer.procesarCola()).isZero();

        verify(ticketService, never()).guardar(any());
    }
}