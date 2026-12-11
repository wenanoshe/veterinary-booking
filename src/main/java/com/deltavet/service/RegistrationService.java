package com.deltavet.service;

import com.deltavet.model.Cliente;
import com.deltavet.model.UserAccount;
import com.deltavet.model.UserRole;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.UserAccountRepository;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {
    private final ClienteRepository clienteRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(
            ClienteRepository clienteRepository,
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder) {
        this.clienteRepository = clienteRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void register(String name, String dni, String telephone, String password) {
        String normalizedDni = normalizeUsername(dni);
        if (userAccountRepository.existsByUsername(normalizedDni)) {
            throw new RegistrationException("Ya existe una cuenta con ese DNI.");
        }

        Cliente client = clienteRepository.findByDniIgnoreCase(normalizedDni).orElse(null);
        if (client == null) {
            client = new Cliente();
            client.setNombre(name.trim());
            client.setDni(normalizedDni);
            client.setTelefono(telephone.trim());
            client = clienteRepository.save(client);
        } else if (!client.getNombre().trim().equalsIgnoreCase(name.trim())
                || !client.getTelefono().trim().equals(telephone.trim())
                || userAccountRepository.findByClientId(client.getId()).isPresent()) {
            throw new RegistrationException(
                    "Los datos no coinciden con un cliente sin cuenta. Contacta con recepción.");
        }

        userAccountRepository.save(
                new UserAccount(normalizedDni, passwordEncoder.encode(password), UserRole.CLIENTE, client));
    }

    public static String normalizeUsername(String username) {
        return username.trim().toUpperCase(Locale.ROOT);
    }
}
