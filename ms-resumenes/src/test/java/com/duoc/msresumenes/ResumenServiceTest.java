package com.duoc.msresumenes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.duoc.msresumenes.dto.ArchivoResumen;
import com.duoc.msresumenes.exception.ApiException;
import com.duoc.msresumenes.model.Asset;
import com.duoc.msresumenes.repository.S3Repository;
import com.duoc.msresumenes.service.GeneradorResumen;
import com.duoc.msresumenes.service.ResumenService;

import com.duoc.msresumenes.model.Ticket;
import com.duoc.msresumenes.repository.TicketRepository;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Pruebas unitarias ResumenService simulando 
class ResumenServiceTest {

    private S3EnMemoria s3;
    private ResumenService servicio;

    @BeforeEach
    void preparar() {
        s3 = new S3EnMemoria();
        // La tabla "ticket" falsa solo existe el ticket 15. Cualquier otro número no está guardado
        TicketRepository tickets = mock(TicketRepository.class);
        when(tickets.findByNumeroResumen(15L)).thenReturn(Optional.of(ticket15()));
        servicio = new ResumenService(tickets, s3, new GeneradorResumen());
    }

    @Test
    void generaElArchivoConLosDatosDeLaCompra() {
        ArchivoResumen archivo = servicio.generarArchivo(15L);

        String texto = new String(archivo.contenido(), StandardCharsets.UTF_8);
        assertThat(archivo.nombreArchivo()).isEqualTo("resumen-compra-15.txt");
        assertThat(texto).contains("RESUMEN DE COMPRA N° 15", "Ana Pérez", "Festival de Jazz", "20-03-2027");
    }

    @Test
    void subeAS3EnLaCarpetaDelNumero() {
        Asset asset = servicio.subirAS3(15L);

        assertThat(asset.getKey()).isEqualTo("15/resumen-compra-15.txt");
        assertThat(asset.getCarpeta()).isEqualTo("15/");
        assertThat(s3.existe("15/resumen-compra-15.txt")).isTrue();
    }

    @Test
    void modificarReemplazaElContenido() {
        servicio.subirAS3(15L);
        MockMultipartFile corregido = new MockMultipartFile(
                "file", "resumen-corregido.txt", "text/plain", "contenido corregido".getBytes(StandardCharsets.UTF_8));

        servicio.modificarEnS3(15L, corregido);

        String descargado = new String(servicio.descargarDeS3(15L).contenido(), StandardCharsets.UTF_8);
        assertThat(descargado).isEqualTo("contenido corregido");
    }

    @Test
    void modificarSinHaberSubidoResponde404() {
        MockMultipartFile archivo = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        assertThatThrownBy(() -> servicio.modificarEnS3(15L, archivo))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
    }

    @Test
    void modificarConUnArchivoQueNoEsTxtResponde400() {
        servicio.subirAS3(15L);
        MockMultipartFile pdf = new MockMultipartFile("file", "a.pdf", "application/pdf", "x".getBytes());

        assertThatThrownBy(() -> servicio.modificarEnS3(15L, pdf))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST);
    }

    @Test
    void despuesDeBorrarYaNoSePuedeDescargar() {
        servicio.subirAS3(15L);

        servicio.eliminarDeS3(15L);

        assertThatThrownBy(() -> servicio.descargarDeS3(15L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
    }

    @Test
    void compraInexistenteResponde404() {
        assertThatThrownBy(() -> servicio.subirAS3(99L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
    }

    @Test
    void numeroMenorQueUnoResponde400() {
        assertThatThrownBy(() -> servicio.generarArchivo(0L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST);
    }

    //Seguridad

    @Test
    void siElTicketNoEstaEnLaTablaNoSeDescargaAunqueEsteEnS3() {
        // El archivo está en S3, pero el ticket 99 no llegó por la cola 1
        s3.subir("99/resumen-compra-99.txt", "archivo suelto".getBytes(), "text/plain");

        assertThatThrownBy(() -> servicio.descargarDeS3(99L))
                .isInstanceOf(ApiException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);       // 404
    }

    // El ticket 15, como quedó guardado en la tabla después de procesar la cola 1
    private Ticket ticket15() {
        Ticket ticket = new Ticket();
        ticket.setNumeroResumen(15L);
        ticket.setNombreCliente("Ana Pérez");
        ticket.setEmailCliente("ana@correo.cl");
        ticket.setNombreEvento("Festival de Jazz");
        ticket.setFechaEvento(LocalDate.of(2027, 3, 20));
        ticket.setCantidad(2);
        ticket.setPrecioUnitario(new BigDecimal("18000"));
        ticket.setPrecioTotal(new BigDecimal("36000"));
        ticket.setFechaCompra(LocalDateTime.of(2026, 11, 12, 10, 30));
        ticket.setFechaRegistro(LocalDateTime.now());
        return ticket;
    }
  

    /** "Bucket" en memoria: un Map clave -> contenido. */
    static class S3EnMemoria implements S3Repository {
        private final Map<String, byte[]> archivos = new HashMap<>();

        @Override
        public Asset subir(String key, byte[] contenido, String contentType) {
            archivos.put(key, contenido);
            return Asset.builder()
                    .key(key)
                    .carpeta(key.substring(0, key.lastIndexOf('/') + 1))
                    .nombreArchivo(key.substring(key.lastIndexOf('/') + 1))
                    .contentType(contentType)
                    .tamanoBytes(contenido.length)
                    .build();
        }

        @Override
        public byte[] descargar(String key) {
            return archivos.get(key);
        }

        @Override
        public boolean existe(String key) {
            return archivos.containsKey(key);
        }

        @Override
        public void eliminar(String key) {
            archivos.remove(key);
        }
    }
}