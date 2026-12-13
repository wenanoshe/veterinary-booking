package com.deltavet.controller;

import com.deltavet.form.DoctorForm;
import com.deltavet.model.Sede;
import com.deltavet.repository.DoctorRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.CitaService;
import com.deltavet.service.DoctorService;
import com.deltavet.service.RegistrationException;
import jakarta.validation.Valid;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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

/** Reception screen to create doctors, choose their branches and activate or deactivate them. */
@Controller
@RequestMapping("/doctores")
public class DoctorController {
    private final DoctorService doctorService;
    private final DoctorRepository doctorRepository;
    private final SedeRepository sedeRepository;

    public DoctorController(
            DoctorService doctorService, DoctorRepository doctorRepository, SedeRepository sedeRepository) {
        this.doctorService = doctorService;
        this.doctorRepository = doctorRepository;
        this.sedeRepository = sedeRepository;
    }

    @GetMapping
    public String ver(Model model) {
        prepararVista(model);
        model.addAttribute("doctor", new DoctorForm());
        return "doctores/index";
    }

    @PostMapping
    public String crear(
            @Valid @ModelAttribute("doctor") DoctorForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!result.hasErrors()) {
            try {
                doctorService.crear(form.getNombre(), form.getUsuario(), form.getPassword(), form.getSedes());
                redirectAttributes.addFlashAttribute("mensajeExito", "Doctor creado. Ya puede iniciar sesión.");
                return "redirect:/doctores";
            } catch (RegistrationException e) {
                result.rejectValue("usuario", "duplicado", e.getMessage());
            }
        }
        model.addAttribute("validacionRealizada", true);
        model.addAttribute("mensajeError", "No se pudo crear al doctor. Revisa los campos marcados.");
        prepararVista(model);
        return "doctores/index";
    }

    @PostMapping("/{id}/sedes")
    public String actualizarSedes(
            @PathVariable("id") Long id,
            @RequestParam(name = "sedes", required = false) List<Long> sedeIds,
            RedirectAttributes redirectAttributes) {
        Set<Sede> sedes = sedeIds == null ? Set.of() : new LinkedHashSet<>(sedeRepository.findAllById(sedeIds));
        return responder(doctorService.actualizarSedes(id, sedes), redirectAttributes);
    }

    @PostMapping("/{id}/activo")
    public String cambiarActivo(
            @PathVariable("id") Long id,
            @RequestParam("activo") boolean activo,
            RedirectAttributes redirectAttributes) {
        return responder(doctorService.cambiarActivo(id, activo), redirectAttributes);
    }

    private String responder(CitaService.Resultado resultado, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(resultado.exito() ? "mensajeExito" : "mensajeError", resultado.mensaje());
        return "redirect:/doctores";
    }

    private void prepararVista(Model model) {
        model.addAttribute("doctores", doctorRepository.findAllByOrderByNombreAsc());
        model.addAttribute("sedes", sedeRepository.findAll());
    }
}
