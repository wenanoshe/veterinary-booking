package com.deltavet.repository;

import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Sede;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface CitaRepository extends JpaRepository<Cita, Long> {
    boolean existsByFechaHoraAndSedeAndEstadoNot(LocalDateTime fechaHora, Sede sede, EstadoCita estadoCita);

    List<Cita> findAllByClienteIdOrderByFechaHoraDesc(Long clienteId);

    @Query ("""
            SELECT DISTINCT c FROM Cita c
            JOIN FETCH c.cliente cl
            JOIN FETCH c.mascota m
            LEFT JOIN FETCH c.sede s
            ORDER BY c.fechaHora ASC
        """)
    List<Cita>findAllConDetalleOrderByFechaHoraAsc();

    @Query("""
            SELECT DISTINCT c FROM Cita c 
            JOIN FETCH c.cliente cl
            JOIN FETCH c.mascota m
            LEFT JOIN FETCH c.sede s
            ORDER BY c.fechaHora ASC
            """)
    List<Cita>buscarPorRangoFecha(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin);

    @Query("""
            SELECT DISTINCT c FROM Cita c 
            JOIN FETCH c.cliente cl
            JOIN FETCH c.mascota m
            LEFT JOIN FETCH c.sede s
            ORDER BY c.fechaHora ASC
            """)
    List<Cita>buscarPorTermino(@Param("termino")String termino);

    @Query("""
        SELECT DISTINCT c FROM Cita c
        JOIN FETCH c.cliente cl
        JOIN FETCH c.mascota m
        LEFT JOIN FETCH c.sede s
        WHERE LOWER(cl.dni) LIKE LOWER(CONCAT('%', :dni, '%'))
        ORDER BY c.fechaHora ASC
        """)
    List<Cita> buscarPorDni(@Param("dni") String dni);
}

