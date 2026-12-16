package com.duoc.mscompras.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.duoc.mscompras.dto.CompraRequest;
import com.duoc.mscompras.dto.CompraResponse;
import com.duoc.mscompras.dto.EstadisticaEventoDto;
import com.duoc.mscompras.dto.TicketErrorMensaje;
import com.duoc.mscompras.dto.TicketMensaje;
import com.duoc.mscompras.exception.ApiException;
import com.duoc.mscompras.messaging.TicketProducer;
import com.duoc.mscompras.model.Compra;
import com.duoc.mscompras.model.Evento;
import com.duoc.mscompras.repository.CompraRepository;
import com.duoc.mscompras.repository.EventoRepository;
import com.duoc.mscompras.security.UsuarioActual;


import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CompraService {

    private final CompraRepository compraRepository;
    private final EventoRepository eventoRepository;
    private final TicketProducer ticketProducer;

    // genera el ticket y lo envía a la cola 1.
    // Si algo falla, lo envía a la cola 2 y el cliente igual recibe su error.
    @Transactional
    public CompraResponse comprar(CompraRequest request, UsuarioActual usuario) {
        try {
            String nombreEvento = request.nombreEvento().trim();
            Evento evento = eventoRepository.findByNombreIgnoreCase(nombreEvento)
                    .orElseThrow(() -> ApiException.noEncontrado("No existe un evento con el nombre '" + nombreEvento + "'"));

            if (!evento.isDisponible() || evento.getFecha().isBefore(LocalDate.now())) {
                throw ApiException.conflicto("El evento '" + evento.getNombre() + "' no está disponible para la venta");
            }

            // El total se calcula con el precio de la BD, nunca con uno que mande el cliente
            BigDecimal precioUnitario = evento.getPrecio();
            BigDecimal precioTotal = precioUnitario.multiply(BigDecimal.valueOf(request.cantidad()));

            Compra compra = new Compra();
            compra.setNombreCliente(request.nombreCliente().trim());
            compra.setEmailCliente(request.emailCliente().trim().toLowerCase(Locale.ROOT));
            compra.setEvento(evento);
            compra.setCantidad(request.cantidad());
            compra.setPrecioUnitario(precioUnitario);
            compra.setPrecioTotal(precioTotal);
            compra.setFechaCompra(LocalDateTime.now());
            compra.setUsuarioId(usuario.id());   // dueño = quien viene en el token
            compra.setActiva(true);

            Compra guardada = compraRepository.save(compra);

            ticketProducer.enviarBoleta(TicketMensaje.desde(guardada));   // cola 1: salió bien
            return CompraResponse.desde(guardada);

        } catch (ApiException e) {
            // cola 2: el motivo del error y lo que mandó el cliente
            ticketProducer.enviarError(new TicketErrorMensaje(
                    e.getMessage(), e.getStatus().value(), request, LocalDateTime.now()));
            throw e;   // el cliente igual recibe su 404 o 409
        }
    }

    // Listar compras, con filtro opcional por nombre de evento
    @Transactional(readOnly = true)
    public List<CompraResponse> listar(String nombreEvento, UsuarioActual usuario) {
        List<Compra> compras = usuario.esAdmin()
                ? compraRepository.findAll()                                   // admin: todas
                : compraRepository.findByUsuarioIdAndActivaTrue(usuario.id()); // cliente: solo las suyas

        return compras.stream()
                .filter(compra -> esDelEvento(compra, nombreEvento))
                .map(CompraResponse::desde)
                .toList();
    }

    // Ver una compra por su número de resumen
    @Transactional(readOnly = true)
    public CompraResponse obtener(Long numero, UsuarioActual usuario) {
        Compra compra = compraRepository.findById(numero)
                .orElseThrow(() -> noExiste(numero));

        if (usuario.esAdmin()) {
            return CompraResponse.desde(compra);
        }
        if (!compra.isActiva()) {
            throw noExiste(numero);   // desactivada: para el cliente "ya no existe" (404)
        }
        if (!usuario.id().equals(compra.getUsuarioId())) {
            throw ApiException.prohibido("La compra N° " + numero + " no te pertenece");   // 403
        }
        return CompraResponse.desde(compra);
    }

    // Desactivado lógico: no se borra de la BD, solo queda activa = false (solo ADMIN)
    @Transactional
    public void desactivar(Long numero) {
        Compra compra = compraRepository.findById(numero)
                .orElseThrow(() -> noExiste(numero));
        compra.setActiva(false);
        compraRepository.save(compra);
    }

    // Sin filtro (null o vacío) pasan todas; con filtro, solo las de ese evento
    private boolean esDelEvento(Compra compra, String nombreEvento) {
        if (nombreEvento == null || nombreEvento.isBlank()) {
            return true;
        }
        return compra.getEvento().getNombre().equalsIgnoreCase(nombreEvento.trim());
    }

    private ApiException noExiste(Long numero) {
        return ApiException.noEncontrado("No existe la compra N° " + numero);
    }

    public List<EstadisticaEventoDto> estadisticasPorEvento() {
        Map<String, List<Compra>> comprasPorEvento = compraRepository.findAll().stream()
                .filter(Compra::isActiva)
                .collect(Collectors.groupingBy(c -> c.getEvento().getNombre()));

        return comprasPorEvento.entrySet().stream()
                .map(entry -> new EstadisticaEventoDto(
                        entry.getKey(),
                        entry.getValue().size(),
                        entry.getValue().stream().mapToLong(Compra::getCantidad).sum(),
                        entry.getValue().stream()
                                .map(Compra::getPrecioTotal)
                                .reduce(BigDecimal.ZERO, BigDecimal::add)))
                .sorted(Comparator.comparingLong(EstadisticaEventoDto::entradasVendidas).reversed())
                .toList();
    }
}
