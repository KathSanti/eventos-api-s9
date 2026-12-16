package com.duoc.msresumenes.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration 
public class RabbitMQConfig {

    //Creamos la variables de contrato ms-resumenes también los usa 

    public static final String EXCHANGE = "compras.exchange";
    public static final String COLA_TICKET = "boletas.queue";
    public static final String COLA_TICKET_ERROR = "boletas_error.queue";
    public static final String ROUTING_KEY = "boleta.creada";
    public static final String ROUTING_KEY_ERROR = "boleta.error";

    //El directorio de exchange recibirá la boleta y la envirá según la llave de su ruta 
    @Bean 
    public DirectExchange comprasExchange() {
        return new DirectExchange(EXCHANGE);
    }

    // Cola dirable, no se pierde si se reinicia el broker de RabbitMQ
    @Bean
    public Queue colaTicket() {
        return new Queue(COLA_TICKET, true);
    }

    @Bean
    public Queue colaTicketError() {
        return new Queue(COLA_TICKET_ERROR, true);
    }

    // Binding: une el exchange con la cola. Lo que llegue con la key "boleta.creada" va a "boletas.queue"
    @Bean
    public Binding bindingBoletas() {
        return BindingBuilder.bind(colaTicket()).to(comprasExchange()).with(ROUTING_KEY);
    }
    // Binding: lo que llegue con la key "boleta.error" va a "boletas_error.queue"
    @Bean
    public Binding bindingBoletasError() {
        return BindingBuilder.bind(colaTicketError()).to(comprasExchange()).with(ROUTING_KEY_ERROR);
    }


    // Configuramos el convertidor de JSON sin el solo se envían bytes
    @Bean
    public MessageConverter convertidorJson() {
        return new JacksonJsonMessageConverter();
    }
    
}
