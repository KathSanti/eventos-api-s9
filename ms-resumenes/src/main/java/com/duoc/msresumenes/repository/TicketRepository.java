package com.duoc.msresumenes.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.duoc.msresumenes.model.Ticket;

// Acceso a la tabla ticket que llegaron de la cola 1 
public interface TicketRepository extends JpaRepository<Ticket, Long> {

    boolean existsByNumeroResumen(Long numeroResumen);

    Optional<Ticket> findByNumeroResumen(Long numeroResumen);
}