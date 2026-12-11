package com.deltavet.repository;

import com.deltavet.model.Mascota;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MascotaRepository extends JpaRepository<Mascota, Long> {
    List<Mascota> findAllByClienteIdOrderByNombreAsc(Long clienteId);
}
