package com.deltavet.controller;

import com.deltavet.model.Cliente;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.RegistrationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MisCitasController {
    private final CitaRepository citaRepository;
    private final UserAccountRepository userAccountRepository;

    public MisCitasController(CitaRepository citaRepository, UserAccountRepository userAccountRepository) {
        this.citaRepository = citaRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping("/citas/mis-citas")
    public String listar(@AuthenticationPrincipal UserDetails user, Model model) {
        Cliente client = userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(user.getUsername()))
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta autenticada."))
                .getClient();
        if (client == null) {
            throw new IllegalStateException("La cuenta de cliente no está asociada a un cliente.");
        }
        model.addAttribute("citas", citaRepository.findAllByClienteIdOrderByFechaHoraDesc(client.getId()));
        return "citas/mis-citas";
    }
}
