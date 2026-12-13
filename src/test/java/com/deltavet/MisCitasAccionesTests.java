package com.deltavet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.model.Cita;
import com.deltavet.model.Cliente;
import com.deltavet.model.Especie;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.HorarioDisponible;
import com.deltavet.model.Mascota;
import com.deltavet.model.Sede;
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.NotificacionRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.RegistrationService;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MisCitasAccionesTests {
    private static final DateTimeFormatter ENTRADA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final LocalDateTime original = LocalDateTime.now().plusDays(20).truncatedTo(ChronoUnit.MINUTES);
    private final LocalDateTime nueva = original.plusDays(2);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private SedeRepository sedeRepository;

    @Autowired
    private HorarioDisponibleRepository horarioRepository;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private Sede sede;
    private Cita cita;
    private MockHttpSession sesion;

    @BeforeEach
    void crearClienteConUnaCita() throws Exception {
        sede = sedeRepository.findAll().get(0);
        registrationService.register("Ana Pérez", "12345678", "555123456", "clave-segura");
        cita = nuevaCita("12345678", "Luna", original);
        horarioRepository.save(new HorarioDisponible(sede, nueva));
        sesion = iniciarSesion("12345678");
    }

    private Cita nuevaCita(String dni, String mascota, LocalDateTime hora) {
        Cliente cliente = clienteRepository.findByDniIgnoreCase(dni).orElseThrow();
        Mascota pet = new Mascota();
        pet.setCliente(cliente);
        pet.setNombre(mascota);
        pet.setRaza("Mestiza");
        pet.setEspecie(Especie.PERRO);
        pet.setFechaNacimiento(LocalDate.of(2020, 1, 15));
        Cita nueva = new Cita();
        nueva.setCliente(cliente);
        nueva.setMascota(mascotaRepository.save(pet));
        nueva.setSede(sede);
        nueva.setServicio(TipoServicio.CONSULTA_GENERAL);
        nueva.setFechaHora(hora);
        return citaRepository.save(nueva);
    }

    private MockHttpSession iniciarSesion(String dni) throws Exception {
        return (MockHttpSession) mockMvc.perform(
                        post("/login").with(csrf()).param("username", dni).param("password", "clave-segura"))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getRequest()
                .getSession(false);
    }

    private ResultActions reprogramar(Cita objetivo, LocalDateTime fecha, String motivo) throws Exception {
        return mockMvc.perform(post("/citas/mis-citas/{id}/reprogramar", objetivo.getId())
                .session(sesion)
                .with(csrf())
                .param("nuevaFechaHora", fecha.format(ENTRADA))
                .param("motivo", motivo));
    }

    private ResultActions cancelar(Cita objetivo) throws Exception {
        return mockMvc.perform(post("/citas/mis-citas/{id}/cancelar", objetivo.getId())
                .session(sesion)
                .with(csrf()));
    }

    private Cita recargar(Cita objetivo) {
        entityManager.flush();
        entityManager.clear();
        return citaRepository.findById(objetivo.getId()).orElseThrow();
    }

    @Test
    void elClienteReprogramaSuCitaAUnHorarioLibreSinMotivo() throws Exception {
        reprogramar(cita, nueva, "")
                .andExpect(redirectedUrl("/citas/mis-citas"))
                .andExpect(flash().attribute("mensajeExito", "Cita reprogramada correctamente."));

        Cita guardada = recargar(cita);
        assertThat(guardada.getFechaHora()).isEqualTo(nueva);
        assertThat(guardada.getFechaHoraAnterior()).isEqualTo(original);
        assertThat(guardada.getEstado()).isEqualTo(EstadoCita.REPROGRAMADA);
        assertThat(guardada.getMotivoReprogramacion()).isEqualTo("Reprogramada por el cliente");
        // The client made the change, so there is nothing to notify.
        assertThat(notificacionRepository.count()).isZero();
    }

    @Test
    void elClienteLeEscribeSuMotivoSiQuiere() throws Exception {
        reprogramar(cita, nueva, "  Tengo un viaje  ").andExpect(flash().attributeExists("mensajeExito"));

        assertThat(recargar(cita).getMotivoReprogramacion()).isEqualTo("Tengo un viaje");
    }

    @Test
    void rechazaHorariosNoPublicadosOcupadosActualesOPasados() throws Exception {
        reprogramar(cita, nueva.plusDays(1), "")
                .andExpect(flash().attribute(
                                "mensajeError", "La nueva fecha no es un horario disponible en Sede Medellín."));

        nuevaCita("12345678", "Nube", nueva);
        reprogramar(cita, nueva, "")
                .andExpect(flash().attribute("mensajeError", "Ese horario ya está ocupado en la sede."));

        horarioRepository.save(new HorarioDisponible(sede, original));
        reprogramar(cita, original, "")
                .andExpect(flash().attribute("mensajeError", "Elige un horario distinto al actual."));

        reprogramar(cita, LocalDateTime.now().minusDays(1), "")
                .andExpect(flash().attribute("mensajeError", "Debes indicar una fecha y hora futura."));
        reprogramar(cita, nueva, "x".repeat(501))
                .andExpect(flash().attribute("mensajeError", "El motivo no puede superar 500 caracteres."));

        Cita guardada = recargar(cita);
        assertThat(guardada.getFechaHora()).isEqualTo(original);
        assertThat(guardada.isReprogramada()).isFalse();
    }

    @Test
    void elClienteCancelaSuCitaYElHorarioQuedaLibre() throws Exception {
        horarioRepository.save(new HorarioDisponible(sede, original));
        assertThat(libres(original)).isEmpty();

        cancelar(cita)
                .andExpect(redirectedUrl("/citas/mis-citas"))
                .andExpect(flash().attribute("mensajeExito", "Cita cancelada correctamente."));

        assertThat(recargar(cita).getEstado()).isEqualTo(EstadoCita.CANCELADA);
        assertThat(libres(original)).hasSize(1);
    }

    private java.util.List<HorarioDisponible> libres(LocalDateTime hora) {
        return horarioRepository.libres(
                sede.getId(),
                hora.toLocalDate().atStartOfDay(),
                hora.toLocalDate().plusDays(1).atStartOfDay(),
                LocalDateTime.now(),
                EstadoCita.CANCELADA);
    }

    @Test
    void nadiePuedeTocarLasCitasDeOtroCliente() throws Exception {
        registrationService.register("Luis Gómez", "87654321", "555222333", "clave-segura");
        Cita ajena = nuevaCita("87654321", "Toby", original.plusDays(1));

        cancelar(ajena).andExpect(flash().attribute("mensajeError", "No se encontró la cita."));
        reprogramar(ajena, nueva, "").andExpect(flash().attribute("mensajeError", "No se encontró la cita."));

        Cita guardada = recargar(ajena);
        assertThat(guardada.getEstado()).isEqualTo(EstadoCita.PENDIENTE);
        assertThat(guardada.getFechaHora()).isEqualTo(original.plusDays(1));
    }

    @Test
    void soloSeModificanLasCitasPendientesOReprogramadasQueNoHanPasado() throws Exception {
        for (EstadoCita estado :
                new EstadoCita[] {EstadoCita.FINALIZADA, EstadoCita.CANCELADA, EstadoCita.SIN_ASISTENCIA}) {
            cita.setEstado(estado);
            citaRepository.save(cita);
            cancelar(cita)
                    .andExpect(flash().attribute(
                                    "mensajeError", "Solo se pueden modificar citas pendientes o reprogramadas."));
            reprogramar(cita, nueva, "")
                    .andExpect(flash().attribute(
                                    "mensajeError", "Solo se pueden modificar citas pendientes o reprogramadas."));
            assertThat(recargar(cita).getEstado()).isEqualTo(estado);
        }

        // An appointment that already took place: the date is moved straight in the database.
        cita = citaRepository.findById(cita.getId()).orElseThrow();
        cita.setEstado(EstadoCita.PENDIENTE);
        citaRepository.save(cita);
        entityManager.flush();
        jdbcTemplate.update(
                "update cita set fecha_hora = ? where id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusDays(1)),
                cita.getId());
        entityManager.clear();
        cancelar(cita).andExpect(flash().attribute("mensajeError", "No se puede modificar una cita que ya pasó."));
        reprogramar(cita, nueva, "")
                .andExpect(flash().attribute("mensajeError", "No se puede modificar una cita que ya pasó."));
    }

    @Test
    void misCitasMuestraLosControlesSoloEnLasCitasModificables() throws Exception {
        Cita atendida = nuevaCita("12345678", "Nube", original.plusDays(5));
        atendida.setEstado(EstadoCita.FINALIZADA);
        citaRepository.save(atendida);

        mockMvc.perform(get("/citas/mis-citas").session(sesion))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/citas/mis-citas/" + cita.getId() + "/cancelar")))
                .andExpect(content().string(containsString("/citas/mis-citas/" + cita.getId() + "/reprogramar")))
                .andExpect(content().string(containsString("data-sede=\"" + sede.getId() + "\"")))
                .andExpect(content().string(containsString("Motivo (opcional)")))
                .andExpect(content().string(containsString("/js/reprogramar.js")))
                .andExpect(content().string(not(containsString("/citas/mis-citas/" + atendida.getId() + "/cancelar"))));
    }

    @Test
    void cadaRolSoloUsaSusPropiasAcciones() throws Exception {
        // Reception cannot use the client routes, and the client cannot use reception's.
        mockMvc.perform(post("/citas/mis-citas/{id}/cancelar", cita.getId())
                        .with(user("recepcionista").roles("RECEPCIONISTA"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/citas/{id}/cancelar", cita.getId())
                        .session(sesion)
                        .with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/citas/{id}/reprogramar", cita.getId())
                        .session(sesion)
                        .with(csrf())
                        .param("nuevaFechaHora", nueva.format(ENTRADA))
                        .param("motivo", "x"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/citas/mis-citas/{id}/cancelar", cita.getId()).with(csrf()))
                .andExpect(redirectedUrl("/acceso?loginRequired"));

        assertThat(recargar(cita).getEstado()).isEqualTo(EstadoCita.PENDIENTE);
    }
}
