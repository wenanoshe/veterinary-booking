package com.deltavet.repository;

import com.deltavet.model.Notificacion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    List<Notificacion> findAllByClienteIdAndLeidaFalseOrderByCreadaEnDesc(Long clienteId);

    long countByClienteIdAndLeidaFalse(Long clienteId);
}
