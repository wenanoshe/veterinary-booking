package com.deltavet.service;

import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import com.deltavet.repository.CitaRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What a doctor sees and does with the appointments assigned to them. */
@Service
public class AtencionService {
    public static final int OBSERVACION_MAXIMA = 1000;

    /** FINALIZAR attends the appointment, NO_ASISTIO records a no-show, OBSERVACION only edits the note. */
    public enum Accion {
        FINALIZAR,
        NO_ASISTIO,
        OBSERVACION
    }

    private final CitaRepository citaRepository;

    public AtencionService(CitaRepository citaRepository) {
        this.citaRepository = citaRepository;
    }

    /** The doctor's own appointments in the range, oldest first; any filter may be null. */
    @Transactional(readOnly = true)
    public List<Cita> agenda(Long doctorId, LocalDate desde, LocalDate hasta, EstadoCita estado) {
        Specification<Cita> criterios = (cita, query, builder) -> {
            List<Predicate> predicados = new ArrayList<>();
            predicados.add(builder.equal(cita.get("doctor").get("id"), doctorId));
            if (desde != null) {
                predicados.add(builder.greaterThanOrEqualTo(cita.get("fechaHora"), desde.atStartOfDay()));
            }
            if (hasta != null) {
                predicados.add(builder.lessThan(
                        cita.get("fechaHora"), hasta.plusDays(1).atStartOfDay()));
            }
            if (estado != null) {
                predicados.add(builder.equal(cita.get("estado"), estado));
            }
            return builder.and(predicados.toArray(Predicate[]::new));
        };
        return citaRepository.findAll(criterios, Sort.by("fechaHora", "id"));
    }

    @Transactional
    public CitaService.Resultado atender(Long doctorId, Long citaId, Accion accion, String observacion) {
        Cita cita = citaRepository.findById(citaId).orElse(null);
        // Someone else's appointment gets the same answer as a missing one.
        if (cita == null
                || cita.getDoctor() == null
                || !doctorId.equals(cita.getDoctor().getId())) {
            return CitaService.Resultado.error("No se encontró la cita.");
        }
        if (cita.getEstado() == EstadoCita.CANCELADA) {
            return CitaService.Resultado.error("La cita está cancelada.");
        }
        String nota = observacion == null ? "" : observacion.trim();
        if (nota.length() > OBSERVACION_MAXIMA) {
            return CitaService.Resultado.error(
                    "La observación no puede superar " + OBSERVACION_MAXIMA + " caracteres.");
        }

        switch (accion) {
            case OBSERVACION -> {
                if (cita.isActiva()) {
                    return CitaService.Resultado.error("Primero marca la cita como atendida o como inasistencia.");
                }
                if (cita.getEstado() == EstadoCita.FINALIZADA && nota.isEmpty()) {
                    return CitaService.Resultado.error("Escribe la observación de la atención.");
                }
                cita.setObservacion(nota.isEmpty() ? null : nota);
                return CitaService.Resultado.ok("Observación guardada.");
            }
            case FINALIZAR, NO_ASISTIO -> {
                if (!cita.isActiva()) {
                    return CitaService.Resultado.error("Esta cita ya no está pendiente.");
                }
                if (cita.getFechaHora().isAfter(LocalDateTime.now())) {
                    return CitaService.Resultado.error("Aún no es la hora de la cita.");
                }
                if (accion == Accion.FINALIZAR) {
                    if (nota.isEmpty()) {
                        return CitaService.Resultado.error("Escribe la observación de la atención.");
                    }
                    cita.setEstado(EstadoCita.FINALIZADA);
                    cita.setObservacion(nota);
                    return CitaService.Resultado.ok("Atención registrada.");
                }
                cita.setEstado(EstadoCita.SIN_ASISTENCIA);
                cita.setObservacion(nota.isEmpty() ? null : nota);
                return CitaService.Resultado.ok("Inasistencia registrada.");
            }
            default -> throw new IllegalArgumentException("Acción desconocida");
        }
    }
}
