package com.deltavet.config;

import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.RegistrationService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Creates a client account with no pets and no appointments so testers can sign in right away. The password is
 * public, so it only runs when explicitly enabled and must never be turned on outside local testing.
 */
@Component
@ConditionalOnProperty(name = "deltavet.usuario-prueba.habilitado", havingValue = "true")
public class UsuarioPruebaDataLoader implements ApplicationRunner {
    public static final String DNI = "123456789";
    public static final String PASSWORD = "prueba123";

    private final RegistrationService registrationService;
    private final UserAccountRepository userAccountRepository;

    public UsuarioPruebaDataLoader(
            RegistrationService registrationService, UserAccountRepository userAccountRepository) {
        this.registrationService = registrationService;
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!userAccountRepository.existsByUsername(RegistrationService.normalizeUsername(DNI))) {
            registrationService.register("Cliente de Prueba", DNI, "3000000000", PASSWORD);
        }
    }
}
