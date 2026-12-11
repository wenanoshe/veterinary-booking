package com.deltavet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.model.Sede;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.SedeRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SedeTests {
    private static final String HORA =
            LocalDateTime.now().plusDays(30).truncatedTo(ChronoUnit.MINUTES).toString();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SedeRepository sedeRepository;

    @Autowired
    private CitaRepository citaRepository;

    private ResultActions agendar(String sede) throws Exception {
        return mockMvc.perform(post("/citas")
                .param("cliente.nombre", "Ana Pérez")
                .param("cliente.dni", "12345678")
                .param("cliente.telefono", "555123456")
                .param("mascota.nombre", "Luna")
                .param("mascota.raza", "Mestiza")
                .param("mascota.especie", "PERRO")
                .param("mascota.fechaNacimiento", "2020-01-15")
                .param("sede", sede)
                .param("servicio", "CONSULTA_GENERAL")
                .param("fechaHora", HORA));
    }

    private String id(int indice) {
        return sedeRepository.findAll().get(indice).getId().toString();
    }

    @Test
    void cargaLasSedesDeEjemplo() throws Exception {
        assertThat(sedeRepository.findAll())
                .extracting(Sede::getNombre)
                .containsExactlyInAnyOrder("Sede Medellín", "Sede Bogotá");
        mockMvc.perform(get("/citas/crear"))
                .andExpect(content().string(containsString("Sede Medellín")))
                .andExpect(content().string(containsString("Sede Bogotá")));
    }

    @Test
    void guardaLaCitaEnLaSedeSeleccionada() throws Exception {
        String sede = id(1);

        agendar(sede).andExpect(redirectedUrl("/citas/crear"));

        assertThat(citaRepository.findAll())
                .anySatisfy(
                        cita -> assertThat(cita.getSede().getId().toString()).isEqualTo(sede));
    }

    @Test
    void rechazaUnaSedeVaciaOInexistente() throws Exception {
        long antes = citaRepository.count();

        for (String sede : List.of("", "9999")) {
            agendar(sede)
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Este campo es obligatorio.")));
        }
        assertThat(citaRepository.count()).isEqualTo(antes);
    }

    @Test
    void elHorarioOcupadoSeValidaPorSede() throws Exception {
        agendar(id(0)).andExpect(redirectedUrl("/citas/crear"));
        agendar(id(1)).andExpect(redirectedUrl("/citas/crear"));

        agendar(id(0))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ocupado en la sede seleccionada")))
                // The chosen branch stays selected when the form is shown again.
                .andExpect(
                        content().string(matchesPattern("(?s).*value=\"" + id(0) + "\"\\s+selected=\"selected\".*")));
    }
}
