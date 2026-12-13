package com.deltavet.service;

import com.deltavet.form.ReporteFiltro;
import com.deltavet.model.Cita;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Sede;
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.SedeRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Queries appointments for the report and exports them as CSV. */
@Service
@Transactional(readOnly = true)
public class ReporteService {
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String FORMULA_PREFIXES = "=+-@\t\r";

    private final CitaRepository citaRepository;
    private final SedeRepository sedeRepository;

    public ReporteService(CitaRepository citaRepository, SedeRepository sedeRepository) {
        this.citaRepository = citaRepository;
        this.sedeRepository = sedeRepository;
    }

    /** Matching appointments, oldest first, with their totals. */
    public record Reporte(
            List<Cita> citas, Map<String, Long> porSede, Map<String, Long> porEstado, Map<String, Long> porServicio) {}

    public Reporte consultar(ReporteFiltro filtro) {
        List<Cita> citas = citaRepository.findAll(criterios(filtro), Sort.by("fechaHora", "id"));
        return new Reporte(
                citas,
                contar(
                        sedeRepository.findAll().stream().map(Sede::getNombre),
                        citas,
                        c -> c.getSede().getNombre()),
                contar(
                        Stream.of(EstadoCita.values()).map(EstadoCita::getEtiqueta),
                        citas,
                        c -> c.getEstado().getEtiqueta()),
                contar(
                        Stream.of(TipoServicio.values()).map(TipoServicio::getEtiqueta),
                        citas,
                        c -> c.getServicio().getEtiqueta()));
    }

    /** CSV for spreadsheet programs: semicolon separated, with a BOM so accents are read as UTF-8. */
    public String csv(List<Cita> citas) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        fila(csv, "Fecha y hora", "Sede", "Cliente", "DNI", "Teléfono", "Mascota", "Servicio", "Estado", "Doctor");
        for (Cita cita : citas) {
            fila(
                    csv,
                    FECHA_HORA.format(cita.getFechaHora()),
                    cita.getSede().getNombre(),
                    cita.getCliente().getNombre(),
                    cita.getCliente().getDni(),
                    cita.getCliente().getTelefono(),
                    cita.getMascota().getNombre(),
                    cita.getServicio().getEtiqueta(),
                    cita.getEstado().getEtiqueta(),
                    cita.getDoctor() == null ? "Sin asignar" : cita.getDoctor().getNombre());
        }
        return csv.toString();
    }

    private static Specification<Cita> criterios(ReporteFiltro filtro) {
        return (cita, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filtro.getSedeId() != null) {
                predicates.add(builder.equal(cita.get("sede").get("id"), filtro.getSedeId()));
            }
            if (filtro.getDoctorId() != null) {
                if (filtro.getDoctorId() == 0L) {
                    predicates.add(builder.isNull(cita.get("doctor")));
                } else {
                    predicates.add(builder.equal(cita.get("doctor").get("id"), filtro.getDoctorId()));
                }
            }
            if (filtro.getDesde() != null) {
                predicates.add(builder.greaterThanOrEqualTo(
                        cita.get("fechaHora"), filtro.getDesde().atStartOfDay()));
            }
            if (filtro.getHasta() != null) {
                // The whole last day is part of the period.
                predicates.add(builder.lessThan(
                        cita.get("fechaHora"), filtro.getHasta().plusDays(1).atStartOfDay()));
            }
            if (filtro.getEstado() != null) {
                predicates.add(builder.equal(cita.get("estado"), filtro.getEstado()));
            }
            if (filtro.getServicio() != null) {
                predicates.add(builder.equal(cita.get("servicio"), filtro.getServicio()));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Map<String, Long> contar(
            Stream<String> categorias, List<Cita> citas, Function<Cita, String> categoria) {
        Map<String, Long> conteo = citas.stream().collect(Collectors.groupingBy(categoria, Collectors.counting()));
        Map<String, Long> resultado = new LinkedHashMap<>();
        categorias.forEach(nombre -> resultado.put(nombre, conteo.getOrDefault(nombre, 0L)));
        return resultado;
    }

    private static void fila(StringBuilder csv, String... valores) {
        csv.append(Stream.of(valores).map(ReporteService::celda).collect(Collectors.joining(";")))
                .append("\r\n");
    }

    private static String celda(String valor) {
        // A leading apostrophe stops spreadsheets from running user text as a formula.
        String seguro = !valor.isEmpty() && FORMULA_PREFIXES.indexOf(valor.charAt(0)) >= 0 ? "'" + valor : valor;
        return "\"" + seguro.replace("\"", "\"\"") + "\"";
    }
}
