package com.deltavet.controller;

import com.deltavet.repository.NotificacionRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.RegistrationService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class NavigationAdvice {
    private final UserAccountRepository userAccountRepository;
    private final NotificacionRepository notificacionRepository;

    public NavigationAdvice(
            UserAccountRepository userAccountRepository, NotificacionRepository notificacionRepository) {
        this.notificacionRepository = notificacionRepository;
        this.userAccountRepository = userAccountRepository;
    }

    /** Name shown in the navigation menu; the reception account has no client behind it. */
    @ModelAttribute("userName")
    public String userName() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return "";
        }
        return userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(authentication.getName()))
                .map(account -> account.getDoctor() != null
                        ? account.getDoctor().getNombre()
                        : account.getClient() == null
                                ? "Recepción"
                                : account.getClient().getNombre())
                .orElse(authentication.getName());
    }

    /** Unread notices of the signed-in client, shown as a badge in the menu. */
    @ModelAttribute("notificacionesPendientes")
    public long notificacionesPendientes() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return 0;
        }
        return userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(authentication.getName()))
                .map(account -> account.getClient())
                .map(client -> notificacionRepository.countByClienteIdAndLeidaFalse(client.getId()))
                .orElse(0L);
    }

    @ModelAttribute("userRole")
    public String userRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return "";
        }
        return userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(authentication.getName()))
                .map(account -> account.getRole().name())
                .orElse("");
    }
}
