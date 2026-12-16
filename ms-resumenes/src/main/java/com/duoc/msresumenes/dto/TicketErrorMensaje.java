package com.duoc.msresumenes.dto;

import java.time.LocalDateTime;

// Lo que va a la cola 2 cuando ms-resumenes no puede guardar un ticket
public record TicketErrorMensaje(String motivo, TicketMensaje ticket, LocalDateTime fecha) {}