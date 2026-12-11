package com.deltavet.controller;

import com.deltavet.form.RegistroForm;
import com.deltavet.service.RegistrationException;
import com.deltavet.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthenticationController {
    private final RegistrationService registrationService;

    public AuthenticationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/registro")
    public String registro(Model model) {
        model.addAttribute("registro", new RegistroForm());
        return "acceso/registro";
    }

    @PostMapping("/registro")
    public String registrar(
            @Valid @ModelAttribute("registro") RegistroForm registration,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!java.util.Objects.equals(registration.getPassword(), registration.getPasswordConfirmation())) {
            result.rejectValue("passwordConfirmation", "coincidencia", "Las contraseñas no coinciden.");
        }
        if (result.hasErrors()) {
            model.addAttribute("validacionRealizada", true);
            return "acceso/registro";
        }
        try {
            registrationService.register(
                    registration.getName(),
                    registration.getNationalId(),
                    registration.getPhoneNumber(),
                    registration.getPassword());
        } catch (RegistrationException exception) {
            result.rejectValue("nationalId", "registro", exception.getMessage());
            model.addAttribute("validacionRealizada", true);
            return "acceso/registro";
        }
        redirectAttributes.addFlashAttribute("registroExitoso", true);
        return "redirect:/acceso";
    }

    @GetMapping("/acceso")
    public String acceso() {
        return "acceso/login";
    }
}
