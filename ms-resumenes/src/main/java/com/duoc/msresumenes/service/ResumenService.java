package com.duoc.msresumenes.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.duoc.msresumenes.dto.ArchivoResumen;
import com.duoc.msresumenes.dto.CompraDto;
import com.duoc.msresumenes.exception.ApiException;
import com.duoc.msresumenes.model.Asset;
import com.duoc.msresumenes.model.Ticket;
import com.duoc.msresumenes.repository.S3Repository;
import com.duoc.msresumenes.repository.TicketRepository;


@Service
public class ResumenService {

    private static final long TAMANO_MAXIMO = 1024 * 1024; // 1 MB

    private final TicketRepository ticketRepository;
    private final S3Repository s3Repository;
    private final GeneradorResumen generador;

    public ResumenService(TicketRepository ticketRepository, S3Repository s3Repository, GeneradorResumen generador) {
        this.ticketRepository = ticketRepository;
        this.s3Repository = s3Repository;
        this.generador = generador;
    }

    // Genera el resumen como archivo físico (se descarga al computador
    public ArchivoResumen generarArchivo(Long numero) {
        validarNumero(numero);
        CompraDto compra = buscarCompra(numero);
        return new ArchivoResumen(generador.nombreArchivo(numero), GeneradorResumen.CONTENT_TYPE, generador.generar(compra));
    }

    // Genera el resumen y lo sube a S3 en la carpeta {numero}
    public Asset subirAS3(Long numero) {
        ArchivoResumen archivo = generarArchivo(numero);
        return s3Repository.subir(claveDe(numero), archivo.contenido(), archivo.contentType());
    }

    //reemplaza el archivo de S3 por uno corregido (form-data, campo "file")
    public Asset modificarEnS3(Long numero, MultipartFile archivo) {
        String key = claveExistente(numero);
        validarArchivo(archivo);
        try {
            return s3Repository.subir(key, archivo.getBytes(), GeneradorResumen.CONTENT_TYPE);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el archivo recibido", e);
        }
    }

    // DESCARGAR el archivo guardado en S3
    public ArchivoResumen descargarDeS3(Long numero) {
        String key = claveExistente(numero);
        return new ArchivoResumen(generador.nombreArchivo(numero), GeneradorResumen.CONTENT_TYPE, s3Repository.descargar(key));
    }

    //Borrar el archivo de S3
    public void eliminarDeS3(Long numero) {
        s3Repository.eliminar(claveExistente(numero));
    }

    

    private String claveDe(Long numero) {
        return numero + "/" + generador.nombreArchivo(numero);
    }

    private CompraDto buscarCompra(Long numero) {
        Ticket t = ticketRepository.findByNumeroResumen(numero)
                .orElseThrow(() -> ApiException.noEncontrado(
                        "El ticket N° " + numero + " no está guardado. Procesa la cola primero: POST /api/resumenes/procesar"));
        return new CompraDto(t.getNumeroResumen(), t.getNombreCliente(), t.getEmailCliente(),
                t.getNombreEvento(), String.valueOf(t.getFechaEvento()), t.getCantidad(),
                t.getPrecioUnitario(), t.getPrecioTotal(), String.valueOf(t.getFechaCompra()));
    }


    // Antes de tocar S3: el ticket tiene que estar guardado en la tabla
    private String claveExistente(Long numero) {
        validarNumero(numero);
        buscarCompra(numero);    // 404 si no est en la tabla 
        String key = claveDe(numero);
        if (!s3Repository.existe(key)) {
            throw ApiException.noEncontrado(
                    "El resumen N° " + numero + " no está en S3. Súbelo primero con POST /api/resumenes/" + numero + "/s3");
        }
        return key;
    }

    private void validarNumero(Long numero) {
        if (numero == null || numero < 1) {
            throw ApiException.solicitudInvalida("El número de resumen debe ser un entero mayor que 0");
        }
    }

    // Solo formato txt y hasta 1MB 
    private void validarArchivo(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw ApiException.solicitudInvalida("Debes adjuntar un archivo en el campo 'file'");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw ApiException.solicitudInvalida("El archivo supera el máximo de 1 MB");
        }
        String nombre = archivo.getOriginalFilename() == null ? "" : archivo.getOriginalFilename().toLowerCase(Locale.ROOT);
        String tipo = archivo.getContentType() == null ? "" : archivo.getContentType().toLowerCase(Locale.ROOT);
        if (!tipo.startsWith("text/plain") && !nombre.endsWith(".txt")) {
            throw ApiException.solicitudInvalida("Solo se aceptan archivos de texto (.txt)");
        }
    }
}