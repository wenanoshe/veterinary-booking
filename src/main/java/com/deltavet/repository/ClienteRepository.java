package com.deltavet.repository;

import com.deltavet.model.Cliente;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {
    Optional<Cliente> findByDniIgnoreCase(String dni);

    List<Cliente> findAllByOrderByNombreAsc();
}
