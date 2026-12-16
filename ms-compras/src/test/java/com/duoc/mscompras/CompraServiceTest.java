package com.duoc.mscompras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.duoc.mscompras.dto.CompraRequest;
import com.duoc.mscompras.dto.CompraResponse;
import com.duoc.mscompras.exception.ApiException;
import com.duoc.mscompras.messaging.TicketProducer;
import com.duoc.mscompras.model.Compra;
import com.duoc.mscompras.model.Evento;
import com.duoc.mscompras.repository.CompraRepository;
import com.duoc.mscompras.repository.EventoRepository;
import com.duoc.mscompras.security.UsuarioActual;
import com.duoc.mscompras.service.CompraService;

// Pruebas UNITARIAS del service: sin Spring y sin base de datos (los repositorios son mocks)
@ExtendWith(MockitoExtension.class)
class CompraServiceTest {

    private static final UsuarioActual ANA = new UsuarioActual("oid-ana", List.of("CLIENTE"));
    private static final UsuarioActual LUIS = new UsuarioActual("oid-luis", List.of("CLIENTE"));
    private static final UsuarioActual ADMIN = new UsuarioActual("oid-admin", List.of("ADMIN"));

    @Mock
    private TicketProducer ticketProducer;

    @Mock
    private CompraRepository compraRepository;

    @Mock
    private EventoRepository eventoRepository;

    @InjectMocks
    private CompraService compraService;

    // ---------- Comprar ----------

    @Test
    void calculaElTotalConElPrecioDeLaBd() {
        when(eventoRepository.findByNombreIgnoreCase("Rock Fest")).thenReturn(Optional.of(evento("Rock Fest", true)));
        when(compraRepository.save(any(Compra.class))).thenAnswer(inv -> inv.getArgument(0));

        CompraResponse resumen = compraService.comprar(
                new CompraRequest("Ana Pérez", "ANA@Correo.cl ", " Rock Fest ", 3), ANA);

        assertThat(resumen.precioTotal()).isEqualByComparingTo("37500");   // 3 x 12500
        assertThat(resumen.emailCliente()).isEqualTo("ana@correo.cl");
        assertThat(resumen.activa()).isTrue();
    }

    @Test
    void laCompraQuedaANombreDelUsuarioDelToken() {
        when(eventoRepository.findByNombreIgnoreCase("Rock Fest")).thenReturn(Optional.of(evento("Rock Fest", true)));
        when(compraRepository.save(any(Compra.class))).thenAnswer(inv -> inv.getArgument(0));

        compraService.comprar(new CompraRequest("Ana", "ana@correo.cl", "Rock Fest", 1), ANA);

        verify(compraRepository).save(argThat(compra -> "oid-ana".equals(compra.getUsuarioId())));
    }

    @Test
    void eventoNoDisponibleNoSePuedeComprar() {
        when(eventoRepository.findByNombreIgnoreCase("Rock Fest")).thenReturn(Optional.of(evento("Rock Fest", false)));

        assertThatThrownBy(() -> compraService.comprar(
                new CompraRequest("Ana", "ana@correo.cl", "Rock Fest", 1), ANA))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.CONFLICT);   // 409

        verify(compraRepository, never()).save(any());   // no se guardó nada
        verify(ticketProducer).enviarError(argThat(error -> error.codigoHttp() == 409));   // cola 2
    }


    // Colas de RabbitMQ 

    @Test
    void unaCompraExitosaVaALaCola1() {
        when(eventoRepository.findByNombreIgnoreCase("Rock Fest")).thenReturn(Optional.of(evento("Rock Fest", true)));
        when(compraRepository.save(any(Compra.class))).thenAnswer(inv -> inv.getArgument(0));

        compraService.comprar(new CompraRequest("Ana", "ana@correo.cl", "Rock Fest", 2), ANA);

        verify(ticketProducer).enviarBoleta(any());
        verify(ticketProducer, never()).enviarError(any());
    }

    @Test
    void eventoInexistenteVaALaCola2() {
        when(eventoRepository.findByNombreIgnoreCase("No Existe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> compraService.comprar(
                new CompraRequest("Ana", "ana@correo.cl", "No Existe", 1), ANA))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);   // 404

        verify(ticketProducer).enviarError(argThat(error -> error.codigoHttp() == 404));
        verify(ticketProducer, never()).enviarBoleta(any());
    }

    // ---------- Listar y filtrar ----------

    @Test
    void elClienteFiltraSusComprasPorEvento() {
        when(compraRepository.findByUsuarioIdAndActivaTrue("oid-ana")).thenReturn(List.of(
                compra(1L, "oid-ana", "Rock Fest", true),
                compra(2L, "oid-ana", "Jazz Night", true)));

        List<CompraResponse> resultado = compraService.listar("rock fest", ANA);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).nombreEvento()).isEqualTo("Rock Fest");
    }

    @Test
    void elClienteSoloPideSusPropiasCompras() {
        when(compraRepository.findByUsuarioIdAndActivaTrue("oid-luis")).thenReturn(List.of());

        assertThat(compraService.listar(null, LUIS)).isEmpty();

        verify(compraRepository, never()).findAll();   // un cliente nunca pide "todas"
    }

    @Test
    void elAdminVeTodasInclusoDesactivadas() {
        when(compraRepository.findAll()).thenReturn(List.of(
                compra(1L, "oid-ana", "Rock Fest", true),
                compra(2L, "oid-luis", "Rock Fest", false)));

        assertThat(compraService.listar(null, ADMIN)).hasSize(2);
    }

    // ---------- Ver una compra (acceso al recurso) ----------

    @Test
    void elDuenoPuedeVerSuCompra() {
        when(compraRepository.findById(7L)).thenReturn(Optional.of(compra(7L, "oid-ana", "Rock Fest", true)));

        assertThat(compraService.obtener(7L, ANA).numeroResumen()).isEqualTo(7L);
    }

    @Test
    void otroClienteNoPuedeVerUnaCompraAjena() {
        when(compraRepository.findById(7L)).thenReturn(Optional.of(compra(7L, "oid-ana", "Rock Fest", true)));

        assertThatThrownBy(() -> compraService.obtener(7L, LUIS))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.FORBIDDEN);   // 403
    }

    @Test
    void compraDesactivadaNoLaVeElCliente() {
        when(compraRepository.findById(7L)).thenReturn(Optional.of(compra(7L, "oid-ana", "Rock Fest", false)));

        assertThatThrownBy(() -> compraService.obtener(7L, ANA))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);   // 404
    }

    @Test
    void compraDesactivadaSiLaVeElAdmin() {
        when(compraRepository.findById(7L)).thenReturn(Optional.of(compra(7L, "oid-ana", "Rock Fest", false)));

        assertThat(compraService.obtener(7L, ADMIN).activa()).isFalse();
    }

    @Test
    void compraInexistenteResponde404() {
        when(compraRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> compraService.obtener(999L, ADMIN))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
    }

    // ---------- Desactivado lógico ----------

    @Test
    void desactivarMarcaLaCompraYLaGuarda() {
        Compra compra = compra(7L, "oid-ana", "Rock Fest", true);
        when(compraRepository.findById(7L)).thenReturn(Optional.of(compra));

        compraService.desactivar(7L);

        assertThat(compra.isActiva()).isFalse();
        verify(compraRepository).save(compra);
    }

    // ---------- Datos de prueba ----------

    private Evento evento(String nombre, boolean disponible) {
        Evento evento = new Evento();
        evento.setId(1L);
        evento.setNombre(nombre);
        evento.setFecha(LocalDate.now().plusDays(10));
        evento.setPrecio(new BigDecimal("12500"));
        evento.setDisponible(disponible);
        return evento;
    }

    private Compra compra(Long id, String usuarioId, String nombreEvento, boolean activa) {
        Compra compra = new Compra();
        compra.setId(id);
        compra.setNombreCliente("Ana Pérez");
        compra.setEmailCliente("ana@correo.cl");
        compra.setEvento(evento(nombreEvento, true));
        compra.setCantidad(1);
        compra.setPrecioUnitario(new BigDecimal("12500"));
        compra.setPrecioTotal(new BigDecimal("12500"));
        compra.setFechaCompra(LocalDateTime.now());
        compra.setUsuarioId(usuarioId);
        compra.setActiva(activa);
        return compra;
    }
}
