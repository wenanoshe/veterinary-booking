package com.deltavet.controller;

import com.deltavet.model.Cliente;
import com.deltavet.model.Notificacion;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.NotificacionRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.RegistrationService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MisCitasController {
    private final CitaRepository citaRepository;
    private final UserAccountRepository userAccountRepository;
    private final NotificacionRepository notificacionRepository;

    public MisCitasController(
            CitaRepository citaRepository,
            UserAccountRepository userAccountRepository,
            NotificacionRepository notificacionRepository) {
        this.notificacionRepository = notificacionRepository;
        this.citaRepository = citaRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping("/citas/mis-citas")
    @Transactional
    public String listar(@AuthenticationPrincipal UserDetails user, Model model) {
        Cliente client = userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(user.getUsername()))
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta autenticada."))
                .getClient();
        if (client == null) {
            throw new IllegalStateException("La cuenta de cliente no está asociada a un cliente.");
        }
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
}
