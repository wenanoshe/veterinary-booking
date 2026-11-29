package com.deltavet.repository;

import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CitaRepository extends JpaRepository<Cita, Long> {
    boolean existsByFechaHoraAndEstadoNot(LocalDateTime fechaHora, EstadoCita estadoCita);
}
