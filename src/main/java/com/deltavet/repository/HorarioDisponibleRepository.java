package com.deltavet.repository;

import com.deltavet.model.EstadoCita;
import com.deltavet.model.HorarioDisponible;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HorarioDisponibleRepository extends JpaRepository<HorarioDisponible, Long> {
    boolean existsBySedeIdAndInicio(Long sedeId, LocalDateTime inicio);

    List<HorarioDisponible> findAllBySedeIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(
            Long sedeId, LocalDateTime desde, LocalDateTime hasta);

    /** Published times in the range that no active appointment occupies yet. */
    @Query("""
            select h from HorarioDisponible h
            where h.sede.id = :sedeId and h.inicio >= :desde and h.inicio < :hasta and h.inicio > :ahora
              and not exists (
                select 1 from Cita c
                where c.sede = h.sede and c.fechaHora = h.inicio and c.estado <> :cancelada)
            order by h.inicio
            """)
    List<HorarioDisponible> libres(
            @Param("sedeId") Long sedeId,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("ahora") LocalDateTime ahora,
            @Param("cancelada") EstadoCita cancelada);

    /** Locks the row so two bookings of the same time are serialised; call it inside a transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HorarioDisponible h where h.sede.id = :sedeId and h.inicio = :inicio")
    Optional<HorarioDisponible> bloquear(@Param("sedeId") Long sedeId, @Param("inicio") LocalDateTime inicio);
}
