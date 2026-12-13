package com.deltavet.controller;

import com.deltavet.model.Cliente;
import com.deltavet.model.Notificacion;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.NotificacionRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.CitaService;
import com.deltavet.service.RegistrationService;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class MisCitasController {
    private final CitaRepository citaRepository;
    private final UserAccountRepository userAccountRepository;
    private final NotificacionRepository notificacionRepository;
    private final CitaService citaService;

    public MisCitasController(
            CitaRepository citaRepository,
            UserAccountRepository userAccountRepository,
            NotificacionRepository notificacionRepository,
            CitaService citaService) {
        this.citaService = citaService;
        this.notificacionRepository = notificacionRepository;
        this.citaRepository = citaRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping("/citas/mis-citas")
    @Transactional
    public String listar(@AuthenticationPrincipal UserDetails user, Model model) {
        Cliente client = clienteDe(user);
        model.addAttribute("citas", citaRepository.findAllByClienteIdOrderByFechaHoraDesc(client.getId()));

        // Opening this page is how the client reviews the notices: show them now and mark them as read.
        List<Notificacion> pendientes =
                notificacionRepository.findAllByClienteIdAndLeidaFalseOrderByCreadaEnDesc(client.getId());
        model.addAttribute("notificaciones", List.copyOf(pendientes));
        pendientes.forEach(Notificacion::marcarLeida);
        notificacionRepository.saveAll(pendientes);
        model.addAttribute("notificacionesPendientes", 0L);
        return "citas/mis-citas";
    }

    @PostMapping("/citas/mis-citas/{id}/reprogramar")
    public String reprogramar(
            @PathVariable("id") Long id,
            @RequestParam("nuevaFechaHora") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    LocalDateTime nuevaFechaHora,
            @RequestParam(name = "motivo", required = false) String motivo,
            @AuthenticationPrincipal UserDetails user,
            RedirectAttributes redirectAttributes) {
        return responder(
                citaService.reprogramar(id, clienteDe(user).getId(), nuevaFechaHora, motivo), redirectAttributes);
    }

    @PostMapping("/citas/mis-citas/{id}/cancelar")
    public String cancelar(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal UserDetails user,
            RedirectAttributes redirectAttributes) {
        return responder(citaService.cancelar(id, clienteDe(user).getId()), redirectAttributes);
    }

    private String responder(CitaService.Resultado resultado, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(resultado.exito() ? "mensajeExito" : "mensajeError", resultado.mensaje());
        return "redirect:/citas/mis-citas";
    }

    private Cliente clienteDe(UserDetails user) {
        Cliente client = userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(user.getUsername()))
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta autenticada."))
                .getClient();
        if (client == null) {
            throw new IllegalStateException("La cuenta de cliente no está asociada a un cliente.");
        }
        return client;
    }
}
