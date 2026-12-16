package com.duoc.mscompras.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.duoc.mscompras.dto.EventoRequest;
import com.duoc.mscompras.dto.EventoResponse;
import com.duoc.mscompras.exception.ApiException;
import com.duoc.mscompras.model.Evento;
import com.duoc.mscompras.repository.EventoRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EventoService {

    private final EventoRepository eventoRepository;

    // Catálogo público: solo eventos disponibles y que todavía no pasan
    @Transactional(readOnly = true)
    public List<EventoResponse> listarDisponibles() {
        LocalDate hoy = LocalDate.now();
        return eventoRepository.findByDisponibleTrueOrderByFechaAsc().stream()
                .filter(evento -> !evento.getFecha().isBefore(hoy))
                .map(EventoResponse::desde)
                .toList();
    }

    // Crear evento (el controller ya revisó que sea ADMIN)
    @Transactional
    public EventoResponse crear(EventoRequest request) {
        String nombre = request.nombre().trim();
        if (eventoRepository.findByNombreIgnoreCase(nombre).isPresent()) {
            throw ApiException.conflicto("Ya existe un evento con el nombre '" + nombre + "'");   // 409
        }
        Evento evento = new Evento();
        evento.setNombre(nombre);
        evento.setFecha(request.fecha());
        evento.setPrecio(request.precio());
        evento.setDisponible(true);
        return EventoResponse.desde(eventoRepository.save(evento));
    }
}
