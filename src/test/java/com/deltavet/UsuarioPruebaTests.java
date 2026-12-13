package com.deltavet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.deltavet.config.UsuarioPruebaDataLoader;
import com.deltavet.model.UserAccount;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UsuarioPruebaTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private CitaRepository citaRepository;

    @Test
    void creaUnClienteSinMascotasNiCitasQuePuedeIniciarSesionYNoSeDuplica() throws Exception {
        UsuarioPruebaDataLoader cargador = new UsuarioPruebaDataLoader(registrationService, userAccountRepository);

        cargador.run(null);
        cargador.run(null);

        UserAccount cuenta = userAccountRepository.findByUsername("123456789").orElseThrow();
        assertThat(userAccountRepository.count()).isEqualTo(2); // reception + the test client
        assertThat(mascotaRepository.findAllByClienteIdOrderByNombreAsc(
                        cuenta.getClient().getId()))
                .isEmpty();
        assertThat(citaRepository.findAllByClienteIdOrderByFechaHoraDesc(
                        cuenta.getClient().getId()))
                .isEmpty();

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "123456789")
                        .param("password", "prueba123"))
                .andExpect(redirectedUrl("/citas/mis-citas"));
    }
}
