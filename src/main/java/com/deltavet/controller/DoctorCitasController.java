package com.deltavet.controller;

import com.deltavet.model.Doctor;
import com.deltavet.model.EstadoCita;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.AtencionService;
import com.deltavet.service.CitaService;
import com.deltavet.service.RegistrationService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The doctor's own agenda: their assigned appointments, their status and the note of the attention. */
@Controller
@RequestMapping("/doctor/citas")
public class DoctorCitasController {
    private final AtencionService atencionService;
    private final UserAccountRepository userAccountRepository;

    public DoctorCitasController(AtencionService atencionService, UserAccountRepository userAccountRepository) {
        this.atencionService = atencionService;
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping
    public String agenda(
            @RequestParam(name = "desde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate desde,
            @RequestParam(name = "hasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate hasta,
            @RequestParam(name = "estado", required = false) EstadoCita estado,
            @AuthenticationPrincipal UserDetails user,
            HttpServletRequest request,
            Model model) {
        // On the first visit the agenda starts today; an empty "desde" the doctor sent means "from the beginning".
        LocalDate inicio = desde == null && !request.getParameterMap().containsKey("desde") ? LocalDate.now() : desde;
        model.addAttribute("citas", atencionService.agenda(doctorDe(user).getId(), inicio, hasta, estado));
        model.addAttribute("desde", inicio);
        model.addAttribute("hasta", hasta);
        model.addAttribute("estadoFiltro", estado);
        model.addAttribute("estados", EstadoCita.values());
        return "doctor/citas";
    }

    @PostMapping("/{id}/atencion")
    public String atender(
            @PathVariable("id") Long id,
            @RequestParam("accion") AtencionService.Accion accion,
            @RequestParam(name = "observacion", required = false) String observacion,
            @RequestParam(name = "desde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate desde,
            @RequestParam(name = "hasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate hasta,
            @RequestParam(name = "estado", required = false) EstadoCita estado,
            @AuthenticationPrincipal UserDetails user,
            RedirectAttributes redirectAttributes) {
        CitaService.Resultado resultado = atencionService.atender(doctorDe(user).getId(), id, accion, observacion);
        redirectAttributes.addFlashAttribute(resultado.exito() ? "mensajeExito" : "mensajeError", resultado.mensaje());
        // The filters travel with the form so the doctor stays on the same list.
        return "redirect:/doctor/citas?desde=" + (desde == null ? "" : desde) + "&hasta=" + (hasta == null ? "" : hasta)
                + "&estado=" + (estado == null ? "" : estado.name());
    }

    private Doctor doctorDe(UserDetails user) {
        Doctor doctor = userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(user.getUsername()))
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta autenticada."))
                .getDoctor();
        if (doctor == null) {
            throw new IllegalStateException("La cuenta de doctor no está asociada a un doctor.");
        }
        return doctor;
    }
}
