package com.duoc.mscompras;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservicio de COMPRAS.
 *
 * Es el dueño de su propia base de datos (MySQL): eventos y compras.
 * Cada compra genera un "resumen de compra" (la boleta). En el sprint de la semana 7
 * esa boleta se enviará a RabbitMQ para que ms-resumenes la guarde en Oracle Cloud.
 */
@SpringBootApplication
public class MsComprasApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsComprasApplication.class, args);
    }
}
