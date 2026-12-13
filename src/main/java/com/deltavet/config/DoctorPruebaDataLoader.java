package com.deltavet.config;

import com.deltavet.repository.SedeRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.DoctorService;
import com.deltavet.service.RegistrationService;
import java.util.LinkedHashSet;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Creates a doctor who attends in every branch so testers can sign in right away. The password is public, so it only
 * runs when explicitly enabled and must never be turned on outside local testing.
 */
@Component
@ConditionalOnProperty(name = "deltavet.doctor-prueba.habilitado", havingValue = "true")
public class DoctorPruebaDataLoader implements ApplicationRunner {
    public static final String USUARIO = "987654321";
    public static final String PASSWORD = "prueba123";

    private final DoctorService doctorService;
    private final SedeRepository sedeRepository;
    private final UserAccountRepository userAccountRepository;

    public DoctorPruebaDataLoader(
            DoctorService doctorService, SedeRepository sedeRepository, UserAccountRepository userAccountRepository) {
        this.doctorService = doctorService;
        this.sedeRepository = sedeRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!userAccountRepository.existsByUsername(RegistrationService.normalizeUsername(USUARIO))) {
            doctorService.crear("Doctor de Prueba", USUARIO, PASSWORD, new LinkedHashSet<>(sedeRepository.findAll()));
        }
    }
}
