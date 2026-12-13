package com.deltavet.controller;

import com.deltavet.form.ReporteFiltro;
import com.deltavet.model.Doctor;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Sede;
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.DoctorRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.ReporteService;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/reportes")
public class ReporteController {
    private final ReporteService reporteService;
    private final SedeRepository sedeRepository;
    private final DoctorRepository doctorRepository;

    public ReporteController(
            ReporteService reporteService, SedeRepository sedeRepository, DoctorRepository doctorRepository) {
        this.doctorRepository = doctorRepository;
        this.reporteService = reporteService;
        this.sedeRepository = sedeRepository;
    }

    @GetMapping
    public String consultar(@ModelAttribute("filtro") ReporteFiltro filtro, BindingResult result, Model model) {
        List<Sede> sedes = sedeRepository.findAll();
        model.addAttribute("sedes", sedes);
        model.addAttribute("doctores", doctorRepository.findAllByOrderByNombreAsc());
        // Doctors that can be assigned, by branch: a doctor only appears for the branches they cover.
        Map<Long, List<Doctor>> doctoresPorSede = new HashMap<>();
        sedes.forEach(sede -> doctoresPorSede.put(sede.getId(), doctorRepository.activosDeLaSede(sede.getId())));
        model.addAttribute("doctoresPorSede", doctoresPorSede);
        model.addAttribute("estados", EstadoCita.values());
        model.addAttribute("servicios", TipoServicio.values());
        validarPeriodo(filtro, result);
        if (result.hasErrors()) {
            model.addAttribute(
                    "mensajeError",
                    result.hasFieldErrors("hasta")
                            ? "Revisa el periodo: la fecha final no puede ser anterior a la inicial."
                            : "Revisa los filtros: hay valores no válidos.");
        } else {
            model.addAttribute("reporte", reporteService.consultar(filtro));
        }
        return "reportes/index";
    }

    @GetMapping("/descargar")
    public ResponseEntity<byte[]> descargar(@ModelAttribute("filtro") ReporteFiltro filtro, BindingResult result) {
        validarPeriodo(filtro, result);
        if (result.hasErrors()) {
            return ResponseEntity.badRequest().build();
        }
        var citas = reporteService.consultar(filtro).citas();
        if (citas.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("reporte-citas.csv")
                                .build()
                                .toString())
                .body(reporteService.csv(citas).getBytes(StandardCharsets.UTF_8));
    }

    private void validarPeriodo(ReporteFiltro filtro, BindingResult result) {
        if (filtro.getDesde() != null
                && filtro.getHasta() != null
                && filtro.getHasta().isBefore(filtro.getDesde())) {
            result.rejectValue("hasta", "periodo");
        }
    }
}
