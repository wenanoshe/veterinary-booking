package com.deltavet.service;

import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Notificacion;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.NotificacionRepository;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reschedules and cancels appointments for reception and for clients. When {@code clienteId} is null the caller is
 * reception, which may touch any appointment but must give a reason and notifies the client. A client can only touch
 * their own upcoming appointments that are still pending or rescheduled, and needs no reason.
 */
@Service
public class CitaService {
    public static final int MOTIVO_MAXIMO = 500;
    private static final String MOTIVO_CLIENTE = "Reprogramada por el cliente";
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final CitaRepository citaRepository;
    private final HorarioDisponibleRepository horarioRepository;
    private final NotificacionRepository notificacionRepository;

    public CitaService(
            CitaRepository citaRepository,
            HorarioDisponibleRepository horarioRepository,
            NotificacionRepository notificacionRepository) {
        this.citaRepository = citaRepository;
        this.horarioRepository = horarioRepository;
        this.notificacionRepository = notificacionRepository;
    }

    /** Outcome shown to the user: a success or an error message, both in Spanish. */
    public record Resultado(boolean exito, String mensaje) {
        static Resultado ok(String mensaje) {
            return new Resultado(true, mensaje);
        }

        static Resultado error(String mensaje) {
            return new Resultado(false, mensaje);
        }
    }

    @Transactional
    public Resultado reprogramar(Long citaId, Long clienteId, LocalDateTime nuevaFechaHora, String motivo) {
        Cita cita = buscar(citaId, clienteId);
        if (cita == null) {
            return Resultado.error("No se encontró la cita.");
        }
        Resultado noModificable = clienteId == null ? null : validarModificable(cita);
        if (noModificable != null) {
            return noModificable;
        }
        if (nuevaFechaHora == null || !nuevaFechaHora.isAfter(LocalDateTime.now())) {
            return Resultado.error("Debes indicar una fecha y hora futura.");
        }

        String motivoLimpio = motivo == null ? "" : motivo.trim();
        if (motivoLimpio.isEmpty()) {
            if (clienteId == null) {
                return Resultado.error("Indica el motivo de la reprogramación.");
            }
            motivoLimpio = MOTIVO_CLIENTE;
        }
        if (motivoLimpio.length() > MOTIVO_MAXIMO) {
            return Resultado.error("El motivo no puede superar " + MOTIVO_MAXIMO + " caracteres.");
        }

        // The new time must be a published, free time of the same branch; the row lock serialises bookings.
        if (horarioRepository.bloquear(cita.getSede().getId(), nuevaFechaHora).isEmpty()) {
            return Resultado.error("La nueva fecha no es un horario disponible en "
                    + cita.getSede().getNombre() + ".");
        }
        if (nuevaFechaHora.equals(cita.getFechaHora())) {
            return Resultado.error("Elige un horario distinto al actual.");
        }
        if (citaRepository.existsByFechaHoraAndSedeAndEstadoNot(nuevaFechaHora, cita.getSede(), EstadoCita.CANCELADA)) {
            return Resultado.error("Ese horario ya está ocupado en la sede.");
        }

        LocalDateTime anterior = cita.getFechaHora();
        cita.reprogramar(nuevaFechaHora, motivoLimpio);
        citaRepository.save(cita);
        if (clienteId == null) {
            notificacionRepository.save(new Notificacion(
                    cita.getCliente(),
                    "Tu cita de %s para %s en %s se reprogramó del %s al %s. Motivo: %s"
                            .formatted(
                                    cita.getServicio().getEtiqueta(),
                                    cita.getMascota().getNombre(),
                                    cita.getSede().getNombre(),
                                    FECHA_HORA.format(anterior),
                                    FECHA_HORA.format(nuevaFechaHora),
                                    motivoLimpio)));
        }
        return Resultado.ok("Cita reprogramada correctamente.");
    }

    @Transactional
    public Resultado cancelar(Long citaId, Long clienteId) {
        Cita cita = buscar(citaId, clienteId);
        if (cita == null) {
            return Resultado.error("No se encontró la cita.");
        }
        Resultado noModificable = clienteId == null ? null : validarModificable(cita);
        if (noModificable != null) {
            return noModificable;
        }
        cita.setEstado(EstadoCita.CANCELADA);
        citaRepository.save(cita);
        return Resultado.ok("Cita cancelada correctamente.");
    }

    /** A client asking for someone else's appointment gets the same answer as for a missing one. */
    private Cita buscar(Long citaId, Long clienteId) {
        Cita cita = citaRepository.findById(citaId).orElse(null);
        if (cita != null
                && clienteId != null
                && !clienteId.equals(cita.getCliente().getId())) {
            return null;
        }
        return cita;
    }

    private Resultado validarModificable(Cita cita) {
        if (cita.getEstado() != EstadoCita.PENDIENTE && cita.getEstado() != EstadoCita.REPROGRAMADA) {
            return Resultado.error("Solo se pueden modificar citas pendientes o reprogramadas.");
        }
        if (!cita.getFechaHora().isAfter(LocalDateTime.now())) {
            return Resultado.error("No se puede modificar una cita que ya pasó.");
        }
        return null;
    }
}
