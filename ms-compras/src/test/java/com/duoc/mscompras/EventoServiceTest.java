package com.duoc.mscompras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.duoc.mscompras.dto.EventoRequest;
import com.duoc.mscompras.dto.EventoResponse;
import com.duoc.mscompras.exception.ApiException;
import com.duoc.mscompras.model.Evento;
import com.duoc.mscompras.repository.EventoRepository;
import com.duoc.mscompras.service.EventoService;

@ExtendWith(MockitoExtension.class)
class EventoServiceTest {

    @Mock
    private EventoRepository eventoRepository;

    @InjectMocks
    private EventoService eventoService;

    @Test
    void elCatalogoNoMuestraEventosQueYaPasaron() {
        when(eventoRepository.findByDisponibleTrueOrderByFechaAsc()).thenReturn(List.of(
                evento("Evento pasado", LocalDate.now().minusDays(1)),
                evento("Evento futuro", LocalDate.now().plusDays(5))));

        List<EventoResponse> catalogo = eventoService.listarDisponibles();

        assertThat(catalogo).extracting(EventoResponse::nombre).containsExactly("Evento futuro");
    }

    @Test
    void noSePuedenCrearDosEventosConElMismoNombre() {
        when(eventoRepository.findByNombreIgnoreCase("Rock Fest"))
                .thenReturn(Optional.of(evento("Rock Fest", LocalDate.now().plusDays(5))));

        EventoRequest repetido = new EventoRequest("Rock Fest", LocalDate.now().plusDays(30), new BigDecimal("9990"));

        assertThatThrownBy(() -> eventoService.crear(repetido))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT);   // 409

        verify(eventoRepository, never()).save(any());
    }

    private Evento evento(String nombre, LocalDate fecha) {
        Evento evento = new Evento();
        evento.setNombre(nombre);
        evento.setFecha(fecha);
        evento.setPrecio(new BigDecimal("10000"));
        evento.setDisponible(true);
        return evento;
    }
}
