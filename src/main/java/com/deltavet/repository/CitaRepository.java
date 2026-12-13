package com.deltavet.repository;

import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Sede;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CitaRepository extends JpaRepository<Cita, Long>, JpaSpecificationExecutor<Cita> {
    @Override
    @EntityGraph(attributePaths = {"cliente", "mascota", "sede"})
    List<Cita> findAll(Specification<Cita> specification, Sort sort);

    boolean existsByFechaHoraAndSedeAndEstadoNot(LocalDateTime fechaHora, Sede sede, EstadoCita estadoCita);

    List<Cita> findAllByClienteIdOrderByFechaHoraDesc(Long clienteId);

    List<Cita> findAllBySedeIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanAndEstadoNot(
            Long sedeId, LocalDateTime desde, LocalDateTime hasta, EstadoCita estado);
}
