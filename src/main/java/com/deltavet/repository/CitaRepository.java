package com.deltavet.repository;

import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Sede;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CitaRepository extends JpaRepository<Cita, Long> {
    boolean existsByFechaHoraAndSedeAndEstadoNot(LocalDateTime fechaHora, Sede sede, EstadoCita estadoCita);

    List<Cita> findAllByClienteIdOrderByFechaHoraDesc(Long clienteId);
}
