package com.duoc.mscompras.dto;

import java.time.LocalDateTime;

public record TicketErrorMensaje(
        String motivo,            // ApiException
        int codigoHttp,    
        CompraRequest solicitud,  // lo que mandó el cliente, para revisarlo después
        LocalDateTime fecha
) {}
