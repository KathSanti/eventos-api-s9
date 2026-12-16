package com.duoc.msresumenes.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ticket")   // la tabla NUEVA en MySQL (base resumenes_db)
@Getter
@Setter
@NoArgsConstructor
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)   // un ticket por número de resumen
    private Long numeroResumen;

    private String usuarioId;
    private String nombreCliente;
    private String emailCliente;
    private String nombreEvento;
    private LocalDate fechaEvento;
    private Integer cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal precioTotal;
    private LocalDateTime fechaCompra;

    @Column(nullable = false)
    private LocalDateTime fechaRegistro;   // cuándo se sacó de la cola
}