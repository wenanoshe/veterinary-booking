package com.deltavet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.repository.SedeRepository;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DeltaApplicationTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SedeRepository sedeRepository;

    private String sedeId() {
        return sedeRepository.findAll().get(0).getId().toString();
    }

    @Test
    void contextLoads() {}

    @Test
    void formularioNuevoNoMarcaCamposComoValidosAntesDeEnviar() throws Exception {
        mockMvc.perform(get("/citas/crear"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("aria-invalid"))));
    }

    @Test
    void guardarCitaConClienteYMascotaValidosRedirige() throws Exception {
        String fechaHora = LocalDateTime.now()
                .plusDays(2)
                .withSecond(0)
                .withNano(0)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));

        mockMvc.perform(post("/citas")
                        .param("cliente.nombre", "Ana Pérez")
                        .param("cliente.dni", "12345678")
                        .param("cliente.telefono", "555123456")
                        .param("mascota.nombre", "Luna")
                        .param("mascota.raza", "Mestiza")
                        .param("mascota.especie", "PERRO")
                        .param("mascota.fechaNacimiento", "2020-01-15")
                        .param("sede", sedeId())
                        .param("servicio", "CONSULTA_GENERAL")
                        .param("fechaHora", fechaHora))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/citas/crear"));
    }

    @Test
    void erroresDeValidacionSeMuestranEnEspanol() throws Exception {
        mockMvc.perform(post("/citas")
                        .param("cliente.nombre", "")
                        .param("cliente.dni", "")
                        .param("cliente.telefono", "")
                        .param("mascota.nombre", "")
                        .param("mascota.raza", "")
                        .param("mascota.especie", "")
                        .param("mascota.fechaNacimiento", "")
                        .param("sede", "")
                        .param("servicio", "")
                        .param("fechaHora", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Este campo es obligatorio.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Este campo no puede estar vacío.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("aria-invalid=\"true\"")))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("must not be"))));
    }

    @Test
    void camposValidosSeMarcanComoValidosSoloTrasEnviarFormulario() throws Exception {
        String fechaHora = LocalDateTime.now()
                .plusDays(2)
                .withSecond(0)
                .withNano(0)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));

        mockMvc.perform(post("/citas")
                        .param("cliente.nombre", "")
                        .param("cliente.dni", "12345678")
                        .param("cliente.telefono", "555123456")
                        .param("mascota.nombre", "Luna")
                        .param("mascota.raza", "Mestiza")
                        .param("mascota.especie", "PERRO")
                        .param("mascota.fechaNacimiento", "2020-01-15")
                        .param("sede", sedeId())
                        .param("servicio", "CONSULTA_GENERAL")
                        .param("fechaHora", fechaHora))
                .andExpect(status().isOk())
                .andExpect(content()
                        .string(org.hamcrest.Matchers.containsString(
                                "id=\"clienteNombre\" type=\"text\" aria-invalid=\"true\"")))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.containsString(
                                "id=\"clienteDni\" type=\"text\" aria-invalid=\"false\"")));
    }
}
