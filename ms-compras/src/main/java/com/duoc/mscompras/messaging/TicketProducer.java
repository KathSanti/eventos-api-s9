package com.duoc.mscompras.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import com.duoc.mscompras.config.RabbitMQConfig;
import com.duoc.mscompras.dto.TicketErrorMensaje;
import com.duoc.mscompras.dto.TicketMensaje;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TicketProducer {

    private final RabbitTemplate rabbitTemplate;

        // Cola 1 el ticket fue generada correctamente
    public void enviarBoleta(TicketMensaje boleta) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY, boleta);
    }

    // Cola 2 la compra falló
    public void enviarError(TicketErrorMensaje error) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY_ERROR, error);
    }


    
}
