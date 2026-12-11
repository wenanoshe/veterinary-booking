package com.deltavet.controller;

import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.RegistrationService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class NavigationAdvice {
    private final UserAccountRepository userAccountRepository;

    public NavigationAdvice(UserAccountRepository userAccountRepository) {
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
                .map(account -> account.getClient() == null
                        ? "Recepción"
                        : account.getClient().getNombre())
                .orElse(authentication.getName());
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
