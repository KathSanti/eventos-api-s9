
package com.duoc.msresumenes;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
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

import com.duoc.msresumenes.dto.TicketMensaje;
import com.duoc.msresumenes.repository.TicketRepository;
import com.duoc.msresumenes.service.TicketService;

// Guardar en la tabla "ticket" lo que llega por la cola 1 (sin base de datos: el repository es un mock)
@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @InjectMocks
    private TicketService ticketService;

    @Test
    void guardaElTicketConLosDatosDelMensaje() {
        ticketService.guardar(mensaje(15L));

        verify(ticketRepository).save(argThat(t ->
                t.getNumeroResumen() == 15L
                        && "Rock Fest".equals(t.getNombreEvento())
                        && t.getFechaRegistro() != null));
    }

    @Test
    void unMensajeRepetidoNoSeGuardaDosVeces() {
        when(ticketRepository.existsByNumeroResumen(15L)).thenReturn(true);

        ticketService.guardar(mensaje(15L));

        verify(ticketRepository, never()).save(any());
    }

    @Test
    void unMensajeSinNumeroLanzaErrorParaQueVayaALaCola2() {
        assertThatThrownBy(() -> ticketService.guardar(mensaje(null)))
                .isInstanceOf(IllegalArgumentException.class);

        verify(ticketRepository, never()).save(any());
    }

    private TicketMensaje mensaje(Long numero) {
        return new TicketMensaje(numero, "oid-ana", "Ana Pérez", "ana@correo.cl", "Rock Fest",
                LocalDate.now().plusDays(10), 2, new BigDecimal("12500"), new BigDecimal("25000"),
                LocalDateTime.now());
    }
}