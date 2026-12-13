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
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.NotificacionRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.RegistrationService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReprogramacionTests {
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter ENTRADA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final RequestPostProcessor RECEPCION = user("recepcionista").roles("RECEPCIONISTA");
    private static final String MOTIVO = "El doctor no podrá atender ese día";

    private final LocalDateTime original = LocalDateTime.now().plusDays(20).truncatedTo(ChronoUnit.MINUTES);
    private final LocalDateTime nueva = original.plusDays(3);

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
    private NotificacionRepository notificacionRepository;

    @Autowired
    private HorarioDisponibleRepository horarioRepository;

    private Cita cita;

    @BeforeEach
    void crearCitaDeUnCliente() {
        registrationService.register("Ana Pérez", "12345678", "555123456", "clave-segura");
        cita = nuevaCita(clienteRepository.findByDniIgnoreCase("12345678").orElseThrow(), "Luna");
        horarioRepository.save(new HorarioDisponible(cita.getSede(), nueva));
    }

    private Cita nuevaCita(Cliente cliente, String nombreMascota) {
        Mascota mascota = new Mascota();
        mascota.setCliente(cliente);
        mascota.setNombre(nombreMascota);
        mascota.setRaza("Mestiza");
        mascota.setEspecie(Especie.PERRO);
        mascota.setFechaNacimiento(LocalDate.of(2020, 1, 15));
        Cita nueva = new Cita();
        nueva.setCliente(cliente);
        nueva.setMascota(mascotaRepository.save(mascota));
        nueva.setSede(sedeRepository.findAll().get(0));
        nueva.setServicio(TipoServicio.CONSULTA_GENERAL);
        nueva.setFechaHora(original);
        return citaRepository.save(nueva);
    }

    private ResultActions reprogramar(LocalDateTime fecha, String motivo) throws Exception {
        return mockMvc.perform(post("/citas/{id}/reprogramar", cita.getId())
                .with(RECEPCION)
                .with(csrf())
                .param("origen", "reportes")
                .param("nuevaFechaHora", fecha.format(ENTRADA))
                .param("motivo", motivo));
    }

    private MockHttpSession iniciarSesion(String dni) throws Exception {
        return (MockHttpSession) mockMvc.perform(
                        post("/login").with(csrf()).param("username", dni).param("password", "clave-segura"))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getRequest()
                .getSession(false);
    }

    @Test
    void sinMotivoLaCitaNoSeReprograma() throws Exception {
        reprogramar(nueva, "   ")
                .andExpect(redirectedUrl("/reportes"))
                .andExpect(flash().attribute("mensajeError", "Indica el motivo de la reprogramación."));

        Cita guardada = citaRepository.findById(cita.getId()).orElseThrow();
        assertThat(guardada.getFechaHora()).isEqualTo(original);
        assertThat(guardada.isReprogramada()).isFalse();
        assertThat(notificacionRepository.count()).isZero();
    }

    @Test
    void rechazaFechasPasadasYMotivosMuyLargos() throws Exception {
        reprogramar(LocalDateTime.now().minusDays(1), MOTIVO)
                .andExpect(flash().attribute("mensajeError", "Debes indicar una fecha y hora futura."));
        reprogramar(nueva, "x".repeat(501))
                .andExpect(flash().attribute("mensajeError", "El motivo no puede superar 500 caracteres."));

        assertThat(citaRepository.findById(cita.getId()).orElseThrow().isReprogramada())
                .isFalse();
        assertThat(notificacionRepository.count()).isZero();
    }

    @Test
    void soloSePuedeReprogramarAUnHorarioPublicadoYLibre() throws Exception {
        reprogramar(nueva.plusDays(1), MOTIVO)
                .andExpect(flash().attribute(
                                "mensajeError", "La nueva fecha no es un horario disponible en Sede Medellín."));

        Cita otra = nuevaCita(clienteRepository.findByDniIgnoreCase("12345678").orElseThrow(), "Nube");
        otra.reprogramar(nueva, "ocupa el horario");
        citaRepository.save(otra);
        reprogramar(nueva, MOTIVO)
                .andExpect(flash().attribute("mensajeError", "Ese horario ya está ocupado en la sede."));

        assertThat(citaRepository.findById(cita.getId()).orElseThrow().isReprogramada())
                .isFalse();
        assertThat(notificacionRepository.count()).isZero();
    }

    @Test
    void conMotivoGuardaLosDatosYCreaLaNotificacion() throws Exception {
        reprogramar(nueva, "  " + MOTIVO + "  ")
                .andExpect(flash().attribute("mensajeExito", "Cita reprogramada correctamente."));

        Cita guardada = citaRepository.findById(cita.getId()).orElseThrow();
        assertThat(guardada.getFechaHora()).isEqualTo(nueva);
        assertThat(guardada.getFechaHoraAnterior()).isEqualTo(original);
        assertThat(guardada.getMotivoReprogramacion()).isEqualTo(MOTIVO);
        assertThat(guardada.getEstado()).isEqualTo(EstadoCita.REPROGRAMADA);
        assertThat(notificacionRepository.findAllByClienteIdAndLeidaFalseOrderByCreadaEnDesc(
                        guardada.getCliente().getId()))
                .singleElement()
                .satisfies(notificacion -> assertThat(notificacion.getMensaje())
                        .contains(MOTIVO, FORMATO.format(original), FORMATO.format(nueva), "Luna"));
    }

    @Test
    void elClienteVeElAvisoElMotivoYLaFechaAnteriorYLuegoSeMarcaComoLeido() throws Exception {
        reprogramar(nueva, MOTIVO);
        MockHttpSession sesion = iniciarSesion("12345678");

        // The menu badge counts the unread notice on any page.
        mockMvc.perform(get("/citas/crear").session(sesion))
                .andExpect(content().string(containsString("badge-notificacion")));

        mockMvc.perform(get("/citas/mis-citas").session(sesion))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tu cita de Consulta general para Luna")))
                .andExpect(content().string(containsString("Motivo: " + MOTIVO)))
                .andExpect(content().string(containsString("Antes: " + FORMATO.format(original))))
                // A single status: the appointment is no longer shown as pending.
                .andExpect(content().string(containsString(">Reprogramada</span>")))
                .andExpect(content().string(not(containsString(">Pendiente</span>"))));

        // Once reviewed there is no pending notice, but the appointment still shows what changed.
        mockMvc.perform(get("/citas/mis-citas").session(sesion))
                .andExpect(content().string(not(containsString("badge-notificacion"))))
                .andExpect(content().string(not(containsString("Tu cita de Consulta general para Luna"))))
                .andExpect(content().string(containsString("Motivo: " + MOTIVO)));
    }

    @Test
    void recepcionVeLaCitaComoReprogramadaYPuedeFiltrarlaYSeguirGestionandola() throws Exception {
        reprogramar(nueva, MOTIVO);

        mockMvc.perform(get("/reportes").with(RECEPCION).param("estado", "REPROGRAMADA"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Total de citas: <strong>1</strong>")))
                .andExpect(content().string(containsString("<td>Reprogramada</td>")))
                .andExpect(content().string(not(containsString("<td>Pendiente</td>"))))
                .andExpect(content().string(containsString("Reprogramada: 1")))
                // It is still an active appointment, so it can be rescheduled, attended or cancelled again.
                .andExpect(content().string(containsString("accion-atendido")));
        mockMvc.perform(get("/reportes").with(RECEPCION).param("estado", "PENDIENTE"))
                .andExpect(content().string(containsString("No hay citas que coincidan")));
    }

    @Test
    void unaCitaReprogramadaPuedeCancelarseYElClienteVeUnSoloEstado() throws Exception {
        reprogramar(nueva, MOTIVO);
        mockMvc.perform(post("/citas/{id}/cancelar", cita.getId())
                .with(RECEPCION)
                .with(csrf())
                .param("origen", "reportes"));

        mockMvc.perform(get("/citas/mis-citas").session(iniciarSesion("12345678")))
                .andExpect(content().string(containsString(">Cancelada</span>")))
                .andExpect(content().string(not(containsString(">Reprogramada</span>"))))
                .andExpect(content().string(containsString("Motivo: " + MOTIVO)));
    }

    @Test
    void otroClienteNoVeElAviso() throws Exception {
        registrationService.register("Luis Gómez", "87654321", "555222333", "clave-segura");
        nuevaCita(clienteRepository.findByDniIgnoreCase("87654321").orElseThrow(), "Toby");
        reprogramar(nueva, MOTIVO);

        mockMvc.perform(get("/citas/mis-citas").session(iniciarSesion("87654321")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(MOTIVO))))
                .andExpect(content().string(not(containsString("badge-notificacion"))));
    }

    @Test
    void sinReprogramarNoHayAvisos() throws Exception {
        mockMvc.perform(get("/citas/mis-citas").session(iniciarSesion("12345678")))
                .andExpect(content().string(not(containsString("badge-notificacion"))))
                .andExpect(content().string(containsString(">Pendiente</span>")))
                .andExpect(content().string(not(containsString("Reprogramada"))));
    }
}
