package com.deltavet.service;

import com.deltavet.model.UserAccount;
import com.deltavet.model.UserRole;
import com.deltavet.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class ReceptionistAccountInitializer implements ApplicationRunner {
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public ReceptionistAccountInitializer(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${deltavet.recepcionista.usuario}") String username,
            @Value("${deltavet.recepcionista.contrasena}") String password) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = RegistrationService.normalizeUsername(username);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank() || password.length() < 8) {
            throw new IllegalStateException("Configura usuario y contraseña de recepción (mínimo 8 caracteres).");
        }
        UserAccount account = userAccountRepository.findByUsername(username).orElse(null);
        if (account == null) {
            userAccountRepository.save(
                    new UserAccount(username, passwordEncoder.encode(password), UserRole.RECEPCIONISTA, null));
        } else if (account.getRole() != UserRole.RECEPCIONISTA) {
            throw new IllegalStateException("El usuario configurado para recepción ya pertenece a otro rol.");
        }
    }
}
