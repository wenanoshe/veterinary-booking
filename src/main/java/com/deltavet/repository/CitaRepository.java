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
    @EntityGraph(attributePaths = {"cliente", "mascota", "sede", "doctor"})
    List<Cita> findAll(Specification<Cita> specification, Sort sort);

    boolean existsByFechaHoraAndSedeAndEstadoNot(LocalDateTime fechaHora, Sede sede, EstadoCita estadoCita);

    List<Cita> findAllByClienteIdOrderByFechaHoraDesc(Long clienteId);

    /** True when the doctor already has another appointment at that time that is not cancelled. */
    boolean existsByDoctorIdAndFechaHoraAndEstadoNotAndIdNot(
            Long doctorId, LocalDateTime fechaHora, EstadoCita estado, Long id);

    List<Cita> findAllByDoctorIdAndFechaHoraAfter(Long doctorId, LocalDateTime desde);

    List<Cita> findAllBySedeIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanAndEstadoNot(
            Long sedeId, LocalDateTime desde, LocalDateTime hasta, EstadoCita estado);
}
