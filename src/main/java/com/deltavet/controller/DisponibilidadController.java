package com.deltavet.controller;

import com.deltavet.form.DisponibilidadForm;
import com.deltavet.model.Sede;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.DisponibilidadService;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Reception screen to publish, review and remove the times customers can book. */
@Controller
@RequestMapping("/disponibilidad")
public class DisponibilidadController {
    private static final int DIAS_VISTA = 7;

    private final DisponibilidadService disponibilidadService;
    private final SedeRepository sedeRepository;

    public DisponibilidadController(DisponibilidadService disponibilidadService, SedeRepository sedeRepository) {
        this.disponibilidadService = disponibilidadService;
        this.sedeRepository = sedeRepository;
    }

    @GetMapping
    public String ver(
            @RequestParam(name = "sedeId", required = false) Long sedeId,
            @RequestParam(name = "fecha", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate fecha,
            Model model) {
        DisponibilidadForm form = new DisponibilidadForm();
        form.setDesde(LocalDate.now());
        Sede vista = sedeId == null ? null : sedeRepository.findById(sedeId).orElse(null);
        if (vista != null) {
            form.setSede(vista);
        }
        prepararVista(form, vista, fecha, model);
        model.addAttribute("disponibilidad", form);
        return "disponibilidad/index";
    }

    @PostMapping
    public String generar(
            @Valid @ModelAttribute("disponibilidad") DisponibilidadForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        validar(form, result);
        if (result.hasErrors()) {
            model.addAttribute("validacionRealizada", true);
            model.addAttribute("mensajeError", "No se pudieron publicar los horarios. Revisa los campos marcados.");
            prepararVista(form, form.getSede(), form.getDesde(), model);
            return "disponibilidad/index";
        }

        boolean unDia = DisponibilidadForm.DIA.equals(form.getModo());
        LocalDate hasta = unDia ? form.getDesde() : form.getHasta();
        Set<DayOfWeek> dias = unDia ? EnumSet.allOf(DayOfWeek.class) : form.getDias();
        if (DisponibilidadService.estimar(
                        form.getDesde(), hasta, dias, form.getHoraInicio(), form.getHoraFin(), form.getDuracion())
                > DisponibilidadService.MAX_HORARIOS) {
            result.reject(
                    "demasiados",
                    "Son demasiados horarios de una sola vez (máximo " + DisponibilidadService.MAX_HORARIOS
                            + "). Reduce el rango o aumenta la duración.");
            model.addAttribute("validacionRealizada", true);
            model.addAttribute("mensajeError", "No se pudieron publicar los horarios. Revisa los campos marcados.");
            prepararVista(form, form.getSede(), form.getDesde(), model);
            return "disponibilidad/index";
        }

        DisponibilidadService.Resultado resultado = disponibilidadService.generar(
                form.getSede(),
                form.getDesde(),
                hasta,
                dias,
                form.getHoraInicio(),
                form.getHoraFin(),
                form.getDuracion());
        redirectAttributes.addFlashAttribute(
                "mensajeExito",
                resultado.creados() + " horarios publicados"
                        + (resultado.omitidos() > 0
                                ? " (" + resultado.omitidos() + " omitidos por ser pasados o ya existir)."
                                : "."));
        return redirigir(form.getSede().getId(), form.getDesde());
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(
            @PathVariable("id") Long id,
            @RequestParam("sedeId") Long sedeId,
            @RequestParam("fecha") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            RedirectAttributes redirectAttributes) {
        if (disponibilidadService.eliminar(id)) {
            redirectAttributes.addFlashAttribute("mensajeExito", "Horario eliminado.");
        } else {
            redirectAttributes.addFlashAttribute(
                    "mensajeError", "No se pudo eliminar: el horario tiene una cita activa o ya no existe.");
        }
        return redirigir(sedeId, fecha);
    }

    @PostMapping("/eliminar-dia")
    public String eliminarDia(
            @RequestParam("sedeId") Long sedeId,
            @RequestParam("dia") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
            @RequestParam("fecha") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            RedirectAttributes redirectAttributes) {
        int eliminados = disponibilidadService.eliminarLibresDelDia(sedeId, dia);
        redirectAttributes.addFlashAttribute(
                "mensajeExito", eliminados + " horarios sin cita eliminados. Los que tienen cita se conservan.");
        return redirigir(sedeId, fecha);
    }

    private void validar(DisponibilidadForm form, BindingResult result) {
        if (result.hasFieldErrors("desde") || result.hasFieldErrors("horaInicio") || result.hasFieldErrors("horaFin")) {
            return;
        }
        if (form.getDesde().isBefore(LocalDate.now())) {
            result.rejectValue("desde", "pasado", "La fecha no puede ser anterior a hoy.");
        }
        if (!DisponibilidadService.DURACIONES.contains(form.getDuracion())) {
            result.rejectValue("duracion", "invalida", "Elige una duración de la lista.");
        } else if (!form.getHoraFin().isAfter(form.getHoraInicio())
                || form.getHoraInicio().plusMinutes(form.getDuracion()).isAfter(form.getHoraFin())) {
            result.rejectValue("horaFin", "rango", "La hora final debe permitir al menos un turno completo.");
        }
        if (DisponibilidadForm.SEMANA.equals(form.getModo())) {
            if (form.getHasta() == null) {
                result.rejectValue("hasta", "obligatorio", "Indica la fecha final del rango.");
            } else if (form.getHasta().isBefore(form.getDesde())) {
                result.rejectValue("hasta", "rango", "La fecha final no puede ser anterior a la inicial.");
            } else if (form.getHasta().isAfter(form.getDesde().plusDays(DisponibilidadService.MAX_DIAS - 1))) {
                result.rejectValue(
                        "hasta", "largo", "El rango no puede superar " + DisponibilidadService.MAX_DIAS + " días.");
            }
            if (form.getDias().isEmpty()) {
                result.rejectValue("dias", "obligatorio", "Elige al menos un día de la semana.");
            }
        } else if (!DisponibilidadForm.DIA.equals(form.getModo())) {
            result.rejectValue("modo", "invalido", "Elige un día o una semana.");
        }
    }

    private void prepararVista(DisponibilidadForm form, Sede sedeVista, LocalDate fecha, Model model) {
        List<Sede> sedes = sedeRepository.findAll();
        LocalDate desde = fecha == null ? LocalDate.now() : fecha;
        Sede sede = sedeVista != null ? sedeVista : (sedes.isEmpty() ? null : sedes.get(0));
        Map<DayOfWeek, String> diasSemana = new LinkedHashMap<>();
        for (DayOfWeek dia : DayOfWeek.values()) {
            String nombre = dia.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es"));
            diasSemana.put(dia, Character.toUpperCase(nombre.charAt(0)) + nombre.substring(1));
        }
        model.addAttribute("sedes", sedes);
        model.addAttribute("diasSemana", diasSemana);
        model.addAttribute("duraciones", DisponibilidadService.DURACIONES);
        model.addAttribute("sedeVista", sede);
        model.addAttribute("fechaVista", desde);
        model.addAttribute(
                "agenda", sede == null ? List.of() : disponibilidadService.agenda(sede.getId(), desde, DIAS_VISTA));
    }

    private String redirigir(Long sedeId, LocalDate fecha) {
        return "redirect:/disponibilidad?sedeId=" + sedeId + "&fecha=" + fecha;
    }
}
