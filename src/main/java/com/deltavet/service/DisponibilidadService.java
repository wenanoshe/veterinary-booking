package com.deltavet.service;

import com.deltavet.model.EstadoCita;
import com.deltavet.model.HorarioDisponible;
import com.deltavet.model.Sede;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Publishes, lists and removes the times reception offers for booking. */
@Service
public class DisponibilidadService {
    public static final int MAX_DIAS = 31;
    public static final int MAX_HORARIOS = 1000;
    public static final List<Integer> DURACIONES = List.of(15, 20, 30, 45, 60);

    private static final DateTimeFormatter ETIQUETA_DIA =
            DateTimeFormatter.ofPattern("EEEE dd/MM/yyyy", Locale.forLanguageTag("es"));

    private final HorarioDisponibleRepository horarioRepository;
    private final CitaRepository citaRepository;

    public DisponibilidadService(HorarioDisponibleRepository horarioRepository, CitaRepository citaRepository) {
        this.horarioRepository = horarioRepository;
        this.citaRepository = citaRepository;
    }

    /** Outcome of a load: new times created and times skipped because they already existed. */
    public record Resultado(int creados, int omitidos) {}

    /** What a published time holds right now, as shown on the availability screen. */
    public enum Situacion {
        LIBRE("Libre", "libre"),
        PASADO("Pasado", "pasado"),
        RESERVADO("Reservado", "reservado"),
        ATENDIDA("Atendida", "atendida"),
        NO_ASISTIO("No asistió", "no-asistio");

        private final String etiqueta;
        private final String clase;

        Situacion(String etiqueta, String clase) {
            this.etiqueta = etiqueta;
            this.clase = clase;
        }

        public String getEtiqueta() {
            return etiqueta;
        }

        public String getClase() {
            return clase;
        }

        /** Times with an appointment, attended or not, cannot be removed. */
        public boolean tieneCita() {
            return this == RESERVADO || this == ATENDIDA || this == NO_ASISTIO;
        }
    }

    /** One published time of a day and what it holds. */
    public record Item(Long id, LocalTime hora, Situacion situacion) {}

    public record Dia(LocalDate fecha, String etiqueta, List<Item> horarios) {}

    /**
     * Creates a time every {@code duracion} minutes between {@code inicio} and {@code fin} on each date of the
     * range whose weekday is in {@code dias}. Past times and times that already exist are skipped.
     */
    @Transactional
    public Resultado generar(
            Sede sede,
            LocalDate desde,
            LocalDate hasta,
            Set<DayOfWeek> dias,
            LocalTime inicio,
            LocalTime fin,
            int duracion) {
        LocalDateTime ahora = LocalDateTime.now();
        List<HorarioDisponible> nuevos = new ArrayList<>();
        int omitidos = 0;
        for (LocalDate fecha = desde; !fecha.isAfter(hasta); fecha = fecha.plusDays(1)) {
            if (!dias.contains(fecha.getDayOfWeek())) {
                continue;
            }
            int ultimoInicio = fin.toSecondOfDay() / 60 - duracion;
            for (int minuto = inicio.toSecondOfDay() / 60; minuto <= ultimoInicio; minuto += duracion) {
                LocalDateTime momento = fecha.atTime(LocalTime.of(minuto / 60, minuto % 60));
                if (!momento.isAfter(ahora) || horarioRepository.existsBySedeIdAndInicio(sede.getId(), momento)) {
                    omitidos++;
                } else {
                    nuevos.add(new HorarioDisponible(sede, momento));
                }
            }
        }
        horarioRepository.saveAll(nuevos);
        return new Resultado(nuevos.size(), omitidos);
    }

    /** How many times a load would try to create, used to refuse runaway ranges before touching the database. */
    public static long estimar(
            LocalDate desde, LocalDate hasta, Set<DayOfWeek> dias, LocalTime inicio, LocalTime fin, int duracion) {
        long diasActivos = desde.datesUntil(hasta.plusDays(1))
                .filter(fecha -> dias.contains(fecha.getDayOfWeek()))
                .count();
        long porDia = Duration.between(inicio, fin).toMinutes() / duracion;
        return diasActivos * porDia;
    }

    /** Published times of a branch from {@code desde} for {@code cantidadDias} days, grouped by day. */
    @Transactional(readOnly = true)
    public List<Dia> agenda(Long sedeId, LocalDate desde, int cantidadDias) {
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime fin = desde.plusDays(cantidadDias).atStartOfDay();
        LocalDateTime ahora = LocalDateTime.now();
        Map<LocalDateTime, EstadoCita> citas = new HashMap<>();
        citaRepository
                .findAllBySedeIdAndFechaHoraGreaterThanEqualAndFechaHoraLessThanAndEstadoNot(
                        sedeId, inicio, fin, EstadoCita.CANCELADA)
                .forEach(cita -> citas.putIfAbsent(cita.getFechaHora(), cita.getEstado()));
        Map<LocalDate, List<Item>> porDia = new LinkedHashMap<>();
        for (HorarioDisponible horario :
                horarioRepository.findAllBySedeIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(
                        sedeId, inicio, fin)) {
            porDia.computeIfAbsent(horario.getInicio().toLocalDate(), fecha -> new ArrayList<>())
                    .add(new Item(
                            horario.getId(),
                            horario.getInicio().toLocalTime(),
                            situacion(horario.getInicio(), citas.get(horario.getInicio()), ahora)));
        }
        List<Dia> dias = new ArrayList<>();
        porDia.forEach((fecha, items) -> dias.add(new Dia(fecha, etiqueta(fecha), items)));
        return dias;
    }

    private static Situacion situacion(LocalDateTime inicio, EstadoCita estado, LocalDateTime ahora) {
        if (estado == null) {
            return inicio.isAfter(ahora) ? Situacion.LIBRE : Situacion.PASADO;
        }
        return switch (estado) {
            case FINALIZADA -> Situacion.ATENDIDA;
            case SIN_ASISTENCIA -> Situacion.NO_ASISTIO;
            default -> Situacion.RESERVADO;
        };
    }

    /** Removes a time only if no active appointment takes it. Returns false when it is occupied or missing. */
    @Transactional
    public boolean eliminar(Long id) {
        HorarioDisponible horario = horarioRepository.findById(id).orElse(null);
        if (horario == null || estaOcupado(horario)) {
            return false;
        }
        horarioRepository.delete(horario);
        return true;
    }

    /** Removes the free times of one day and returns how many were removed; occupied ones stay. */
    @Transactional
    public int eliminarLibresDelDia(Long sedeId, LocalDate fecha) {
        int eliminados = 0;
        for (HorarioDisponible horario :
                horarioRepository.findAllBySedeIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(
                        sedeId, fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay())) {
            if (!estaOcupado(horario)) {
                horarioRepository.delete(horario);
                eliminados++;
            }
        }
        return eliminados;
    }

    private boolean estaOcupado(HorarioDisponible horario) {
        return citaRepository.existsByFechaHoraAndSedeAndEstadoNot(
                horario.getInicio(), horario.getSede(), EstadoCita.CANCELADA);
    }

    private static String etiqueta(LocalDate fecha) {
        String texto = ETIQUETA_DIA.format(fecha);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
