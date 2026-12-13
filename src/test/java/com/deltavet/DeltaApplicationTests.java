package com.deltavet;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.model.Cliente;
import com.deltavet.model.Especie;
import com.deltavet.model.HorarioDisponible;
import com.deltavet.model.Mascota;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.SedeRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DeltaApplicationTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private SedeRepository sedeRepository;

    @Autowired
    private HorarioDisponibleRepository horarioRepository;

    private final LocalDateTime horaCita =
            LocalDateTime.now().plusDays(2).withSecond(0).withNano(0);

    @BeforeEach
    void publicarHorarioEnTodasLasSedes() {
        sedeRepository.findAll().forEach(sede -> horarioRepository.save(new HorarioDisponible(sede, horaCita)));
    }

    private String sedeId() {
        return sedeRepository.findAll().get(0).getId().toString();
    }

    @Test
    void contextLoads() {}

    @Test
    void publicPagesAreAvailableAndAppointmentBookingRequiresLogin() throws Exception {
        mockMvc.perform(get("/registro")).andExpect(status().isOk());
        mockMvc.perform(get("/acceso"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("DNI o usuario")));
        // MockMvc does not mount H2's servlet; a 404 confirms the request was not redirected to login.
        mockMvc.perform(get("/h2-console/")).andExpect(status().isNotFound());
        mockMvc.perform(get("/citas/crear"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/acceso?loginRequired"));
        mockMvc.perform(get("/acceso").param("loginRequired", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Inicia sesión para agendar y consultar tus citas.")));
    }

    @Test
    void customerCanRegisterLoginBookAndOnlySeeTheirOwnAppointments() throws Exception {
        registerCustomer("Ana Pérez", "12345678", "555123456", "clave-segura");
        MockHttpSession session = login("12345678", "clave-segura", "/citas/mis-citas");

        mockMvc.perform(get("/citas/crear").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Agendando para tu cuenta de cliente.")))
                .andExpect(content().string(containsString(">Ana Pérez</summary>")));

        mockMvc.perform(post("/citas")
                        .session(session)
                        .with(csrf())
                        .param("petMode", "new")
                        .param("petName", "Luna")
                        .param("petBreed", "Mestiza")
                        .param("species", "PERRO")
                        .param("birthDate", "2020-01-15")
                        .param("sede", sedeId())
                        .param("service", "CONSULTA_GENERAL")
                        .param("appointmentDateTime", futureAppointment()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/citas/mis-citas"));

        mockMvc.perform(get("/citas/mis-citas").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Luna")))
                .andExpect(content()
                        .string(containsString(sedeRepository.findAll().get(0).getNombre())))
                .andExpect(content().string(not(containsString("Directorio de citas"))));
        mockMvc.perform(get("/citas/").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void receptionistCanBookForExistingCustomerAndOpenEmptyDirectory() throws Exception {
        Cliente client = saveClient("Luis Gómez", "87654321", "555222333");
        Mascota pet = savePet(client, "Toby");
        MockHttpSession session = login("recepcionista", "recepcionista123", "/reportes");

        mockMvc.perform(get("/citas/crear").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cliente existente")))
                .andExpect(content().string(containsString(">Recepción</summary>")));

        mockMvc.perform(post("/citas")
                        .session(session)
                        .with(csrf())
                        .param("customerMode", "existing")
                        .param("customerId", client.getId().toString())
                        .param("petMode", "existing")
                        .param("petId", pet.getId().toString())
                        .param("sede", sedeId())
                        .param("service", "CONSULTA_GENERAL")
                        .param("appointmentDateTime", futureAppointment()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/citas/crear"));

        mockMvc.perform(get("/citas/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<table"))))
                .andExpect(content().string(not(containsString("Luis Gómez"))));
    }

    @Test
    void customerCannotBookAnotherCustomersPet() throws Exception {
        registerCustomer("Ana Pérez", "12345678", "555123456", "clave-segura");
        Cliente otherClient = saveClient("Luis Gómez", "87654321", "555222333");
        Mascota otherPet = savePet(otherClient, "Toby");
        MockHttpSession session = login("12345678", "clave-segura", "/citas/mis-citas");

        mockMvc.perform(post("/citas")
                        .session(session)
                        .with(csrf())
                        .param("petMode", "existing")
                        .param("petId", otherPet.getId().toString())
                        .param("sede", sedeId())
                        .param("service", "CONSULTA_GENERAL")
                        .param("appointmentDateTime", futureAppointment()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("La mascota no pertenece al cliente seleccionado.")));

        org.junit.jupiter.api.Assertions.assertEquals(0, citaRepository.count());
    }

    @Test
    void receptionistCanCreateNewCustomerAndThatCustomerCanRegisterLater() throws Exception {
        MockHttpSession session = login("recepcionista", "recepcionista123", "/reportes");
        mockMvc.perform(post("/citas")
                        .session(session)
                        .with(csrf())
                        .param("customerMode", "new")
                        .param("customerName", "Eva López")
                        .param("customerDni", "11223344")
                        .param("customerTelephone", "555987654")
                        .param("petMode", "new")
                        .param("petName", "Nube")
                        .param("petBreed", "Criolla")
                        .param("species", "GATO")
                        .param("birthDate", "2021-03-10")
                        .param("sede", sedeId())
                        .param("service", "CONSULTA_GENERAL")
                        .param("appointmentDateTime", futureAppointment()))
                .andExpect(status().is3xxRedirection());

        registerCustomer("Eva López", "11223344", "555987654", "clave-segura");
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "11223344")
                        .param("password", "clave-segura"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/citas/mis-citas"));
    }

    @Test
    void registrationRejectsMismatchedPasswords() throws Exception {
        mockMvc.perform(post("/registro")
                        .with(csrf())
                        .param("name", "Ana Pérez")
                        .param("nationalId", "12345678")
                        .param("phoneNumber", "555123456")
                        .param("password", "clave-segura")
                        .param("passwordConfirmation", "otra-clave"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Las contraseñas no coinciden.")));
    }

    @Test
    void appointmentRejectsPastDateWithSpanishValidationMessage() throws Exception {
        mockMvc.perform(
                        post("/citas")
                                .with(csrf())
                                .with(org.springframework.security.test.web.servlet.request
                                        .SecurityMockMvcRequestPostProcessors.user("recepcionista")
                                        .roles("RECEPCIONISTA"))
                                .param("customerMode", "new")
                                .param("customerName", "Ana Pérez")
                                .param("customerDni", "12345678")
                                .param("customerTelephone", "555123456")
                                .param("petMode", "new")
                                .param("petName", "Luna")
                                .param("petBreed", "Mestiza")
                                .param("species", "PERRO")
                                .param("birthDate", "2020-01-15")
                                .param("sede", sedeId())
                                .param("service", "CONSULTA_GENERAL")
                                .param(
                                        "appointmentDateTime",
                                        LocalDateTime.now()
                                                .minusDays(1)
                                                .withSecond(0)
                                                .withNano(0)
                                                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("La fecha y hora debe ser futura.")));
    }

    @Test
    void sharedLoginRoutesReceptionistToReceptionArea() throws Exception {
        MockHttpSession session = login("recepcionista", "recepcionista123", "/reportes");
        mockMvc.perform(get("/citas/crear").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/citas/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<table"))));
    }

    @Test
    void failedLoginReturnsToSharedAccessPage() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "no-existe")
                        .param("password", "incorrecta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/acceso?error"));
        mockMvc.perform(get("/acceso").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Usuario o contraseña incorrectos.")));
    }

    private void registerCustomer(String name, String dni, String telephone, String password) throws Exception {
        mockMvc.perform(post("/registro")
                        .with(csrf())
                        .param("name", name)
                        .param("nationalId", dni)
                        .param("phoneNumber", telephone)
                        .param("password", password)
                        .param("passwordConfirmation", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/acceso"));
    }

    private MockHttpSession login(String username, String password, String destination) throws Exception {
        MvcResult result = mockMvc.perform(
                        post("/login").with(csrf()).param("username", username).param("password", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(destination))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Cliente saveClient(String name, String dni, String telephone) {
        Cliente client = new Cliente();
        client.setNombre(name);
        client.setDni(dni);
        client.setTelefono(telephone);
        return clienteRepository.save(client);
    }

    private Mascota savePet(Cliente client, String name) {
        Mascota pet = new Mascota();
        pet.setCliente(client);
        pet.setNombre(name);
        pet.setRaza("Mestiza");
        pet.setEspecie(Especie.PERRO);
        pet.setFechaNacimiento(LocalDate.of(2020, 1, 15));
        return mascotaRepository.save(pet);
    }

    private String futureAppointment() {
        return horaCita.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
    }
}
