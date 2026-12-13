package com.deltavet.repository;

import com.deltavet.model.Doctor;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    List<Doctor> findAllByOrderByNombreAsc();

    @Query("select distinct d from Doctor d join d.sedes s where d.activo = true and s.id = :sedeId order by d.nombre")
    List<Doctor> activosDeLaSede(@Param("sedeId") Long sedeId);
}
